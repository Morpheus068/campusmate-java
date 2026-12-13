package com.campusmate.selftest;

import com.campusmate.json.Json;
import com.campusmate.json.JsonObject;
import com.campusmate.model.Reminder;
import com.campusmate.model.enums.ReminderCategory;
import com.campusmate.repository.JsonRepository;
import com.campusmate.security.Pbkdf2PasswordHasher;
import com.campusmate.service.grading.GpaCalculator;
import com.campusmate.service.grading.PlannedCourse;
import com.campusmate.service.grading.UgcGradingScheme;
import com.campusmate.storage.JsonFileStorage;
import com.campusmate.util.Csv;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Self-test that needs no test framework: run with test.bat / ./test.sh.
 * Checks the JSON library, grading, CSV, password hashing, concurrent
 * file writes and recovery from a corrupted data file.
 */
public class SelfTest {

    private static int passed;
    private static int failed;

    public static void main(String[] args) throws Exception {
        jsonTests();
        gradingTests();
        csvTests();
        passwordTests();
        storageTests();
        System.out.println();
        System.out.println("Passed: " + passed + "   Failed: " + failed);
        if (failed > 0) System.exit(1);
    }

    private static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "  PASS  " : "  FAIL  ") + name);
    }

    private static void jsonTests() {
        System.out.println("JSON");
        String text = "{\"name\":\"Tanvir \\\"T\\\"\",\"cgpa\":3.75,\"credits\":21,\"ok\":true,\"tags\":[\"a\",null,{\"x\":1}],\"bn\":\"\\u09ac\\u09be\\u0982\\u09b2\\u09be\"}";
        JsonObject o = Json.parseObject(text);
        check("parse string with escapes", o.getString("name").equals("Tanvir \"T\""));
        check("parse decimal", o.getDouble("cgpa", 0) == 3.75);
        check("parse integer", o.getInt("credits", 0) == 21);
        check("parse nested array", o.getArray("tags").size() == 3);
        check("parse unicode (Bangla)", o.getString("bn").equals("বাংলা"));
        JsonObject again = Json.parseObject(Json.stringify(o, true));
        check("round trip", again.getString("name").equals(o.getString("name")) && again.getDouble("cgpa", 0) == 3.75);
        boolean threw = false;
        try { Json.parse("{\"a\":}"); } catch (RuntimeException e) { threw = true; }
        check("invalid JSON is rejected", threw);
    }

    private static void gradingTests() {
        System.out.println("Grading");
        UgcGradingScheme g = new UgcGradingScheme();
        check("80% = A+", g.gradeFor(80).getLetter().equals("A+"));
        check("79.9% = A", g.gradeFor(79.9).getLetter().equals("A"));
        check("39% = F", g.gradeFor(39).getLetter().equals("F"));
        List<PlannedCourse> courses = List.of(new PlannedCourse("DS", 3, g.gradeForLetter("A+")),
                new PlannedCourse("Lab", 1.5, g.gradeForLetter("B")));
        check("credit-weighted GPA = 3.67", GpaCalculator.gpa(courses) == 3.67);
    }

    private static void csvTests() {
        System.out.println("CSV");
        List<List<String>> rows = Csv.parse("a,b\n\"x, y\",\"he said \"\"hi\"\"\"\n");
        check("quoted comma", rows.get(1).get(0).equals("x, y"));
        check("escaped quote", rows.get(1).get(1).equals("he said \"hi\""));
        check("formula injection neutralised", Csv.write(List.of(List.of("=1+1"))).startsWith("'=1+1"));
    }

    private static void passwordTests() {
        System.out.println("Passwords");
        Pbkdf2PasswordHasher h = new Pbkdf2PasswordHasher();
        String hash = h.hash("secret123");
        check("hash is not the password", !hash.contains("secret123"));
        check("correct password matches", h.matches("secret123", hash));
        check("wrong password fails", !h.matches("secret124", hash));
        check("same password, different salt", !hash.equals(h.hash("secret123")));
    }

    private static void storageTests() throws Exception {
        System.out.println("Storage");
        Path dir = Files.createTempDirectory("campusmate-selftest");
        JsonFileStorage storage = new JsonFileStorage(dir.resolve("data"), dir.resolve("backups"), 5);
        JsonRepository<Reminder> repo = new JsonRepository<>(storage, "reminders.json", r -> new Reminder());

        int threads = 40;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch start = new CountDownLatch(1);
        for (int i = 0; i < threads; i++) {
            final int n = i;
            pool.submit(() -> {
                start.await();
                Reminder r = new Reminder();
                r.setUserId("U" + n);
                r.setTitle("Concurrent " + n);
                r.setCategory(ReminderCategory.PERSONAL);
                repo.save(r);
                return null;
            });
        }
        start.countDown();
        pool.shutdown();
        pool.awaitTermination(60, TimeUnit.SECONDS);
        List<Reminder> all = repo.findAll();
        check(threads + " concurrent writes, no record lost", all.size() == threads);
        HashSet<String> ids = new HashSet<>();
        for (Reminder r : all) ids.add(r.getId());
        check("all generated ids are unique", ids.size() == threads);

        Reminder one = all.get(0);
        one.setTitle("Updated");
        repo.save(one);
        check("update keeps record count", repo.count() == threads && repo.findById(one.getId()).get().getTitle().equals("Updated"));
        check("delete works", repo.deleteById(one.getId()) && repo.count() == threads - 1);

        int backups = storage.backupAll(List.of("reminders.json"));
        check("backup written", backups == 1);
        Files.writeString(dir.resolve("data/reminders.json"), "[{ this is not json");
        List<Reminder> recovered = repo.findAll();
        check("corrupted file restored from backup", recovered.size() == threads - 1);
        check("corrupted copy kept for inspection", Files.list(dir.resolve("data/corrupted")).count() == 1);

        boolean blocked = false;
        try { storage.readAll("../../etc/passwd"); } catch (IllegalArgumentException e) { blocked = true; }
        check("path traversal blocked", blocked);
        List<String> none = new ArrayList<>();
        check("missing file reads as empty list", storage.readAll("does-not-exist.json").size() == none.size());
    }
}
