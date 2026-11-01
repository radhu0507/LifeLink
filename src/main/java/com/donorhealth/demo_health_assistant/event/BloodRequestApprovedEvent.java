package com.donorhealth.demo_health_assistant.event;

/**
 * Published inside the approval transaction and consumed only after that
 * transaction commits, so donor emails can never be sent for an approval that
 * was rolled back.
 */
public record BloodRequestApprovedEvent(Long bloodRequestId) {
}
