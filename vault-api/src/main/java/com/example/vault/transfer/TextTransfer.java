package com.example.vault.transfer;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads and writes the plain-text format ("=== Category ===" headings and "Label: value" lines). */
public final class TextTransfer {
    private static final Pattern HEADING = Pattern.compile("^\\s*={2,}\\s*(.+?)\\s*={2,}\\s*$");
    private static final Pattern LABEL = Pattern.compile("^\\s*([A-Za-z][A-Za-z \\-_]*?)\\s*:[ \\t]?(.*)$");

    private TextTransfer() { }

    private static String oneLine(String v) {
        return (v == null ? "" : v).replaceAll("\\r?\\n", " ");
    }

    public static String write(List<ImportRecord> rows) {
        StringBuilder out = new StringBuilder();
        String current = null;
        for (ImportRecord r : rows) {
            if (current == null || !current.equals(r.getCategory())) {
                current = r.getCategory();
                out.append("=== ").append(oneLine(current)).append(" ===\n\n");
            }
            String[] notes = (r.getNotes() == null ? "" : r.getNotes()).split("\\r?\\n", -1);
            out.append("Title: ").append(oneLine(r.getTitle())).append('\n')
               .append("URL: ").append(oneLine(r.getUrl())).append('\n')
               .append("Username: ").append(oneLine(r.getUsername())).append('\n')
               .append("Password: ").append(oneLine(r.getPassword())).append('\n')
               .append("Notes: ").append(notes[0]).append('\n');
            for (int i = 1; i < notes.length; i++) {
                out.append("  ").append(notes[i]).append('\n'); // continuation lines are indented
            }
            out.append('\n');
        }
        return out.toString();
    }

    /** Small helper object so the parser can keep its "current entry" between lines. */
    private static final class State {
        final List<ImportRecord> records = new ArrayList<>();
        ImportRecord cur;
        Field last;
        String category = "";

        void flush() {
            if (cur != null && (!cur.getTitle().isEmpty() || !cur.getUrl().isEmpty()
                    || !cur.getUsername().isEmpty() || !cur.getPassword().isEmpty())) {
                records.add(cur);
            }
            cur = null;
            last = null;
        }
    }

    public static List<ImportRecord> read(String text) {
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        State s = new State();
        for (String line : text.split("\\r?\\n", -1)) {
            Matcher h = HEADING.matcher(line);
            if (h.matches()) {
                s.flush();
                s.category = h.group(1);
                continue;
            }
            // A truly empty line ends an entry. A whitespace-only line is a blank line inside Notes.
            if (line.trim().isEmpty()) {
                if (!line.isEmpty() && s.cur != null && s.last == Field.NOTES) {
                    s.cur.setNotes(s.cur.getNotes() + "\n");
                    continue;
                }
                s.flush();
                continue;
            }
            // Indented line after Notes: continuation of the notes.
            if (Character.isWhitespace(line.charAt(0)) && s.cur != null && s.last == Field.NOTES) {
                String extra = line.startsWith("  ") ? line.substring(2) : line.substring(1);
                s.cur.setNotes(s.cur.getNotes() + "\n" + extra);
                continue;
            }
            Matcher m = LABEL.matcher(line);
            Field field = m.matches() ? Field.fromName(m.group(1)) : null;
            if (field == null) {
                if (s.cur != null && s.last == Field.NOTES) {
                    s.cur.setNotes(s.cur.getNotes() + "\n" + line.trim());
                }
                continue;
            }
            // A second "Title" means a new entry started without a blank line in between.
            if (field == Field.TITLE && s.cur != null && !s.cur.getTitle().isEmpty()) {
                s.flush();
            }
            if (s.cur == null) {
                s.cur = new ImportRecord();
                s.cur.setCategory(s.category);
            }
            String raw = m.group(2);
            field.set(s.cur, field == Field.NOTES ? raw : raw.trim());
            s.last = field;
        }
        s.flush();
        for (ImportRecord r : s.records) {
            r.setNotes(r.getNotes().replaceAll("\\s+$", ""));
        }
        return s.records;
    }
}
