package com.example.vault.model;

/** The single login account. Only a salted hash of the password is stored. */
public class UserAccount {
    private final String username;
    private final String salt;
    private final String passwordHash;

    public UserAccount(String username, String salt, String passwordHash) {
        this.username = username;
        this.salt = salt;
        this.passwordHash = passwordHash;
    }

    public String getUsername() { return username; }
    public String getSalt() { return salt; }
    public String getPasswordHash() { return passwordHash; }
}
