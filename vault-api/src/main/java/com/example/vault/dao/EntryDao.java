package com.example.vault.dao;

import com.example.vault.model.Entry;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** All SQL for the entries table. */
@Repository
public class EntryDao {
    /** Category filter value that means "entries without a category". */
    public static final int UNCATEGORIZED = 0;

    private static final String SELECT =
            "SELECT e.id, e.category_id, c.name AS category_name, e.title, e.url, e.username, "
            + "e.password, e.notes, e.created_at, e.updated_at "
            + "FROM entries e LEFT JOIN categories c ON c.id = e.category_id ";

    private static final RowMapper<Entry> MAPPER = (rs, i) -> {
        Entry e = new Entry();
        e.setId(rs.getInt("id"));
        int cat = rs.getInt("category_id");
        e.setCategoryId(rs.wasNull() ? null : cat);
        e.setCategoryName(rs.getString("category_name"));
        e.setTitle(rs.getString("title"));
        e.setUrl(rs.getString("url"));
        e.setUsername(rs.getString("username"));
        e.setPassword(rs.getString("password"));
        e.setNotes(rs.getString("notes"));
        e.setCreatedAt(rs.getTimestamp("created_at"));
        e.setUpdatedAt(rs.getTimestamp("updated_at"));
        return e;
    };

    private final JdbcTemplate jdbc;

    public EntryDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Lists entries, optionally filtered by a search word and/or category.
     * @param search      text to look for in title, URL, username, notes and category name (may be null)
     * @param categoryId  null = all categories, {@link #UNCATEGORIZED} = no category, otherwise that category
     */
    public List<Entry> search(String search, Integer categoryId) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1 ");
        List<Object> args = new ArrayList<>();
        if (search != null && !search.trim().isEmpty()) {
            String like = "%" + escapeLike(search.trim().toLowerCase()) + "%";
            sql.append("AND (LOWER(e.title) LIKE ? ESCAPE '!' OR LOWER(e.url) LIKE ? ESCAPE '!' "
                    + "OR LOWER(e.username) LIKE ? ESCAPE '!' OR LOWER(e.notes) LIKE ? ESCAPE '!' "
                    + "OR LOWER(c.name) LIKE ? ESCAPE '!') ");
            for (int i = 0; i < 5; i++) {
                args.add(like);
            }
        }
        if (categoryId != null) {
            if (categoryId == UNCATEGORIZED) {
                sql.append("AND e.category_id IS NULL ");
            } else {
                sql.append("AND e.category_id = ? ");
                args.add(categoryId);
            }
        }
        sql.append("ORDER BY LOWER(COALESCE(c.name, '')), LOWER(e.title), e.id");
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }

    /** Makes % and _ in what the user typed match themselves instead of acting as wildcards. */
    static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    public Entry findById(int id) {
        try {
            return jdbc.queryForObject(SELECT + "WHERE e.id = ?", MAPPER, id);
        } catch (EmptyResultDataAccessException e) {
            return null;
        }
    }

    public void insert(Entry e) {
        jdbc.update("INSERT INTO entries (category_id, title, url, username, password, notes) VALUES (?, ?, ?, ?, ?, ?)",
                e.getCategoryId(), e.getTitle(), e.getUrl(), e.getUsername(), e.getPassword(), e.getNotes());
    }

    public int update(Entry e) {
        return jdbc.update("UPDATE entries SET category_id = ?, title = ?, url = ?, username = ?, password = ?, "
                + "notes = ?, updated_at = CURRENT_TIMESTAMP WHERE id = ?",
                e.getCategoryId(), e.getTitle(), e.getUrl(), e.getUsername(), e.getPassword(), e.getNotes(), e.getId());
    }

    public int delete(int id) {
        return jdbc.update("DELETE FROM entries WHERE id = ?", id);
    }

    public int count() {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM entries", Integer.class);
        return n == null ? 0 : n;
    }

    /** True when an entry with the same category, title, URL and username already exists. */
    public boolean exists(Integer categoryId, String title, String url, String username) {
        String sql = "SELECT COUNT(*) FROM entries WHERE LOWER(title) = LOWER(?) AND LOWER(url) = LOWER(?) "
                + "AND LOWER(username) = LOWER(?) AND "
                + (categoryId == null ? "category_id IS NULL" : "category_id = ?");
        Integer n = categoryId == null
                ? jdbc.queryForObject(sql, Integer.class, title, url, username)
                : jdbc.queryForObject(sql, Integer.class, title, url, username, categoryId);
        return n != null && n > 0;
    }
}
