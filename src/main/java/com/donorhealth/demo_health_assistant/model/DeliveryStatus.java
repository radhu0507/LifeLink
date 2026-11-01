package com.donorhealth.demo_health_assistant.model;

/**
 * Tracks the outcome of the email delivery for a donor notification.
 * Notification rows are persisted before delivery is attempted, so a mail
 * outage can never silently discard an alert.
 */
public enum DeliveryStatus {
    PENDING,
    SENDING,
    SENT,
    FAILED
}
