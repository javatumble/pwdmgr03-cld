package com.example.vault.web;

import com.example.vault.model.ImportResult;
import com.example.vault.service.TransferService;
import com.example.vault.service.VaultException;
import com.example.vault.transfer.TransferFormat;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Export a file, import file content. The browser reads the chosen file and sends its text as JSON. */
@RestController
public class TransferApiController {
    private final TransferService transfer;

    public TransferApiController(TransferService transfer) {
        this.transfer = transfer;
    }

    public static class ImportBody {
        private String text;
        private String format = "auto";
        private boolean skipDuplicates = true;
        public String getText() { return text; }
        public void setText(String text) { this.text = text; }
        public String getFormat() { return format; }
        public void setFormat(String format) { this.format = format; }
        public boolean isSkipDuplicates() { return skipDuplicates; }
        public void setSkipDuplicates(boolean skipDuplicates) { this.skipDuplicates = skipDuplicates; }
    }

    /** Answers with the file itself (not JSON) and a Content-Disposition header so browsers download it. */
    @GetMapping("/api/export")
    public ResponseEntity<byte[]> export(@RequestParam(defaultValue = "csv") String format,
                                         @RequestParam(required = false) Integer category) {
        TransferFormat f = TransferFormat.of(format, "");
        byte[] body = ("﻿" + transfer.export(f, category)).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(f.getContentType() + ";charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"vault-" + LocalDate.now() + "." + f.getExtension() + "\"")
                .body(body);
    }

    @PostMapping("/api/import")
    public ImportResult importText(@RequestBody ImportBody body) {
        if (body.getText() == null) {
            throw new VaultException("Send the file content as \"text\".");
        }
        return transfer.importText(body.getText(), TransferFormat.of(body.getFormat(), body.getText()),
                body.isSkipDuplicates());
    }
}
