package com.campusmate.storage;

import com.campusmate.exception.StorageException;
import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import com.campusmate.json.JsonParseException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Low-level JSON file storage. Each file holds a JSON array of records.
 *
 * Safety features:
 *  1. Per-file read/write locks (FileLockManager).
 *  2. Atomic writes: data is written to a temp file and then moved over the
 *     original, so a crash never leaves a half-written file.
 *  3. Automatic backups before writes (throttled) in backups/<file>/.
 *  4. Corrupted files are moved to data/corrupted/ and the newest valid
 *     backup is restored.
 *  5. File names are validated, so no path traversal (../../etc) is possible.
 */
public class JsonFileStorage {

    private static final Logger LOG = Logger.getLogger(JsonFileStorage.class.getName());
    private static final Pattern SAFE_NAME = Pattern.compile("^[a-z0-9][a-z0-9-]*\\.json$");
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS");
    private static final long BACKUP_INTERVAL_MS = 30_000;

    private final Path dataDir;
    private final Path backupDir;
    private final int maxBackupsPerFile;
    private final FileLockManager lockManager = new FileLockManager();
    private final Map<String, Long> lastBackup = new ConcurrentHashMap<>();

    public JsonFileStorage(Path dataDir, Path backupDir, int maxBackupsPerFile) {
        this.dataDir = dataDir.toAbsolutePath().normalize();
        this.backupDir = backupDir.toAbsolutePath().normalize();
        this.maxBackupsPerFile = maxBackupsPerFile;
    }

    public Path getDataDir() { return dataDir; }

    // ------------------------------------------------------------------ read

    public List<JsonObject> readAll(String fileName) {
        Path file = resolve(fileName);
        String content;
        ReentrantReadWriteLock lock = lockManager.lockFor(fileName);
        lock.readLock().lock();
        try {
            if (!Files.exists(file)) return new ArrayList<>();
            content = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new StorageException("Could not read data file " + fileName, e);
        } finally {
            lock.readLock().unlock();
        }
        try {
            return toObjects(content);
        } catch (JsonParseException e) {
            return recover(fileName, e);
        }
    }

    private List<JsonObject> toObjects(String content) {
        if (content.isBlank()) return new ArrayList<>();
        List<Object> array = Json.parseArray(content);
        List<JsonObject> out = new ArrayList<>(array.size());
        for (Object o : array) if (o instanceof Map) out.add(JsonObject.wrap(o));
        return out;
    }

    /** Called when a file cannot be parsed: quarantine it and restore the newest good backup. */
    private List<JsonObject> recover(String fileName, JsonParseException cause) {
        ReentrantReadWriteLock lock = lockManager.lockFor(fileName);
        lock.writeLock().lock();
        try {
            Path file = resolve(fileName);
            try { // another thread may already have repaired it
                return toObjects(Files.readString(file, StandardCharsets.UTF_8));
            } catch (JsonParseException | IOException stillBroken) {
                LOG.warning("Data file " + fileName + " is corrupted (" + cause.getMessage() + "). Recovering.");
            }
            Path quarantine = dataDir.resolve("corrupted");
            Files.createDirectories(quarantine);
            Files.move(file, quarantine.resolve(fileName + "." + LocalDateTime.now().format(STAMP)),
                    StandardCopyOption.REPLACE_EXISTING);
            for (Path backup : listBackups(fileName)) { // newest first
                try {
                    String content = Files.readString(backup, StandardCharsets.UTF_8);
                    List<JsonObject> rows = toObjects(content);
                    Files.writeString(file, content, StandardCharsets.UTF_8);
                    LOG.warning("Restored " + fileName + " from backup " + backup.getFileName());
                    return rows;
                } catch (JsonParseException ignored) {
                    // try an older backup
                }
            }
            Files.writeString(file, "[]", StandardCharsets.UTF_8);
            LOG.warning("No valid backup for " + fileName + "; started with an empty list.");
            return new ArrayList<>();
        } catch (IOException e) {
            throw new StorageException("Could not recover data file " + fileName, e);
        } finally {
            lock.writeLock().unlock();
        }
    }

