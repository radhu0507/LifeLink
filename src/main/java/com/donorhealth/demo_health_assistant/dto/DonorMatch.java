package com.donorhealth.demo_health_assistant.dto;

import java.time.LocalDate;

/**
 * Read-only presentation of a matched donor. Contains only data that is safe
 * to show on a matching page: no phone, email, government ID, password hash,
 * verification or reliability data.
 */
public class DonorMatch {

    private final Long donorId;
    private final String name;
    private final String bloodGroup;
    private final String location;
    private final long daysUntilEligible;
    private final LocalDate lastDonationDate;
    private final int reliabilityScore;

    public DonorMatch(Long donorId, String name, String bloodGroup, String location,
                      long daysUntilEligible, LocalDate lastDonationDate, int reliabilityScore) {
        this.donorId = donorId;
        this.name = name;
        this.bloodGroup = bloodGroup;
        this.location = location;
        this.daysUntilEligible = daysUntilEligible;
        this.lastDonationDate = lastDonationDate;
        this.reliabilityScore = reliabilityScore;
    }

    public Long getDonorId() {
        return donorId;
    }

    public String getName() {
        return name;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public String getLocation() {
        return location;
    }

    public long getDaysUntilEligible() {
        return daysUntilEligible;
    }

    public boolean isEligible() {
        return daysUntilEligible == 0;
    }

    public LocalDate getLastDonationDate() {
        return lastDonationDate;
    }

    public int getReliabilityScore() {
        return reliabilityScore;
    }
}