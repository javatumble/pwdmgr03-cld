package com.example.vault.transfer;

import java.util.ArrayList;
import java.util.List;

/** Reads and writes the CSV format. No libraries: a small state machine handles quotes. */
public final class CsvTransfer {
    private CsvTransfer() { }

    public static String escape(String v) {
        String s = v == null ? "" : v;
        if (s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    /** Builds a CSV file. Rows must already be sorted by category, then title. */
    public static String write(List<ImportRecord> rows) {
        StringBuilder sb = new StringBuilder("Category,Title,URL,Username,Password,Notes\r\n");
        for (ImportRecord r : rows) {
            sb.append(escape(r.getCategory())).append(',')
              .append(escape(r.getTitle())).append(',')
              .append(escape(r.getUrl())).append(',')
              .append(escape(r.getUsername())).append(',')
              .append(escape(r.getPassword())).append(',')
              .append(escape(r.getNotes())).append("\r\n");
        }
        return sb.toString();
    }

    /** Splits CSV text into rows of cells, honouring "quoted, cells" and doubled quotes. */
    static List<List<String>> parseRows(String text) {
        if (text.startsWith("﻿")) {
            text = text.substring(1);
        }
        char delim = detectDelimiter(text);
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(ch);
                }
            } else if (ch == '"' && field.length() == 0) {
                inQuotes = true;
            } else if (ch == delim) {
                row.add(field.toString());
                field.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(field.toString());
                field.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else {
                field.append(ch);
            }
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        List<List<String>> result = new ArrayList<>();
        for (List<String> r : rows) {
            boolean blank = true;
            for (String c : r) {
                if (!c.trim().isEmpty()) {
                    blank = false;
                    break;
                }
            }
            if (!blank) {
                result.add(r);
            }
        }
        return result;
    }

    /** Excel in some countries uses ; and spreadsheets can export tabs, so pick the most frequent. */
    private static char detectDelimiter(String text) {
        int nl = text.indexOf('\n');
        String first = nl < 0 ? text : text.substring(0, nl);
        char best = ',';
        int bestCount = -1;
        for (char d : new char[] {',', ';', '\t'}) {
            int count = 0;
            for (int i = 0; i < first.length(); i++) {
                if (first.charAt(i) == d) {
                    count++;
                }
            }
            if (count > bestCount) {
                best = d;
                bestCount = count;
            }
        }
        return best;
    }

    public static List<ImportRecord> read(String text) {
        List<List<String>> rows = parseRows(text);
        List<ImportRecord> records = new ArrayList<>();
        if (rows.isEmpty()) {
            return records;
        }
        List<String> header = rows.get(0);
        Field[] map = new Field[header.size()];
        boolean known = false;
        for (int i = 0; i < map.length; i++) {
            map[i] = Field.fromName(header.get(i));
            if (map[i] != null && map[i] != Field.CATEGORY && map[i] != Field.NOTES) {
                known = true;
            }
        }
        if (!known) {
            throw new TransferException("The CSV needs a header row with column names such as "
                    + "Category, Title, URL, Username, Password, Notes.");
        }
        for (List<String> cells : rows.subList(1, rows.size())) {
            ImportRecord rec = new ImportRecord();
            for (int i = 0; i < cells.size() && i < map.length; i++) {
                Field f = map[i];
                if (f == null || !f.get(rec).isEmpty()) {
                    continue;
                }
                String cell = cells.get(i);
                f.set(rec, (f == Field.PASSWORD || f == Field.NOTES) ? cell : cell.trim());
            }
            records.add(rec);
        }
        return records;
    }
}
