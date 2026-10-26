package com.donorhealth.demo_health_assistant.service;

/**
 * Thrown when a proof file is missing, not allowed, or cannot be stored or read.
 * The message is safe to show to the user.
 */
public class ProofStorageException extends RuntimeException {

    public ProofStorageException(String message) {
        super(message);
    }

    public ProofStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
