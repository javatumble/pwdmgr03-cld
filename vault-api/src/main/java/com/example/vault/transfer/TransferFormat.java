package com.example.vault.transfer;

import java.util.List;
import java.util.regex.Pattern;

/** The two supported file formats, and a guesser for when the user does not say. */
public enum TransferFormat {
    CSV("csv", "text/csv"),
    TXT("txt", "text/plain");

    private static final Pattern HEADING = Pattern.compile("(?m)^\\s*={2,}\\s*.+?\\s*={2,}\\s*$");
    private static final Pattern FIRST_LABEL = Pattern.compile("^\\s*([A-Za-z][A-Za-z \\-_]*?)\\s*:");

    private final String extension;
    private final String contentType;

    TransferFormat(String extension, String contentType) {
        this.extension = extension;
        this.contentType = contentType;
    }

    public String getExtension() { return extension; }
    public String getContentType() { return contentType; }

    public List<ImportRecord> read(String text) {
        return this == CSV ? CsvTransfer.read(text) : TextTransfer.read(text);
    }

    public String write(List<ImportRecord> rows) {
        return this == CSV ? CsvTransfer.write(rows) : TextTransfer.write(rows);
    }

    /** Returns CSV or TXT from "csv"/"txt"; anything else (including "auto") means "guess from the content". */
    public static TransferFormat of(String requested, String text) {
        if ("csv".equalsIgnoreCase(requested)) {
            return CSV;
        }
        if ("txt".equalsIgnoreCase(requested) || "text".equalsIgnoreCase(requested)) {
            return TXT;
        }
        return detect(text);
    }

    public static TransferFormat detect(String text) {
        if (HEADING.matcher(text).find()) {
            return TXT;
        }
        String clean = text.startsWith("﻿") ? text.substring(1) : text;
        for (String line : clean.split("\\r?\\n")) {
            if (line.trim().isEmpty()) {
                continue;
            }
            java.util.regex.Matcher m = FIRST_LABEL.matcher(line);
            return m.find() && Field.fromName(m.group(1)) != null ? TXT : CSV;
        }
        return CSV;
    }
}
