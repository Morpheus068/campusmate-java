package com.campusmate.storage;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Gives every data file its own read/write lock.
 *
 * Many threads may READ a file at the same time, but a WRITE gets the file
 * exclusively. This prevents two simultaneous requests from overwriting each
 * other's changes (a classic "lost update" problem).
 *
 * Note: locks work inside one running JVM. Do not run two copies of the app on
 * the same data folder.
 */
public class FileLockManager {

    private final Map<String, ReentrantReadWriteLock> locks = new ConcurrentHashMap<>();

    public ReentrantReadWriteLock lockFor(String fileName) {
        return locks.computeIfAbsent(fileName, k -> new ReentrantReadWriteLock(true));
    }
}
