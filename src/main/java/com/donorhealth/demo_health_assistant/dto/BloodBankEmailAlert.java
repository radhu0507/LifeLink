package com.donorhealth.demo_health_assistant.dto;

import com.donorhealth.demo_health_assistant.model.RequestUrgency;

import java.time.LocalDateTime;
import java.util.List;

/**
 * In-memory email instruction containing the one-time response token.
 * The token is never persisted or logged.
 */
public record BloodBankEmailAlert(
        Long fulfillmentId,
        String bankEmail,
        String bankName,
        String requestReference,
        String hospitalName,
        String hospitalAddress,
        String hospitalCity,
        String hospitalPhone,
        String hospitalEmail,
        RequestUrgency urgency,
        List<BloodGroupAvailability> requiredItems,
        String rawToken,
        LocalDateTime expiresAt) {
}
