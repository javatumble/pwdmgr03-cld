package com.example.vault.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.vault.model.Category;
import com.example.vault.model.Entry;
import com.example.vault.support.DbTest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DbTest
class EntryDaoTest {
    @Autowired private EntryDao entries;
    @Autowired private CategoryDao categories;
    private Integer banks;

    private Entry entry(Integer cat, String title, String user, String notes) {
        Entry e = new Entry();
        e.setCategoryId(cat);
        e.setTitle(title);
        e.setUrl("https://" + title.toLowerCase().replace(" ", "") + ".example");
        e.setUsername(user);
        e.setPassword("pw-" + title);
        e.setNotes(notes);
        return e;
    }

    @BeforeEach
    void data() {
        categories.insert("Banks");
        banks = categories.findByName("Banks").getId();
        entries.insert(entry(banks, "First National", "john", "checking"));
        entries.insert(entry(banks, "Credit Union", "jdoe", "100% safe"));
        entries.insert(entry(null, "Gym", "me", ""));
    }

    @Test
    @DisplayName("insert stores every field, including the plain-text password and timestamps")
    void insertAndFind() {
        Entry found = entries.search("first national", null).get(0);
        Entry again = entries.findById(found.getId());
        assertEquals("pw-First National", again.getPassword());
        assertEquals("Banks", again.getCategoryName());
        assertNotNull(again.getCreatedAt());
    }

    @Test
    @DisplayName("search is case-insensitive and looks in title, username, notes and category name")
    void searchColumns() {
        assertEquals(1, entries.search("FIRST", null).size());
        assertEquals(1, entries.search("jdoe", null).size());
        assertEquals(1, entries.search("checking", null).size());
        assertEquals(2, entries.search("banks", null).size());
        assertEquals(0, entries.search("nothing-like-this", null).size());
    }

    @Test
    @DisplayName("% and _ typed by the user are not treated as wildcards")
    void likeCharactersAreEscaped() {
        assertEquals(1, entries.search("100%", null).size());
        assertEquals(1, entries.search("%", null).size()); // only "100% safe" contains a real %
        assertEquals(0, entries.search("first_national", null).size());
    }

    @Test
    @DisplayName("category filter: one category, uncategorized, or all")
    void categoryFilter() {
        assertEquals(2, entries.search(null, banks).size());
        List<Entry> none = entries.search(null, EntryDao.UNCATEGORIZED);
        assertEquals(1, none.size());
        assertNull(none.get(0).getCategoryId());
        assertEquals(3, entries.search(null, null).size());
    }

    @Test
    @DisplayName("update changes the row and delete removes it")
    void updateAndDelete() {
        Entry e = entries.search("gym", null).get(0);
        e.setTitle("Gym Plus");
        e.setCategoryId(banks);
        assertEquals(1, entries.update(e));
        assertEquals("Gym Plus", entries.findById(e.getId()).getTitle());
        assertEquals(1, entries.delete(e.getId()));
        assertNull(entries.findById(e.getId()));
        assertEquals(0, entries.delete(e.getId()));
    }

    @Test
    @DisplayName("deleting a category keeps its entries as uncategorized")
    void categoryDeleteKeepsEntries() {
        categories.delete(banks);
        assertEquals(3, entries.count());
        assertEquals(3, entries.search(null, EntryDao.UNCATEGORIZED).size());
    }

    @Test
    @DisplayName("exists finds duplicates ignoring case, with and without a category")
    void duplicates() {
        assertTrue(entries.exists(banks, "FIRST NATIONAL", "https://firstnational.example", "JOHN"));
        assertFalse(entries.exists(banks, "First National", "https://firstnational.example", "someone else"));
        assertTrue(entries.exists(null, "Gym", "https://gym.example", "me"));
        Category c = categories.findByName("banks");
        assertNotNull(c);
    }
}
