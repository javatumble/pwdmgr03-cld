package com.example.vault.transfer;

/** Thrown when an import file cannot be understood. The message is safe to show to the user. */
public class TransferException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public TransferException(String message) {
        super(message);
    }
}
