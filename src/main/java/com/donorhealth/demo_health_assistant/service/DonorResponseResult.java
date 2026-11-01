package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.ResponseStatus;

/**
 * View model for both the confirmation page and the final result page.
 */
public record DonorResponseResult(
        State state,
        String requestReference,
        String bloodGroup,
        int unitsNeeded,
        String hospitalName,
        String city,
        ResponseStatus existingStatus) {

    public enum State {
        PENDING_CONFIRMATION,
        ACCEPTED,
        DECLINED,
        EXPIRED,
        ALREADY_RESPONDED,
        INVALID
    }

    public static DonorResponseResult invalid() {
        return new DonorResponseResult(
                State.INVALID, null, null, 0, null, null, null);
    }

    public boolean isConfirmationRequired() {
        return state == State.PENDING_CONFIRMATION;
    }
}
