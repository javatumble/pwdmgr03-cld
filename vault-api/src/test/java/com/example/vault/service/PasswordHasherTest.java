package com.example.vault.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PasswordHasherTest {
    private final PasswordHasher hasher = new PasswordHasher();

    @Test
    @DisplayName("the right password matches, a wrong one does not")
    void matchesOnlyTheRightPassword() {
        String salt = hasher.newSalt();
        String hash = hasher.hash("correct horse", salt);
        assertTrue(hasher.matches("correct horse", salt, hash));
        assertFalse(hasher.matches("Correct horse", salt, hash));
        assertFalse(hasher.matches("", salt, hash));
    }

    @Test
    @DisplayName("the same password with different salts gives different hashes")
    void saltChangesTheHash() {
        String a = hasher.newSalt();
        String b = hasher.newSalt();
        assertNotEquals(a, b);
        assertNotEquals(hasher.hash("pw", a), hasher.hash("pw", b));
    }

    @Test
    @DisplayName("the hash never contains the password and fits the database column")
    void hashIsOpaqueAndShort() {
        String hash = hasher.hash("hunter2hunter2", hasher.newSalt());
        assertFalse(hash.contains("hunter2"));
        assertTrue(hash.length() <= 128);
    }
}
