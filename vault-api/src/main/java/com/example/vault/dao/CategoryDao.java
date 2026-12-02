package com.example.vault.dao;

import com.example.vault.model.Category;
import java.util.List;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** All SQL for the categories table. */
@Repository
public class CategoryDao {
    private static final RowMapper<Category> MAPPER = (rs, i) ->
            new Category(rs.getInt("id"), rs.getString("name"), rs.getInt("entry_count"));

    private final JdbcTemplate jdbc;

    public CategoryDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Every category with the number of entries in it, A to Z. */
    public List<Category> findAllWithCounts() {
        return jdbc.query(
                "SELECT c.id, c.name, COUNT(e.id) AS entry_count "
                + "FROM categories c LEFT JOIN entries e ON e.category_id = c.id "
                + "GROUP BY c.id, c.name ORDER BY LOWER(c.name)", MAPPER);
    }

    public Category findById(int id) {
        return one("SELECT c.id, c.name, 0 AS entry_count FROM categories c WHERE c.id = ?", id);
    }

    /** Case-insensitive lookup, so "banks" finds "Banks". */
    public Category findByName(String name) {
        return one("SELECT c.id, c.name, 0 AS entry_count FROM categories c WHERE LOWER(c.name) = LOWER(?)", name);
    }

    private Category one(String sql, Object arg) {
        try {
            return jdbc.queryForObject(sql, MAPPER, arg);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public void insert(String name) {
        jdbc.update("INSERT INTO categories (name) VALUES (?)", name);
    }

    public int rename(int id, String name) {
        return jdbc.update("UPDATE categories SET name = ? WHERE id = ?", name, id);
    }

    public int delete(int id) {
        return jdbc.update("DELETE FROM categories WHERE id = ?", id);
    }

    public int count() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM categories", Integer.class);
        return n == null ? 0 : n;
    }
}
