package com.donorhealth.demo_health_assistant.service;

/**
 * Thrown when someone tries to register with an email or phone
 * number that's already in the database.
 */
public class DuplicateUserException extends RuntimeException {

    public DuplicateUserException(String message) {
        super(message);
    }
}
