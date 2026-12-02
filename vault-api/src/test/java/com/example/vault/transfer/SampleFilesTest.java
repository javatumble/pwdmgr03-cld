package com.example.vault.transfer;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The two sample files in src/test/resources/samples describe the same 15 entries. */
class SampleFilesTest {

    private static String load(String name) throws IOException {
        try (InputStream in = SampleFilesTest.class.getResourceAsStream("/samples/" + name)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("CSV and text sample files contain identical entries")
    void sameEntries() throws IOException {
        String csvText = load("sample-import.csv");
        String txtText = load("sample-import.txt");
        assertEquals(TransferFormat.CSV, TransferFormat.detect(csvText));
        assertEquals(TransferFormat.TXT, TransferFormat.detect(txtText));
        List<ImportRecord> csv = TransferFormat.CSV.read(csvText);
        List<ImportRecord> txt = TransferFormat.TXT.read(txtText);
        assertEquals(15, csv.size());
        assertEquals(csv.size(), txt.size());
        for (int i = 0; i < csv.size(); i++) {
            for (Field f : Field.values()) {
                assertEquals(f.get(csv.get(i)), f.get(txt.get(i)), "row " + i + " field " + f);
            }
        }
    }
}
