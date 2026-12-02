package com.example.vault.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TransferFormatTest {

    @Test
    @DisplayName("an explicit format wins over detection")
    void explicitFormat() {
        assertEquals(TransferFormat.CSV, TransferFormat.of("csv", "=== A ==="));
        assertEquals(TransferFormat.TXT, TransferFormat.of("TXT", "Title,URL"));
    }

    @Test
    @DisplayName("detect recognises both formats")
    void detects() {
        assertEquals(TransferFormat.TXT, TransferFormat.detect("=== Banks ===\n\nTitle: A\n"));
        assertEquals(TransferFormat.TXT, TransferFormat.detect("\n\nTitle: A\nPassword: x\n"));
        assertEquals(TransferFormat.CSV, TransferFormat.detect("Category,Title,URL\nBanks,A,x\n"));
        assertEquals(TransferFormat.CSV, TransferFormat.detect(""));
    }

    @Test
    @DisplayName("field names are matched case-insensitively with aliases")
    void fieldAliases() {
        assertEquals(Field.USERNAME, Field.fromName(" E-Mail "));
        assertEquals(Field.TITLE, Field.fromName("Site_Name".replace("_", " ")));
        assertEquals(Field.PASSWORD, Field.fromName("PWD"));
        assertEquals(null, Field.fromName("colour"));
    }
}
