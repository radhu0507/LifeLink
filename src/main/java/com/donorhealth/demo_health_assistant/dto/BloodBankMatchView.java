package com.donorhealth.demo_health_assistant.dto;

import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;

import java.util.List;

/**
 * Read-only row for the hospital's live matching page.
 */
public class BloodBankMatchView {

    private final Long fulfillmentId;
    private final Long bloodBankId;
    private final String bloodBankName;
    private final String city;
    private final String address;
    private final double distanceKm;
    private final boolean distanceEstimated;
    private final String capability;
    private final FulfillmentStatus status;
    private final DeliveryStatus emailStatus;
    private final int unitsOffered;
    private final List<BloodGroupAvailability> availability;

    public BloodBankMatchView(
            Long fulfillmentId,
            Long bloodBankId,
            String bloodBankName,
            String city,
            String address,
            double distanceKm,
            boolean distanceEstimated,
            String capability,
            FulfillmentStatus status,
            DeliveryStatus emailStatus,
            int unitsOffered,
            List<BloodGroupAvailability> availability) {
        this.fulfillmentId = fulfillmentId;
        this.bloodBankId = bloodBankId;
        this.bloodBankName = bloodBankName;
        this.city = city;
        this.address = address;
        this.distanceKm = distanceKm;
        this.distanceEstimated = distanceEstimated;
        this.capability = capability;
        this.status = status;
        this.emailStatus = emailStatus;
        this.unitsOffered = unitsOffered;
        this.availability = availability;
    }

    public Long getFulfillmentId() {
        return fulfillmentId;
    }

    public Long getBloodBankId() {
        return bloodBankId;
    }

    public String getBloodBankName() {
        return bloodBankName;
    }

    public String getCity() {
        return city;
    }

    public String getAddress() {
        return address;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public boolean isDistanceEstimated() {
        return distanceEstimated;
    }

    public String getCapability() {
        return capability;
    }

    public FulfillmentStatus getStatus() {
        return status;
    }

    public DeliveryStatus getEmailStatus() {
        return emailStatus;
    }

    public int getUnitsOffered() {
        return unitsOffered;
    }

    public List<BloodGroupAvailability> getAvailability() {
        return availability;
    }

    public String getDistanceLabel() {
        return distanceEstimated
                ? "Same city (estimated)"
                : String.format("%.1f km", distanceKm);
    }

    /**
     * Availability badge for the hospital facing matching page. A partial bank
     * is never presented as fully available.
     */
    public String getAvailabilityBadge() {
        if ("PARTIAL".equalsIgnoreCase(capability)) {
            return "PARTIALLY AVAILABLE";
        }
        if ("FULL".equalsIgnoreCase(capability)) {
            return "AVAILABLE";
        }
        return "NOT AVAILABLE";
    }

    /**
     * Response badge for the hospital facing matching page.
     */
    public String getResponseBadge() {
        if (status == FulfillmentStatus.CONFIRMED
                || status == FulfillmentStatus.COMPLETED) {
            return "CONFIRMED";
        }
        if (status == FulfillmentStatus.PENDING) {
            return "AWAITING RESPONSE";
        }
        if (status == FulfillmentStatus.ACCEPTED
                || status == FulfillmentStatus.SHORTLISTED) {
            return "ACCEPTED";
        }
        if (status == FulfillmentStatus.DECLINED
                || status == FulfillmentStatus.EXPIRED
                || status == FulfillmentStatus.CANCELLED
                || status == FulfillmentStatus.FAILED) {
            return status.name();
        }
        return "AWAITING RESPONSE";
    }
}
