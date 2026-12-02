package com.example.vault.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Locks a client out for a while after too many wrong passwords. Kept in memory. */
public class LoginAttemptTracker {
    private static final class Record {
        int failures;
        Instant lockedUntil;
    }

    private final int maxAttempts;
    private final Duration lockTime;
    private final Clock clock;
    private final ConcurrentMap<String, Record> records = new ConcurrentHashMap<>();

    public LoginAttemptTracker(int maxAttempts, int lockMinutes, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.lockTime = Duration.ofMinutes(lockMinutes);
        this.clock = clock;
    }

    public boolean isLocked(String key) {
        return minutesLeft(key) > 0;
    }

    /** Whole minutes (rounded up) until the lock ends; 0 when not locked. */
    public long minutesLeft(String key) {
        Record r = records.get(key);
        if (r == null || r.lockedUntil == null) {
            return 0;
        }
        long seconds = Duration.between(clock.instant(), r.lockedUntil).getSeconds();
        if (seconds <= 0) {
            records.remove(key);
            return 0;
        }
        return (seconds + 59) / 60;
    }

    public synchronized void recordFailure(String key) {
        Record r = records.computeIfAbsent(key, k -> new Record());
        r.failures++;
        if (r.failures >= maxAttempts) {
            r.lockedUntil = clock.instant().plus(lockTime);
            r.failures = 0;
        }
    }

    public void reset(String key) {
        records.remove(key);
    }
}
