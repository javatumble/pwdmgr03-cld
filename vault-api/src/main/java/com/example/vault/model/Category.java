package com.example.vault.model;

/** A group of entries such as "Banks" or "Email". entryCount is filled by queries that need it. */
public class Category {
    private Integer id;
    private String name;
    private int entryCount;

    public Category() { }

    public Category(Integer id, String name, int entryCount) {
        this.id = id;
        this.name = name;
        this.entryCount = entryCount;
    }

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getEntryCount() { return entryCount; }
    public void setEntryCount(int entryCount) { this.entryCount = entryCount; }
}
