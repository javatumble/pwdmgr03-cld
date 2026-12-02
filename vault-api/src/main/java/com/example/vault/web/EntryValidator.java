package com.example.vault.web;

import com.example.vault.model.Entry;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Checks the JSON of an entry. Throws ValidationException with one message per bad field. */
@Component
public class EntryValidator {

    public void check(Entry e) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (e == null) {
            errors.put("title", "Send the entry as JSON.");
        } else {
            if (e.getTitle() == null || e.getTitle().trim().isEmpty()) {
                errors.put("title", "Enter a title.");
            } else if (e.getTitle().trim().length() > 255) {
                errors.put("title", "The title can have at most 255 characters.");
            }
            tooLong(errors, "url", e.getUrl(), 2048);
            tooLong(errors, "username", e.getUsername(), 255);
            tooLong(errors, "password", e.getPassword(), 512);
            tooLong(errors, "notes", e.getNotes(), 4000);
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    private void tooLong(Map<String, String> errors, String field, String value, int max) {
        if (value != null && value.length() > max) {
            errors.put(field, "At most " + max + " characters.");
        }
    }
}
