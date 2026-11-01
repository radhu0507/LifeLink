package com.donorhealth.demo_health_assistant.model;

/**
 * Lifecycle of a blood request.
 * New requests start as PENDING; only an admin can move them to APPROVED or REJECTED.
 */
public enum RequestStatus {
    PENDING,
    APPROVED,
    REJECTED,
    MATCHING,
    PARTIALLY_FULFILLED,
    FULFILLED,
    CANCELLED
}
