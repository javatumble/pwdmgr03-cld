package com.example.vault.web;

import java.util.Map;

/** Form problems per field, e.g. {"title": "Enter a title."}. Becomes HTTP 400. */
public class ValidationException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final transient Map<String, String> fields;

    public ValidationException(Map<String, String> fields) {
        super("Please fix the highlighted fields.");
        this.fields = fields;
    }

    public Map<String, String> getFields() {
        return fields;
    }
}
