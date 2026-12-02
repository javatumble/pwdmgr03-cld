package com.example.vault.dao;

import com.example.vault.model.UserAccount;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** The app_user table always holds at most one row (id = 1). */
@Repository
public class UserDao {
    private final JdbcTemplate jdbc;

    public UserDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Returns the account, or null when the first-time setup has not been done yet. */
    public UserAccount find() {
        List<UserAccount> list = jdbc.query("SELECT username, salt, password_hash FROM app_user WHERE id = 1",
                (rs, i) -> new UserAccount(rs.getString(1), rs.getString(2), rs.getString(3)));
        return list.isEmpty() ? null : list.get(0);
    }

    public void insert(String username, String salt, String hash) {
        jdbc.update("INSERT INTO app_user (id, username, salt, password_hash) VALUES (1, ?, ?, ?)", username, salt, hash);
    }

    public void updatePassword(String salt, String hash) {
        jdbc.update("UPDATE app_user SET salt = ?, password_hash = ? WHERE id = 1", salt, hash);
    }
}
