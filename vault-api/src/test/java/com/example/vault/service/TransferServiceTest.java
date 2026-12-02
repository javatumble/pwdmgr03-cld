package com.example.vault.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.vault.model.Entry;
import com.example.vault.model.ImportResult;
import com.example.vault.support.DbTest;
import com.example.vault.transfer.TransferFormat;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DbTest
class TransferServiceTest {
    @Autowired private TransferService transfer;
    @Autowired private VaultService vault;

    private static final String CSV = "Category,Title,URL,Username,Password,Notes\n"
            + "Banks,First,https://f.example,john,pw1,note\n"
            + "Banks,Second,https://s.example,jane,pw2,\n"
            + "Email,Mail,https://m.example,me,pw3,\n"
            + ",No category,,,pw4,\n";

    @Test
    @DisplayName("import creates categories and entries, blank category means uncategorized")
    void importCsv() {
        ImportResult r = transfer.importText(CSV, TransferFormat.CSV, true);
        assertEquals(4, r.getImported());
        assertEquals(2, r.getCategoriesCreated());
        assertEquals(4, vault.searchEntries(null, null).size());
        assertEquals(1, vault.searchEntries(null, 0).size());
    }

    @Test
    @DisplayName("importing the same file twice skips duplicates, unless asked not to")
    void duplicates() {
        transfer.importText(CSV, TransferFormat.CSV, true);
        ImportResult again = transfer.importText(CSV, TransferFormat.CSV, true);
        assertEquals(0, again.getImported());
        assertEquals(4, again.getSkippedDuplicates());
        ImportResult forced = transfer.importText(CSV, TransferFormat.CSV, false);
        assertEquals(4, forced.getImported());
    }

    @Test
    @DisplayName("rows without a title or URL are skipped and reported")
    void invalidRows() {
        ImportResult r = transfer.importText("Title,URL,Password\n,,only-a-password\nOk,,x\n", TransferFormat.CSV, true);
        assertEquals(1, r.getImported());
        assertEquals(1, r.getSkippedInvalid());
        assertEquals(1, r.getProblems().size());
    }

    @Test
    @DisplayName("bad files give a friendly VaultException")
    void badFiles() {
        assertThrows(VaultException.class, () -> transfer.importText("   ", TransferFormat.CSV, true));
        assertThrows(VaultException.class, () -> transfer.importText("foo,bar\n1,2\n", TransferFormat.CSV, true));
    }

    @Test
    @DisplayName("export then import in text format restores everything")
    void textRoundTrip() {
        transfer.importText(CSV, TransferFormat.CSV, true);
        String exported = transfer.export(TransferFormat.TXT, null);
        assertTrue(exported.contains("=== Banks ==="));
        assertTrue(exported.contains("=== Uncategorized ==="));

        for (Entry e : vault.searchEntries(null, null)) {
            vault.deleteEntry(e.getId());
        }
        ImportResult r = transfer.importText(exported, TransferFormat.TXT, true);
        assertEquals(4, r.getImported());
        List<Entry> back = vault.searchEntries(null, 0);
        assertEquals(1, back.size()); // "Uncategorized" heading maps back to no category
    }

    @Test
    @DisplayName("exporting one category only includes that category")
    void exportOneCategory() {
        transfer.importText(CSV, TransferFormat.CSV, true);
        Integer banks = null;
        for (com.example.vault.model.Category c : vault.listCategories()) {
            if ("Banks".equals(c.getName())) {
                banks = c.getId();
            }
        }
        String csv = transfer.export(TransferFormat.CSV, banks);
        assertTrue(csv.contains("First"));
        assertTrue(csv.contains("Second"));
        assertEquals(3, csv.split("\r\n").length); // header + 2 rows
    }
}
