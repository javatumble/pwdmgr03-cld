package com.example.vault.model;

import java.util.ArrayList;
import java.util.List;

/** What happened during an import, shown on the Import / Export page. */
public class ImportResult {
    private int imported;
    private int skippedDuplicates;
    private int skippedInvalid;
    private int categoriesCreated;
    private final List<String> problems = new ArrayList<>();

    public int getImported() { return imported; }
    public void setImported(int imported) { this.imported = imported; }
    public int getSkippedDuplicates() { return skippedDuplicates; }
    public void setSkippedDuplicates(int n) { this.skippedDuplicates = n; }
    public int getSkippedInvalid() { return skippedInvalid; }
    public void setSkippedInvalid(int n) { this.skippedInvalid = n; }
    public int getCategoriesCreated() { return categoriesCreated; }
    public void setCategoriesCreated(int n) { this.categoriesCreated = n; }
    public List<String> getProblems() { return problems; }
}
