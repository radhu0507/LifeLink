package com.donorhealth.demo_health_assistant.dto;

import java.util.List;

public record BloodBankResponseEvent(
        List<String> adminEmails,
        String requestReference,
        String hospitalName,
        String hospitalEmail,
        String bankName,
        String decision,
        int unitsOffered) {
}
