package com.donorhealth.demo_health_assistant.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A request for blood raised by an individual, backed by an uploaded doctor's
 * prescription or hospital proof. Donors only see it once an admin approves it.
 */
@Entity
@Table(name = "blood_requests")
public class BloodRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "patient_name", nullable = false, length = 100)
    private String patientName;

    @Column(name = "blood_group", nullable = false, length = 4)
    private String bloodGroup; // A+, A-, B+, B-, AB+, AB-, O+, O-

    @Column(name = "units_needed", nullable = false)
    private int unitsNeeded;

    @Column(name = "hospital_name", nullable = false, length = 150)
    private String hospitalName;

    @Column(name = "hospital_address", nullable = false, length = 255)
    private String hospitalAddress;

    @Column(nullable = false, length = 100)
    private String city;

    @Column(name = "contact_number", nullable = false, length = 15)
    private String contactNumber;

    /** Stored file name (UUID + extension), relative to the configured upload directory. */
    @Column(name = "proof_file_path", nullable = false, length = 255)
    private String proofFilePath;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RequestStatus status = RequestStatus.PENDING;

    @Column(name = "admin_remarks", length = 500)
    private String adminRemarks;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_id", nullable = false)
    private User requestedBy;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private RequestUrgency urgency = RequestUrgency.NORMAL;

    @Column(name = "required_date")
    private LocalDate requiredDate;

    @Column(name = "required_time")
    private LocalTime requiredTime;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** Set for requests raised by a hospital; null for legacy individual requests. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hospital_organization_id")
    private OrganizationProfile hospitalOrganization;

    @OneToMany(mappedBy = "bloodRequest", cascade = CascadeType.ALL,
            orphanRemoval = true)
    private List<BloodRequestItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "bloodRequest", cascade = CascadeType.ALL,
            orphanRemoval = true)
    private List<RequestFulfillment> fulfillments = new ArrayList<>();

    // JPA requires a no-args constructor
    public BloodRequest() {
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = RequestStatus.PENDING;
        }
        if (urgency == null) {
            urgency = RequestUrgency.NORMAL;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    /** Used by the admin page to decide between a PDF viewer and an image viewer. */
    public boolean isProofPdf() {
        return proofFilePath != null && proofFilePath.toLowerCase().endsWith(".pdf");
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPatientName() {
        return patientName;
    }

    public void setPatientName(String patientName) {
        this.patientName = patientName;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public void setBloodGroup(String bloodGroup) {
        this.bloodGroup = bloodGroup;
    }

    public int getUnitsNeeded() {
        return unitsNeeded;
    }

    public void setUnitsNeeded(int unitsNeeded) {
        this.unitsNeeded = unitsNeeded;
    }

    public String getHospitalName() {
        return hospitalName;
    }

    public void setHospitalName(String hospitalName) {
        this.hospitalName = hospitalName;
    }

    public String getHospitalAddress() {
        return hospitalAddress;
    }

    public void setHospitalAddress(String hospitalAddress) {
        this.hospitalAddress = hospitalAddress;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public String getProofFilePath() {
        return proofFilePath;
    }

    public void setProofFilePath(String proofFilePath) {
        this.proofFilePath = proofFilePath;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public String getAdminRemarks() {
        return adminRemarks;
    }

    public void setAdminRemarks(String adminRemarks) {
        this.adminRemarks = adminRemarks;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public User getRequestedBy() {
        return requestedBy;
    }

    public void setRequestedBy(User requestedBy) {
        this.requestedBy = requestedBy;
    }

    public RequestUrgency getUrgency() {
        return urgency;
    }

    public void setUrgency(RequestUrgency urgency) {
        this.urgency = urgency;
    }

    public LocalDate getRequiredDate() {
        return requiredDate;
    }

    public void setRequiredDate(LocalDate requiredDate) {
        this.requiredDate = requiredDate;
    }

    public LocalTime getRequiredTime() {
        return requiredTime;
    }

    public void setRequiredTime(LocalTime requiredTime) {
        this.requiredTime = requiredTime;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public OrganizationProfile getHospitalOrganization() {
        return hospitalOrganization;
    }

    public void setHospitalOrganization(OrganizationProfile hospitalOrganization) {
        this.hospitalOrganization = hospitalOrganization;
    }

    public List<BloodRequestItem> getItems() {
        return items;
    }

    public void addItem(BloodRequestItem item) {
        items.add(item);
        item.setBloodRequest(this);
    }

    public List<RequestFulfillment> getFulfillments() {
        return fulfillments;
    }

    public void addFulfillment(RequestFulfillment fulfillment) {
        fulfillments.add(fulfillment);
        fulfillment.setBloodRequest(this);
    }

    public boolean isHospitalRequest() {
        return hospitalOrganization != null;
    }

    public String getRequestReference() {
        return id == null ? "HR-NEW" : String.format("HR-%06d", id);
    }

    public int getTotalUnitsRequired() {
        if (items.isEmpty()) {
            return unitsNeeded;
        }
        return items.stream().mapToInt(BloodRequestItem::getUnitsRequired).sum();
    }

    public int getConfirmedUnits() {
        return fulfillments.stream()
                .filter(f -> f.getStatus() == FulfillmentStatus.CONFIRMED
                        || f.getStatus() == FulfillmentStatus.COMPLETED)
                .mapToInt(RequestFulfillment::getUnitsConfirmed)
                .sum();
    }
}
