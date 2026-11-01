package com.donorhealth.demo_health_assistant.model;

import jakarta.persistence.*;

/**
 * Extra details for a HOSPITAL or BLOOD_BANK account.
 * One row per organisation, linked to its row in the users table.
 * Admin approval is tracked by User.isVerified.
 */
@Entity
@Table(name = "organization_profiles")
public class OrganizationProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(name = "license_number", nullable = false, unique = true, length = 50)
    private String licenseNumber;

    /** Administrators or operators can pause a bank without deleting its data. */
    @Column(nullable = false)
    private boolean active = true;

    /** Optional coordinates used for real distance matching. */
    @Column
    private Double latitude;

    @Column
    private Double longitude;

    // JPA requires a no-args constructor
    public OrganizationProfile() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public void setLongitude(Double longitude) {
        this.longitude = longitude;
    }
}