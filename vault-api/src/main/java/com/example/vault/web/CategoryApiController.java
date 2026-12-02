package com.example.vault.web;

import com.example.vault.model.Category;
import com.example.vault.service.VaultService;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Categories as JSON. A VaultException (duplicate name...) becomes a 400 answer. */
@RestController
@RequestMapping("/api/categories")
public class CategoryApiController {
    private final VaultService vault;

    public CategoryApiController(VaultService vault) {
        this.vault = vault;
    }

    public static class NameBody {
        private String name;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }

    /** The categories with their entry counts, plus how many entries have no category. */
    @GetMapping
    public Map<String, Object> list() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("categories", vault.listCategories());
        m.put("uncategorized", vault.countUncategorized());
        return m;
    }

    @PostMapping
    public Category add(@RequestBody NameBody body) {
        return vault.addCategory(body.getName());
    }

    @PutMapping("/{id}")
    public Map<String, Object> rename(@PathVariable int id, @RequestBody NameBody body) {
        vault.renameCategory(id, body.getName());
        return Collections.<String, Object>singletonMap("ok", true);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable int id) {
        vault.deleteCategory(id);
        return Collections.<String, Object>singletonMap("ok", true);
    }
}
