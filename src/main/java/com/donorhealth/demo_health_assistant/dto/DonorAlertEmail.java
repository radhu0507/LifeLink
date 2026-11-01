package com.donorhealth.demo_health_assistant.dto;

import java.time.LocalDateTime;

/**
 * Everything the mail layer needs for one personalised donor alert.
 *
 * <p>The raw response token is carried in memory only long enough to build the
 * action URLs. It is never persisted or logged.</p>
 */
public record DonorAlertEmail(
        Long notificationId,
        String donorEmail,
        String donorName,
        String patientName,
        String bloodGroup,
        int unitsNeeded,
        String hospitalName,
        String city,
        String urgency,
        String requestReference,
        String rawToken,
        LocalDateTime expiresAt) {
}
