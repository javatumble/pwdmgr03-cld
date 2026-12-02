package com.example.vault.transfer;

/** One entry read from an import file: plain text values, the category is still just a name. */
public class ImportRecord {
    private String category = "";
    private String title = "";
    private String url = "";
    private String username = "";
    private String password = "";
    private String notes = "";

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
}
