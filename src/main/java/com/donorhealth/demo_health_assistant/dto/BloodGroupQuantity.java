package com.donorhealth.demo_health_assistant.dto;

/**
 * One requested blood group and quantity within a hospital request.
 */
public record BloodGroupQuantity(String bloodGroup, int units) {

    public String getBloodGroup() {
        return bloodGroup;
    }

    public int getUnits() {
        return units;
    }
}
