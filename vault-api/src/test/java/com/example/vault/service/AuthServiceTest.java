package com.example.vault.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.vault.support.DbTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DbTest
class AuthServiceTest {
    @Autowired private AuthService auth;

    @Test
    @DisplayName("before setup nobody can log in")
    void notSetUp() {
        assertFalse(auth.isSetUp());
        assertFalse(auth.authenticate("admin", "whatever1"));
    }

    @Test
    @DisplayName("setup creates the account; login works with the right username and password only")
    void setupAndLogin() {
        auth.setUp("Admin", "longenough1");
        assertTrue(auth.isSetUp());
        assertTrue(auth.authenticate("admin", "longenough1")); // username is not case-sensitive
        assertFalse(auth.authenticate("admin", "longenough2"));
        assertFalse(auth.authenticate("other", "longenough1"));
        assertThrows(VaultException.class, () -> auth.setUp("again", "longenough1"));
    }

    @Test
    @DisplayName("short passwords are rejected")
    void shortPassword() {
        assertThrows(VaultException.class, () -> auth.setUp("admin", "short"));
    }

    @Test
    @DisplayName("changing the password needs the current one")
    void changePassword() {
        auth.setUp("admin", "longenough1");
        assertThrows(VaultException.class, () -> auth.changePassword("wrong-current", "brandnew123"));
        auth.changePassword("longenough1", "brandnew123");
        assertFalse(auth.authenticate("admin", "longenough1"));
        assertTrue(auth.authenticate("admin", "brandnew123"));
    }
}
