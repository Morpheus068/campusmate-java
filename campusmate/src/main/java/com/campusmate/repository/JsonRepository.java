package com.campusmate.repository;

import com.campusmate.json.JsonObject;
import com.campusmate.model.BaseEntity;
import com.campusmate.storage.JsonFileStorage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.logging.Logger;

/**
 * Repository implementation backed by one JSON file.
 *
 * Every write is a locked read-modify-write cycle, so concurrent requests
 * never lose each other's changes. IDs look like PREFIX-0001 and are
 * generated from the highest existing number.
 */
public class JsonRepository<T extends BaseEntity> implements Repository<T> {

    private static final Logger LOG = Logger.getLogger(JsonRepository.class.getName());

    protected final JsonFileStorage storage;
    private final String fileName;
    private final EntityFactory<T> factory;
    private final String idPrefix;

    public JsonRepository(JsonFileStorage storage, String fileName, EntityFactory<T> factory) {
        this.storage = storage;
        this.fileName = fileName;
        this.factory = factory;
        this.idPrefix = factory.create(new JsonObject()).idPrefix();
    }

    public String getFileName() { return fileName; }

    protected List<T> load() {
        List<T> out = new ArrayList<>();
        for (JsonObject raw : storage.readAll(fileName)) {
            try {
                T entity = factory.create(raw);
                entity.loadFrom(raw);
                if (entity.getId() != null) out.add(entity);
            } catch (RuntimeException e) {
                LOG.warning("Skipping invalid record in " + fileName + ": " + e.getMessage());
            }
        }
        return out;
    }

    @Override
    public List<T> findAll() { return load(); }

    @Override
    public Optional<T> findById(String id) {
        if (id == null) return Optional.empty();
        return load().stream().filter(e -> id.equals(e.getId())).findFirst();
    }

    @Override
    public List<T> findWhere(Predicate<T> condition) {
        List<T> out = new ArrayList<>();
        for (T e : load()) if (condition.test(e)) out.add(e);
        return out;
    }

    @Override
    public T save(T entity) {
        saveAll(List.of(entity));
        return entity;
    }

    @Override
    public List<T> saveAll(List<T> entities) {
        if (entities.isEmpty()) return entities;
        return storage.withWriteLock(fileName, () -> {
            List<T> all = load();
            int next = nextNumber(all);
            for (T entity : entities) {
                if (entity.getId() == null || entity.getId().isBlank()) {
                    entity.setId(String.format("%s-%04d", idPrefix, next++));
                    all.add(entity);
                } else {
                    entity.touch();
                    boolean replaced = false;
                    for (int i = 0; i < all.size(); i++) {
                        if (all.get(i).getId().equals(entity.getId())) { all.set(i, entity); replaced = true; break; }
                    }
                    if (!replaced) all.add(entity);
                }
            }
            storage.writeAll(fileName, all);
            return entities;
        });
    }

    @Override
    public boolean deleteById(String id) {
        return deleteWhere(e -> e.getId().equals(id)) > 0;
    }

    @Override
    public int deleteWhere(Predicate<T> condition) {
        return storage.withWriteLock(fileName, () -> {
            List<T> all = load();
            int before = all.size();
            all.removeIf(condition);
            int removed = before - all.size();
            if (removed > 0) storage.writeAll(fileName, all);
            return removed;
        });
    }

    @Override
    public long count() { return load().size(); }

    private int nextNumber(List<T> all) {
        int max = 0;
        String prefix = idPrefix + "-";
        for (T e : all) {
            String id = e.getId();
            if (id != null && id.startsWith(prefix)) {
                try { max = Math.max(max, Integer.parseInt(id.substring(prefix.length()))); }
                catch (NumberFormatException ignored) { /* custom id */ }
            }
        }
        return max + 1;
    }
}
