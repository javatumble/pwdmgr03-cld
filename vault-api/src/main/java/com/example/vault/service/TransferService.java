package com.example.vault.service;

import com.example.vault.dao.EntryDao;
import com.example.vault.model.Category;
import com.example.vault.model.Entry;
import com.example.vault.model.ImportResult;
import com.example.vault.transfer.ImportRecord;
import com.example.vault.transfer.TransferException;
import com.example.vault.transfer.TransferFormat;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Export entries to CSV / text, and import them back. */
@Service
@Transactional
public class TransferService {
    public static final String UNCATEGORIZED = "Uncategorized";
    private static final int MAX_ROWS = 5000;

    private final EntryDao entries;
    private final VaultService vault;

    public TransferService(EntryDao entries, VaultService vault) {
        this.entries = entries;
        this.vault = vault;
    }

    /** Builds the file content for all entries, or only those of one category. */
    @Transactional(readOnly = true)
    public String export(TransferFormat format, Integer categoryId) {
        List<ImportRecord> rows = new ArrayList<>();
        for (Entry e : entries.search(null, categoryId)) {
            ImportRecord r = new ImportRecord();
            r.setCategory(e.getCategoryName() == null ? UNCATEGORIZED : e.getCategoryName());
            r.setTitle(e.getTitle());
            r.setUrl(e.getUrl());
            r.setUsername(e.getUsername());
            r.setPassword(e.getPassword());
            r.setNotes(e.getNotes());
            rows.add(r);
        }
        return format.write(rows);
    }

    /** Reads the text in the given format and saves every valid row. All or nothing: errors roll back. */
    public ImportResult importText(String text, TransferFormat format, boolean skipDuplicates) {
        if (text == null || text.trim().isEmpty()) {
            throw new VaultException("The file is empty.");
        }
        List<ImportRecord> records;
        try {
            records = format.read(text);
        } catch (TransferException ex) {
            throw new VaultException(ex.getMessage());
        }
        if (records.size() > MAX_ROWS) {
            throw new VaultException("Too many rows. Import at most " + MAX_ROWS + " entries at a time.");
        }
        int categoriesBefore = vault.listCategories().size();
        ImportResult result = new ImportResult();
        int line = 0;
        for (ImportRecord r : records) {
            line++;
            String title = r.getTitle().trim().isEmpty() ? r.getUrl().trim() : r.getTitle().trim();
            if (title.isEmpty()) {
                result.setSkippedInvalid(result.getSkippedInvalid() + 1);
                result.getProblems().add("Entry " + line + ": no title or URL, skipped.");
                continue;
            }
            String categoryName = UNCATEGORIZED.equalsIgnoreCase(r.getCategory().trim()) ? "" : r.getCategory();
            Category cat;
            try {
                cat = vault.findOrCreateCategory(categoryName);
            } catch (VaultException ex) {
                result.setSkippedInvalid(result.getSkippedInvalid() + 1);
                result.getProblems().add("Entry " + line + ": " + ex.getMessage());
                continue;
            }
            Integer catId = cat == null ? null : cat.getId();
            Entry e = new Entry();
            e.setCategoryId(catId);
            e.setTitle(cut(title, 255));
            e.setUrl(cut(r.getUrl().trim(), 2048));
            e.setUsername(cut(r.getUsername().trim(), 255));
            e.setPassword(cut(r.getPassword(), 512));
            e.setNotes(cut(r.getNotes(), 4000));
            if (skipDuplicates && entries.exists(catId, e.getTitle(), e.getUrl(), e.getUsername())) {
                result.setSkippedDuplicates(result.getSkippedDuplicates() + 1);
                continue;
            }
            entries.insert(e);
            result.setImported(result.getImported() + 1);
        }
        result.setCategoriesCreated(vault.listCategories().size() - categoriesBefore);
        return result;
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }
}
