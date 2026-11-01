package com.donorhealth.demo_health_assistant.model;

/**
 * Request-specific response from a donor who received an email alert.
 *
 * <p>This status never changes the donor's global availability or medical
 * eligibility; it only records whether the donor is willing to be contacted
 * for the particular blood request.</p>
 */
public enum ResponseStatus {
    PENDING,
    ACCEPTED,
    DECLINED,
    EXPIRED
}
