package com.example.vault.service;

import com.example.vault.dao.UserDao;
import com.example.vault.model.UserAccount;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** First-time setup, checking the login, and changing the password. */
@Service
@Transactional
public class AuthService {
    private final UserDao users;
    private final PasswordHasher hasher;
    private final int minLength;

    public AuthService(UserDao users, PasswordHasher hasher, @Value("${app.password.min-length:8}") int minLength) {
        this.users = users;
        this.hasher = hasher;
        this.minLength = minLength;
    }

    public int getMinLength() {
        return minLength;
    }

    @Transactional(readOnly = true)
    public boolean isSetUp() {
        return users.find() != null;
    }

    public void setUp(String username, String password) {
        if (isSetUp()) {
            throw new VaultException("The account has already been created.");
        }
        if (username == null || username.trim().isEmpty()) {
            throw new VaultException("Enter a username.");
        }
        checkNewPassword(password);
        String salt = hasher.newSalt();
        users.insert(username.trim(), salt, hasher.hash(password, salt));
    }

    /** Returns true when the username and password are right. */
    @Transactional(readOnly = true)
    public boolean authenticate(String username, String password) {
        UserAccount u = users.find();
        if (u == null || username == null || password == null) {
            return false;
        }
        // Always run the hash, so a wrong username takes as long as a wrong password.
        boolean passwordOk = hasher.matches(password, u.getSalt(), u.getPasswordHash());
        return passwordOk && u.getUsername().equalsIgnoreCase(username.trim());
    }

    public void changePassword(String current, String next) {
        UserAccount u = users.find();
        if (u == null || current == null || !hasher.matches(current, u.getSalt(), u.getPasswordHash())) {
            throw new VaultException("The current password is not correct.");
        }
        checkNewPassword(next);
        String salt = hasher.newSalt();
        users.updatePassword(salt, hasher.hash(next, salt));
    }

    private void checkNewPassword(String password) {
        if (password == null || password.length() < minLength) {
            throw new VaultException("The password must be at least " + minLength + " characters long.");
        }
    }
}