    // ----------------------------------------------------------------- write

    public void writeAll(String fileName, Collection<?> records) {
        ReentrantReadWriteLock lock = lockManager.lockFor(fileName);
        lock.writeLock().lock();
        try {
            Path file = resolve(fileName);
            Files.createDirectories(dataDir);
            backupIfDue(fileName, file);
            String json = Json.stringify(new ArrayList<>(records), true);
            Path temp = Files.createTempFile(dataDir, "." + fileName, ".tmp");
            try {
                Files.writeString(temp, json, StandardCharsets.UTF_8);
                try {
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new StorageException("Could not write data file " + fileName, e);
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Runs a read-modify-write operation while holding the file's write lock,
     * so no other thread can change the file in between.
     */
    public <R> R withWriteLock(String fileName, Supplier<R> action) {
        ReentrantReadWriteLock lock = lockManager.lockFor(fileName);
        lock.writeLock().lock();
        try {
            return action.get();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean exists(String fileName) { return Files.exists(resolve(fileName)); }

    public void createIfMissing(String fileName) {
        Path file = resolve(fileName);
        withWriteLock(fileName, () -> {
            try {
                Files.createDirectories(dataDir);
                if (!Files.exists(file)) Files.writeString(file, "[]", StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new StorageException("Could not create data file " + fileName, e);
            }
            return null;
        });
    }

    // --------------------------------------------------------------- backups

    private void backupIfDue(String fileName, Path file) throws IOException {
        if (!Files.exists(file)) return;
        long now = System.currentTimeMillis();
        Long last = lastBackup.get(fileName);
        if (last != null && now - last < BACKUP_INTERVAL_MS) return;
        copyToBackup(fileName, file);
        lastBackup.put(fileName, now);
    }

    private void copyToBackup(String fileName, Path file) throws IOException {
        String base = fileName.substring(0, fileName.length() - 5);
        Path dir = backupDir.resolve(base);
        Files.createDirectories(dir);
        Files.copy(file, dir.resolve(base + "-" + LocalDateTime.now().format(STAMP) + ".json"),
                StandardCopyOption.REPLACE_EXISTING);
        List<Path> all = listBackups(fileName);
        for (int i = maxBackupsPerFile; i < all.size(); i++) Files.deleteIfExists(all.get(i));
    }

    /** Makes a backup of every data file right now. Returns how many files were copied. */
    public int backupAll(Collection<String> fileNames) {
        int count = 0;
        for (String name : fileNames) {
            ReentrantReadWriteLock lock = lockManager.lockFor(name);
            lock.readLock().lock();
            try {
                Path file = resolve(name);
                if (Files.exists(file)) { copyToBackup(name, file); count++; }
            } catch (IOException e) {
                throw new StorageException("Backup failed for " + name, e);
            } finally {
                lock.readLock().unlock();
            }
        }
        return count;
    }

    /** Backups of a file, newest first. */
    List<Path> listBackups(String fileName) throws IOException {
        String base = fileName.substring(0, fileName.length() - 5);
        Path dir = backupDir.resolve(base);
        List<Path> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) return out;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, base + "-*.json")) {
            for (Path p : stream) out.add(p);
        }
        out.sort((a, b) -> b.getFileName().toString().compareTo(a.getFileName().toString()));
        return out;
    }

    // ----------------------------------------------------------------- utils

    private Path resolve(String fileName) {
        if (fileName == null || !SAFE_NAME.matcher(fileName).matches()) {
            throw new IllegalArgumentException("Illegal data file name");
        }
        Path p = dataDir.resolve(fileName).normalize();
        if (!p.startsWith(dataDir)) throw new IllegalArgumentException("Illegal data file path");
        return p;
    }
}
