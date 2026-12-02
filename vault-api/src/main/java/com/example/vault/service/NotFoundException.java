package com.example.vault.service;

/** The requested entry or category does not exist (maps to an HTTP 404 page). */
public class NotFoundException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public NotFoundException(String message) {
        super(message);
    }
}
