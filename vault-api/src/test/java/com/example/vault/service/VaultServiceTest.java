package com.example.vault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.vault.model.Category;
import com.example.vault.model.Entry;
import com.example.vault.support.DbTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DbTest
class VaultServiceTest {
    @Autowired private VaultService vault;

    @Test
    @DisplayName("categories: add trims and rejects blanks and duplicates (any letter case)")
    void categoryRules() {
        Category c = vault.addCategory("  Home   utilities ");
        assertEquals("Home utilities", c.getName());
        assertThrows(VaultException.class, () -> vault.addCategory("home UTILITIES"));
        assertThrows(VaultException.class, () -> vault.addCategory("   "));
    }

    @Test
    @DisplayName("categories: rename to its own name is fine, to another category's name is not")
    void renameRules() {
        Category a = vault.addCategory("A");
        vault.addCategory("B");
        vault.renameCategory(a.getId(), "a"); // same category, different case: allowed
        assertThrows(VaultException.class, () -> vault.renameCategory(a.getId(), "B"));
        assertThrows(NotFoundException.class, () -> vault.renameCategory(99999, "Z"));
    }

    @Test
    @DisplayName("entries: the password is stored exactly as typed, other fields are trimmed")
    void entryRoundTrip() {
        Entry e = new Entry();
        e.setTitle("  Bank ");
        e.setUsername(" me ");
        e.setPassword("  spaces and \"quotes\"  ");
        vault.addEntry(e);
        Entry saved = vault.searchEntries("bank", null).get(0);
        assertEquals("Bank", saved.getTitle());
        assertEquals("me", saved.getUsername());
        assertEquals("  spaces and \"quotes\"  ", saved.getPassword());
    }

    @Test
    @DisplayName("entries: unknown ids and unknown categories are rejected")
    void missingThings() {
        assertThrows(NotFoundException.class, () -> vault.getEntry(424242));
        assertThrows(NotFoundException.class, () -> vault.deleteEntry(424242));
        Entry e = new Entry();
        e.setTitle("X");
        e.setCategoryId(424242);
        assertThrows(VaultException.class, () -> vault.addEntry(e));
    }

    @Test
    @DisplayName("deleting a category keeps the entries")
    void deleteCategory() {
        Category c = vault.addCategory("Temp");
        Entry e = new Entry();
        e.setTitle("Keep me");
        e.setCategoryId(c.getId());
        vault.addEntry(e);
        vault.deleteCategory(c.getId());
        Entry kept = vault.searchEntries("keep me", null).get(0);
        assertNull(kept.getCategoryId());
        assertTrue(vault.listCategories().isEmpty());
    }
}
