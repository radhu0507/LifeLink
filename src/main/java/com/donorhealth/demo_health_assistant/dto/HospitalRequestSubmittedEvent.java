package com.donorhealth.demo_health_assistant.dto;

import com.donorhealth.demo_health_assistant.model.RequestUrgency;

import java.util.List;

public record HospitalRequestSubmittedEvent(
        Long bloodRequestId,
        String requestReference,
        String hospitalName,
        String hospitalAddress,
        String hospitalCity,
        String hospitalPhone,
        String hospitalEmail,
        RequestUrgency urgency,
        List<BloodGroupQuantity> requestedItems,
        List<BloodBankEmailAlert> alerts) {
}
