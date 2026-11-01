package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.BloodGroupQuantity;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;

import java.time.LocalDateTime;
import java.util.List;

/**
 * View model for the public blood bank confirmation and result pages.
 */
public record BloodBankResponseResult(
        State state,
        String requestReference,
        String hospitalName,
        String city,
        RequestUrgency urgency,
        List<BloodGroupQuantity> items,
        String bloodBankName,
        int unitsOffered,
        FulfillmentStatus status,
        LocalDateTime appointmentAt,
        String selectedAction) {

    public enum State {
        PENDING_CONFIRMATION,
        ACCEPTED,
        DECLINED,
        EXPIRED,
        ALREADY_RESPONDED,
        INVALID
    }

    public static BloodBankResponseResult invalid() {
        return new BloodBankResponseResult(
                State.INVALID, null, null, null, null,
                List.of(), null, 0, null, null, null);
    }

    public boolean isConfirmationRequired() {
        return state == State.PENDING_CONFIRMATION;
    }
}
