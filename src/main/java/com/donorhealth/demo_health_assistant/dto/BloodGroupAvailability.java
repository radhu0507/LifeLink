package com.donorhealth.demo_health_assistant.dto;

/**
 * Requested quantity versus the stock a bank can actually offer for one group.
 */
public class BloodGroupAvailability {

    private final String bloodGroup;
    private final int unitsRequired;
    private final int unitsAvailable;

    public BloodGroupAvailability(
            String bloodGroup,
            int unitsRequired,
            int unitsAvailable) {
        this.bloodGroup = bloodGroup;
        this.unitsRequired = unitsRequired;
        this.unitsAvailable = unitsAvailable;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public int getUnitsRequired() {
        return unitsRequired;
    }

    public int getUnitsAvailable() {
        return unitsAvailable;
    }

    public boolean isFullyAvailable() {
        return unitsAvailable >= unitsRequired;
    }
}
