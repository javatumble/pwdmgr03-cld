package com.example.vault.transfer;

import java.util.Arrays;
import java.util.List;

/** The six fields of an entry, and the alternative names we accept for each in import files. */
public enum Field {
    CATEGORY("category", "group", "folder", "type"),
    TITLE("title", "name", "site", "site name", "account", "service"),
    URL("url", "website", "web site", "link", "site url", "login url", "uri"),
    USERNAME("username", "user name", "user", "login", "login name", "login username", "email", "e-mail"),
    PASSWORD("password", "pass", "pwd", "login password"),
    NOTES("notes", "note", "comments", "comment", "description");

    private final List<String> names;

    Field(String... names) {
        this.names = Arrays.asList(names);
    }

    /** Finds the field for a column or label name (case-insensitive), or returns null. */
    public static Field fromName(String key) {
        if (key == null) {
            return null;
        }
        String k = key.trim().toLowerCase().replace('_', ' ');
        for (Field f : values()) {
            if (f.names.contains(k)) {
                return f;
            }
        }
        return null;
    }

    public void set(ImportRecord r, String value) {
        switch (this) {
            case CATEGORY: r.setCategory(value); break;
            case TITLE: r.setTitle(value); break;
            case URL: r.setUrl(value); break;
            case USERNAME: r.setUsername(value); break;
            case PASSWORD: r.setPassword(value); break;
            default: r.setNotes(value);
        }
    }

    public String get(ImportRecord r) {
        switch (this) {
            case CATEGORY: return r.getCategory();
            case TITLE: return r.getTitle();
            case URL: return r.getUrl();
            case USERNAME: return r.getUsername();
            case PASSWORD: return r.getPassword();
            default: return r.getNotes();
        }
    }
}
