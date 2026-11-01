package com.donorhealth.demo_health_assistant.model;

import jakarta.persistence.*;

/**
 * One blood group and quantity inside a hospital request. A request can ask
 * for several groups in the same submission.
 */
@Entity
@Table(name = "blood_request_items",
        uniqueConstraints = @UniqueConstraint(
                columnNames = {"blood_request_id", "blood_group"}))
public class BloodRequestItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blood_request_id", nullable = false)
    private BloodRequest bloodRequest;

    @Column(name = "blood_group", nullable = false, length = 4)
    private String bloodGroup;

    @Column(name = "units_required", nullable = false)
    private int unitsRequired;

    @Column(name = "units_fulfilled", nullable = false)
    private int unitsFulfilled;

    public BloodRequestItem() {
    }

    public BloodRequestItem(
            BloodRequest bloodRequest,
            String bloodGroup,
            int unitsRequired) {
        this.bloodRequest = bloodRequest;
        this.bloodGroup = bloodGroup;
        this.unitsRequired = unitsRequired;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public BloodRequest getBloodRequest() {
        return bloodRequest;
    }

    public void setBloodRequest(BloodRequest bloodRequest) {
        this.bloodRequest = bloodRequest;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public void setBloodGroup(String bloodGroup) {
        this.bloodGroup = bloodGroup;
    }

    public int getUnitsRequired() {
        return unitsRequired;
    }

    public void setUnitsRequired(int unitsRequired) {
        this.unitsRequired = unitsRequired;
    }

    public int getUnitsFulfilled() {
        return unitsFulfilled;
    }

    public void setUnitsFulfilled(int unitsFulfilled) {
        this.unitsFulfilled = unitsFulfilled;
    }

    public int getUnitsRemaining() {
        return Math.max(0, unitsRequired - unitsFulfilled);
    }
}
