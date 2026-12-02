package com.example.vault.service;

/** A problem the user can fix (bad input, duplicate name...). The message is shown on the page. */
public class VaultException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public VaultException(String message) {
        super(message);
    }
}
