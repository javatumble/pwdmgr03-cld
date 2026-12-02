package com.example.vault.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class EntryDefaultsTest {
    @Test
    @DisplayName("a new Entry has empty strings (not null) so forms and checks never hit a NullPointerException")
    void defaults() {
        Entry e = new Entry();
        assertNull(e.getId());
        assertNull(e.getCategoryId());
        assertEquals("", e.getTitle());
        assertEquals("", e.getPassword());
        assertEquals("", e.getNotes());
    }
}
