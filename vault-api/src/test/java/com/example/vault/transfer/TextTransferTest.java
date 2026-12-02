package com.example.vault.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TextTransferTest {

    private static ImportRecord rec(String cat, String title, String pw, String notes) {
        ImportRecord r = new ImportRecord();
        r.setCategory(cat);
        r.setTitle(title);
        r.setUrl("https://" + title.toLowerCase().replace(' ', '-') + ".example");
        r.setUsername("user");
        r.setPassword(pw);
        r.setNotes(notes);
        return r;
    }

    @Test
    @DisplayName("write starts each category with a === heading, once")
    void writesHeadings() {
        String text = TextTransfer.write(Arrays.asList(
                rec("Banks", "One", "p1", ""), rec("Banks", "Two", "p2", ""), rec("Email", "Three", "p3", "")));
        assertTrue(text.startsWith("=== Banks ===\n\nTitle: One\n"));
        assertEquals(1, text.split("=== Banks ===", -1).length - 1);
        assertTrue(text.contains("=== Email ===\n\nTitle: Three\n"));
    }

    @Test
    @DisplayName("write then read gives back the same data, including multi-line notes")
    void roundTrip() {
        List<ImportRecord> in = Arrays.asList(
                rec("Banks", "One", "p:1!", "first line\nsecond line"),
                rec("Email", "Two", "p2", ""));
        List<ImportRecord> out = TextTransfer.read(TextTransfer.write(in));
        assertEquals(2, out.size());
        assertEquals("Banks", out.get(0).getCategory());
        assertEquals("p:1!", out.get(0).getPassword());
        assertEquals("first line\nsecond line", out.get(0).getNotes());
        assertEquals("Email", out.get(1).getCategory());
    }

    @Test
    @DisplayName("read accepts label aliases and a new Title without a blank line")
    void readsAliasesAndImplicitBreaks() {
        String text = "=== Work ===\nName: A\nLogin: a@x.com\nPass: 1\nName: B\nLogin: b@x.com\nPass: 2\n";
        List<ImportRecord> out = TextTransfer.read(text);
        assertEquals(2, out.size());
        assertEquals("A", out.get(0).getTitle());
        assertEquals("b@x.com", out.get(1).getUsername());
        assertEquals("Work", out.get(1).getCategory());
    }

    @Test
    @DisplayName("read keeps colons inside values")
    void keepsColons() {
        List<ImportRecord> out = TextTransfer.read("Title: A\nURL: https://a.example:8443/x\nPassword: a:b:c\n");
        assertEquals("https://a.example:8443/x", out.get(0).getUrl());
        assertEquals("a:b:c", out.get(0).getPassword());
    }

    @Test
    @DisplayName("read skips blocks that have no title, URL, username or password")
    void skipsEmptyBlocks() {
        assertEquals(1, TextTransfer.read("Notes: just a note\n\nTitle: Real\n").size());
    }
}
