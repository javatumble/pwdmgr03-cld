package com.example.vault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class LoginAttemptTrackerTest {

    /** A clock we can move forward by hand, so the test does not have to wait. */
    private static final class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration d) { now = now.plus(d); }
        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    @DisplayName("locks after the maximum number of failures and unlocks when the time is over")
    void locksAndUnlocks() {
        MutableClock clock = new MutableClock();
        LoginAttemptTracker t = new LoginAttemptTracker(3, 10, clock);
        t.recordFailure("ip");
        t.recordFailure("ip");
        assertFalse(t.isLocked("ip"));
        t.recordFailure("ip");
        assertTrue(t.isLocked("ip"));
        assertEquals(10, t.minutesLeft("ip"));

        clock.advance(Duration.ofMinutes(4));
        assertEquals(6, t.minutesLeft("ip"));
        clock.advance(Duration.ofMinutes(6));
        assertFalse(t.isLocked("ip"));
    }

    @Test
    @DisplayName("each client is counted separately and a success resets the count")
    void separateClientsAndReset() {
        LoginAttemptTracker t = new LoginAttemptTracker(2, 5, new MutableClock());
        t.recordFailure("a");
        t.recordFailure("b");
        t.reset("a");
        t.recordFailure("a");
        assertFalse(t.isLocked("a"));
        t.recordFailure("b");
        assertTrue(t.isLocked("b"));
        assertFalse(t.isLocked("a"));
    }
}
