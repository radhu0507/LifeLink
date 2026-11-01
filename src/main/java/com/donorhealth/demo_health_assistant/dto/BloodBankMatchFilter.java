package com.donorhealth.demo_health_assistant.dto;

import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;

/**
 * Optional filters for the hospital facing blood bank matching page.
 * A null or blank value means "no restriction" for that dimension.
 */
public class BloodBankMatchFilter {

    private String bloodGroup;
    private Double maxDistanceKm;
    private String availability;
    private String status;

    public BloodBankMatchFilter() {
    }

    public BloodBankMatchFilter(
            String bloodGroup, Double maxDistanceKm, String availability, String status) {
        this.bloodGroup = bloodGroup;
        this.maxDistanceKm = maxDistanceKm;
        this.availability = availability;
        this.status = status;
    }

    public static BloodBankMatchFilter empty() {
        return new BloodBankMatchFilter(null, null, null, null);
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public void setBloodGroup(String bloodGroup) {
        this.bloodGroup = bloodGroup;
    }

    public Double getMaxDistanceKm() {
        return maxDistanceKm;
    }

    public void setMaxDistanceKm(Double maxDistanceKm) {
        this.maxDistanceKm = maxDistanceKm;
    }

    public String getAvailability() {
        return availability;
    }

    public void setAvailability(String availability) {
        this.availability = availability;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean hasBloodGroup() {
        return bloodGroup != null && !bloodGroup.isBlank();
    }

    public boolean hasMaxDistance() {
        return maxDistanceKm != null && maxDistanceKm > 0;
    }

    public boolean hasAvailability() {
        return availability != null && !availability.isBlank();
    }

    public boolean hasStatus() {
        return status != null && !status.isBlank();
    }

    public boolean acceptsAvailability(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        String normalized = value.trim().toUpperCase();
        return "ALL".equals(normalized)
                || "FULL".equals(normalized)
                || "PARTIAL".equals(normalized);
    }

    public boolean acceptsStatus(String value) {
        if (value == null || value.isBlank()) {
            return true;
        }
        try {
            FulfillmentStatus.valueOf(value.trim().toUpperCase());
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public boolean allows(BloodBankMatchView view) {
        if (hasBloodGroup()) {
            boolean allowed = view.getAvailability().stream().anyMatch(
                    availability -> availability.getBloodGroup()
                            .equalsIgnoreCase(bloodGroup.trim().toUpperCase()));
            if (!allowed) {
                return false;
            }
        }

        if (hasMaxDistance() && view.getDistanceKm() > maxDistanceKm) {
            if (!view.isDistanceEstimated()) {
                return false;
            }
        }

        if (hasAvailability()) {
            String wanted = availability.trim().toUpperCase();
            String actual = "PARTIAL".equalsIgnoreCase(view.getCapability())
                    ? "PARTIAL"
                    : "FULL";
            if (!wanted.equals(actual)) {
                return false;
            }
        }

        if (hasStatus()) {
            String wanted = status.trim().toUpperCase();
            FulfillmentStatus wantedStatus = null;
            try {
                wantedStatus = FulfillmentStatus.valueOf(wanted);
            } catch (IllegalArgumentException e) {
                return false;
            }
            if (view.getStatus() == null || view.getStatus() != wantedStatus) {
                return false;
            }
        }

        return true;
    }
}
