package com.campusmate.web;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window counter used for login throttling and AI rate limits.
 * Short-lived counters are kept in memory on purpose: they are not
 * application data and may reset when the server restarts.
 */
public class RateLimiter {

    private final Map<String, Deque<Long>> events = new ConcurrentHashMap<>();

    public void record(String key) {
        Deque<Long> q = events.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) { q.addLast(System.currentTimeMillis()); }
    }

    public int count(String key, Duration window) {
        Deque<Long> q = events.get(key);
        if (q == null) return 0;
        long cutoff = System.currentTimeMillis() - window.toMillis();
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst() < cutoff) q.pollFirst();
            return q.size();
        }
    }

    /** Records an event only if fewer than max happened in the window. */
    public boolean tryAcquire(String key, int max, Duration window) {
        Deque<Long> q = events.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            long cutoff = System.currentTimeMillis() - window.toMillis();
            while (!q.isEmpty() && q.peekFirst() < cutoff) q.pollFirst();
            if (q.size() >= max) return false;
            q.addLast(System.currentTimeMillis());
            return true;
        }
    }

    public void reset(String key) { events.remove(key); }
}
