package com.donorhealth.demo_health_assistant.model;

import jakarta.persistence.*;

/**
 * Units of one blood type held by one organisation.
 * An organisation has at most one row per blood type.
 */
@Entity
@Table(name = "blood_inventory",
        uniqueConstraints = @UniqueConstraint(columnNames = {"organization_id", "blood_group"}))
public class BloodInventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private OrganizationProfile organization;

    @Column(name = "blood_group", nullable = false, length = 4)
    private String bloodGroup; // A+, A-, B+, B-, AB+, AB-, O+, O-

    @Column(nullable = false)
    private int units;

    /**
     * Units promised to an accepted request but not yet physically issued.
     * Matching never changes this value; only a confirmed appointment reserves.
     */
    @Column(name = "reserved_units", nullable = false)
    private int reservedUnits;

    @Version
    @Column(nullable = false)
    private long version;

    // JPA requires a no-args constructor
    public BloodInventory() {
    }

    public BloodInventory(OrganizationProfile organization, String bloodGroup, int units) {
        this.organization = organization;
        this.bloodGroup = bloodGroup;
        this.units = units;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public OrganizationProfile getOrganization() {
        return organization;
    }

    public void setOrganization(OrganizationProfile organization) {
        this.organization = organization;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public void setBloodGroup(String bloodGroup) {
        this.bloodGroup = bloodGroup;
    }

    public int getUnits() {
        return units;
    }

    public void setUnits(int units) {
        this.units = units;
    }

    public int getReservedUnits() {
        return reservedUnits;
    }

    public void setReservedUnits(int reservedUnits) {
        this.reservedUnits = reservedUnits;
    }

    public long getVersion() {
        return version;
    }

    public int getAvailableUnits() {
        return Math.max(0, units - reservedUnits);
    }
}
