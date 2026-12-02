package com.example.vault.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CsvTransferTest {

    private static ImportRecord rec(String cat, String title, String url, String user, String pw, String notes) {
        ImportRecord r = new ImportRecord();
        r.setCategory(cat);
        r.setTitle(title);
        r.setUrl(url);
        r.setUsername(user);
        r.setPassword(pw);
        r.setNotes(notes);
        return r;
    }

    @Test
    @DisplayName("escape quotes cells that contain commas, quotes or line breaks")
    void escapesSpecialCharacters() {
        assertEquals("plain", CsvTransfer.escape("plain"));
        assertEquals("\"a,b\"", CsvTransfer.escape("a,b"));
        assertEquals("\"say \"\"hi\"\"\"", CsvTransfer.escape("say \"hi\""));
        assertEquals("\"line1\nline2\"", CsvTransfer.escape("line1\nline2"));
        assertEquals("", CsvTransfer.escape(null));
    }

    @Test
    @DisplayName("write puts a header first and uses CRLF line endings")
    void writesHeaderAndCrlf() {
        String csv = CsvTransfer.write(Arrays.asList(rec("Banks", "A", "", "u", "p", "")));
        assertTrue(csv.startsWith("Category,Title,URL,Username,Password,Notes\r\n"));
        assertTrue(csv.endsWith("Banks,A,,u,p,\r\n"));
    }

    @Test
    @DisplayName("write then read gives back the same data, including tricky characters")
    void roundTrip() {
        List<ImportRecord> in = Arrays.asList(
                rec("Banks", "Credit Union, Main", "https://x.example", "me@x.com", "p\"w,d", "line1\nline2"),
                rec("Email", "Mail", "", "", " spaced ", ""));
        List<ImportRecord> out = CsvTransfer.read(CsvTransfer.write(in));
        assertEquals(2, out.size());
        assertEquals("Credit Union, Main", out.get(0).getTitle());
        assertEquals("p\"w,d", out.get(0).getPassword());
        assertEquals("line1\nline2", out.get(0).getNotes());
        assertEquals(" spaced ", out.get(1).getPassword()); // passwords are never trimmed
    }

    @Test
    @DisplayName("read understands alternative column names in any order")
    void readsAliases() {
        List<ImportRecord> out = CsvTransfer.read("Login,Website,Name,Pwd,Group\nbob,http://a.com,Site A,secret,Work\n");
        assertEquals(1, out.size());
        ImportRecord r = out.get(0);
        assertEquals("bob", r.getUsername());
        assertEquals("http://a.com", r.getUrl());
        assertEquals("Site A", r.getTitle());
        assertEquals("secret", r.getPassword());
        assertEquals("Work", r.getCategory());
    }

    @Test
    @DisplayName("read accepts semicolon separated files and a BOM")
    void readsSemicolonsAndBom() {
        List<ImportRecord> out = CsvTransfer.read("﻿Title;Username;Password\nA;u;p\n");
        assertEquals(1, out.size());
        assertEquals("u", out.get(0).getUsername());
    }

    @Test
    @DisplayName("read ignores blank lines")
    void ignoresBlankLines() {
        assertEquals(2, CsvTransfer.read("Title,Password\n\nA,1\n\n\nB,2\n\n").size());
    }

    @Test
    @DisplayName("read rejects a file without a recognisable header row")
    void rejectsMissingHeader() {
        TransferException ex = assertThrows(TransferException.class, () -> CsvTransfer.read("foo,bar\n1,2\n"));
        assertTrue(ex.getMessage().contains("header"));
    }
}
