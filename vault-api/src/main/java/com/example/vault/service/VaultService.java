package com.example.vault.service;

import com.example.vault.dao.CategoryDao;
import com.example.vault.dao.EntryDao;
import com.example.vault.model.Category;
import com.example.vault.model.Entry;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The rules for entries and categories. Controllers call this; this calls the DAOs. */
@Service
@Transactional
public class VaultService {
    public static final int MAX_NAME = 100;

    private final CategoryDao categories;
    private final EntryDao entries;

    public VaultService(CategoryDao categories, EntryDao entries) {
        this.categories = categories;
        this.entries = entries;
    }

    // ---------------- categories ----------------

    @Transactional(readOnly = true)
    public List<Category> listCategories() {
        return categories.findAllWithCounts();
    }

    public Category addCategory(String name) {
        String clean = cleanCategoryName(name);
        if (categories.findByName(clean) != null) {
            throw new VaultException("A category called \"" + clean + "\" already exists.");
        }
        categories.insert(clean);
        return categories.findByName(clean);
    }

    public void renameCategory(int id, String name) {
        String clean = cleanCategoryName(name);
        Category existing = categories.findByName(clean);
        if (existing != null && existing.getId() != id) {
            throw new VaultException("A category called \"" + clean + "\" already exists.");
        }
        if (categories.rename(id, clean) == 0) {
            throw new NotFoundException("Category not found.");
        }
    }

    /** Deleting a category keeps its entries; they become "Uncategorized" (ON DELETE SET NULL). */
    public void deleteCategory(int id) {
        if (categories.delete(id) == 0) {
            throw new NotFoundException("Category not found.");
        }
    }

    /** Finds a category by name, creating it when missing. Blank means "no category". */
    public Category findOrCreateCategory(String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        String clean = cleanCategoryName(name);
        Category c = categories.findByName(clean);
        if (c == null) {
            categories.insert(clean);
            c = categories.findByName(clean);
        }
        return c;
    }

    private String cleanCategoryName(String name) {
        String clean = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) {
            throw new VaultException("Enter a category name.");
        }
        if (clean.length() > MAX_NAME) {
            throw new VaultException("The category name can have at most " + MAX_NAME + " characters.");
        }
        return clean;
    }

    // ---------------- entries ----------------

    @Transactional(readOnly = true)
    public List<Entry> searchEntries(String search, Integer categoryId) {
        return entries.search(search, categoryId);
    }

    @Transactional(readOnly = true)
    public int countUncategorized() {
        return entries.search(null, EntryDao.UNCATEGORIZED).size();
    }

    @Transactional(readOnly = true)
    public Entry getEntry(int id) {
        Entry e = entries.findById(id);
        if (e == null) {
            throw new NotFoundException("Entry not found.");
        }
        return e;
    }

    public void addEntry(Entry e) {
        normalize(e);
        checkCategoryExists(e.getCategoryId());
        entries.insert(e);
    }

    public void updateEntry(Entry e) {
        normalize(e);
        checkCategoryExists(e.getCategoryId());
        if (entries.update(e) == 0) {
            throw new NotFoundException("Entry not found.");
        }
    }

    public void deleteEntry(int id) {
        if (entries.delete(id) == 0) {
            throw new NotFoundException("Entry not found.");
        }
    }

    private void checkCategoryExists(Integer id) {
        if (id != null && categories.findById(id) == null) {
            throw new VaultException("The selected category no longer exists.");
        }
    }

    /** Trims the harmless fields. The password is stored exactly as typed. */
    private void normalize(Entry e) {
        e.setTitle(nz(e.getTitle()).trim());
        e.setUrl(nz(e.getUrl()).trim());
        e.setUsername(nz(e.getUsername()).trim());
        e.setPassword(nz(e.getPassword()));
        e.setNotes(nz(e.getNotes()));
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
