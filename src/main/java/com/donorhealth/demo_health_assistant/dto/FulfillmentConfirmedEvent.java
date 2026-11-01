package com.donorhealth.demo_health_assistant.dto;

import java.time.LocalDateTime;

/**
 * Carries everything the async notifier needs, so it does not depend on an
 * open Hibernate session after the confirming transaction has committed.
 */
public record FulfillmentConfirmedEvent(
        Long fulfillmentId,
        String requestReference,
        String hospitalName,
        String hospitalAddress,
        String hospitalCity,
        String hospitalPhone,
        String hospitalEmail,
        String bloodBankName,
        String bloodBankEmail,
        String bloodBankAddress,
        String bloodBankCity,
        String bloodGroups,
        int unitsConfirmed,
        LocalDateTime appointmentAt,
        String adminNotes) {
}
