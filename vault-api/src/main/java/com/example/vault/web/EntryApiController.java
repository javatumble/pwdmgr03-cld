package com.example.vault.web;

import com.example.vault.model.Entry;
import com.example.vault.service.VaultService;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Search, read, add, edit and delete entries as JSON. */
@RestController
@RequestMapping("/api/entries")
public class EntryApiController {
    private final VaultService vault;
    private final EntryValidator validator;

    public EntryApiController(VaultService vault, EntryValidator validator) {
        this.vault = vault;
        this.validator = validator;
    }

    /** /api/entries?q=bank&category=3   (category=0 means "no category") */
    @GetMapping
    public List<Entry> list(@RequestParam(required = false) String q,
                            @RequestParam(required = false) Integer category) {
        return vault.searchEntries(q, category);
    }

    @GetMapping("/{id}")
    public Entry get(@PathVariable int id) {
        return vault.getEntry(id);
    }

    @PostMapping
    public Map<String, Object> create(@RequestBody Entry entry) {
        validator.check(entry);
        entry.setId(null);                 // a new row: never trust an id sent by the caller
        vault.addEntry(entry);
        return Collections.<String, Object>singletonMap("ok", true);
    }

    @PutMapping("/{id}")
    public Entry update(@PathVariable int id, @RequestBody Entry entry) {
        validator.check(entry);
        entry.setId(id);                   // the id comes from the URL, never from the body
        vault.updateEntry(entry);
        return vault.getEntry(id);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable int id) {
        vault.deleteEntry(id);
        return Collections.<String, Object>singletonMap("ok", true);
    }
}
