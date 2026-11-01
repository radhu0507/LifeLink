package com.donorhealth.demo_health_assistant.model;

/**
 * Lifecycle of one blood bank's offer for a hospital request.
 *
 * <p>PENDING means the bank has been alerted but has not answered. Inventory is
 * never reserved before CONFIRMED, so a pending or accepted offer cannot reduce
 * the stock shown to other hospitals.</p>
 */
public enum FulfillmentStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    EXPIRED,
    SHORTLISTED,
    CONFIRMED,
    CANCELLED,
    COMPLETED,
    FAILED
}
