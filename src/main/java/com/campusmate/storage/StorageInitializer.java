package com.campusmate.storage;

import com.campusmate.model.SystemSettings;
import com.campusmate.repository.Repositories;
import java.util.logging.Logger;

/**
 * Prepares the data folder at startup.
 *  - Creates any missing JSON file as an empty array.
 *  - NEVER overwrites an existing file.
 *  - Seeds demo data only on the very first run (when users.json did not exist).
 */
public class StorageInitializer {

    private static final Logger LOG = Logger.getLogger(StorageInitializer.class.getName());

    private final JsonFileStorage storage;
    private final Repositories repos;
    private final DemoDataSeeder seeder;

    public StorageInitializer(JsonFileStorage storage, Repositories repos, DemoDataSeeder seeder) {
        this.storage = storage;
        this.repos = repos;
        this.seeder = seeder;
    }

    public void initialize(boolean seedDemoData) {
        boolean firstRun = !storage.exists("users.json");
        for (String file : repos.fileNames()) storage.createIfMissing(file);
        if (repos.settings.count() == 0) repos.settings.save(new SystemSettings());
        if (firstRun && seedDemoData) {
            LOG.info("First run detected - creating demo data in " + storage.getDataDir());
            seeder.seed();
        } else if (firstRun) {
            seeder.seedAdminOnly();
        }
    }
}
