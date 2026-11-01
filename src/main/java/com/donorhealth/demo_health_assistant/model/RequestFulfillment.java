package com.donorhealth.demo_health_assistant.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

/**
 * A blood bank's offer to help with one hospital request. The raw response
 * token is never stored; only its SHA-256 hash is persisted.
 */
@Entity
@Table(name = "request_fulfillments",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_fulfillment_request_bank",
                        columnNames = {"blood_request_id", "blood_bank_id"}),
                @UniqueConstraint(
                        name = "uk_fulfillment_token_hash",
                        columnNames = "token_hash")
        },
        indexes = {
                @Index(name = "idx_fulfillment_request",
                        columnList = "blood_request_id"),
                @Index(name = "idx_fulfillment_status", columnList = "status"),
                @Index(name = "idx_fulfillment_bank", columnList = "blood_bank_id")
        })
public class RequestFulfillment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blood_request_id", nullable = false)
    private BloodRequest bloodRequest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "blood_bank_id", nullable = false)
    private OrganizationProfile bloodBank;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FulfillmentStatus status = FulfillmentStatus.PENDING;

    @Column(name = "units_offered", nullable = false)
    private int unitsOffered;

    @Column(name = "units_confirmed", nullable = false)
    private int unitsConfirmed;

    @Column(name = "appointment_at")
    private LocalDateTime appointmentAt;

    @Column(name = "admin_notes", length = 500)
    private String adminNotes;

    /** Auditable snapshot such as "O+:2, AB-:1" for a multi-group allocation. */
    @Column(name = "confirmed_allocation", length = 255)
    private String confirmedAllocation;

    @Column(name = "notified_at")
    private LocalDateTime notifiedAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "email_status", nullable = false, length = 20)
    private DeliveryStatus emailStatus = DeliveryStatus.PENDING;

    @Column(name = "email_attempts", nullable = false)
    private int emailAttempts;

    @Column(name = "last_email_error", length = 500)
    private String lastEmailError;

    @Enumerated(EnumType.STRING)
    @Column(name = "confirmation_email_status", length = 20)
    private DeliveryStatus confirmationEmailStatus;

    @Column(name = "confirmation_email_attempts", nullable = false)
    private int confirmationEmailAttempts;

    @Column(name = "confirmation_email_error", length = 500)
    private String confirmationEmailError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    public RequestFulfillment() {
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = FulfillmentStatus.PENDING;
        }
        if (emailStatus == null) {
            emailStatus = DeliveryStatus.PENDING;
        }
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now();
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

    public OrganizationProfile getBloodBank() {
        return bloodBank;
    }

    public void setBloodBank(OrganizationProfile bloodBank) {
        this.bloodBank = bloodBank;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public void setTokenHash(String tokenHash) {
        this.tokenHash = tokenHash;
    }

    public FulfillmentStatus getStatus() {
        return status;
    }

    public void setStatus(FulfillmentStatus status) {
        this.status = status;
    }

    public int getUnitsOffered() {
        return unitsOffered;
    }

    public void setUnitsOffered(int unitsOffered) {
        this.unitsOffered = unitsOffered;
    }

    public int getUnitsConfirmed() {
        return unitsConfirmed;
    }

    public void setUnitsConfirmed(int unitsConfirmed) {
        this.unitsConfirmed = unitsConfirmed;
    }

    public LocalDateTime getAppointmentAt() {
        return appointmentAt;
    }

    public void setAppointmentAt(LocalDateTime appointmentAt) {
        this.appointmentAt = appointmentAt;
    }

    public String getAdminNotes() {
        return adminNotes;
    }

    public void setAdminNotes(String adminNotes) {
        this.adminNotes = adminNotes;
    }

    public String getConfirmedAllocation() {
        return confirmedAllocation;
    }

    public void setConfirmedAllocation(String confirmedAllocation) {
        this.confirmedAllocation = confirmedAllocation;
    }

    public LocalDateTime getNotifiedAt() {
        return notifiedAt;
    }

    public void setNotifiedAt(LocalDateTime notifiedAt) {
        this.notifiedAt = notifiedAt;
    }

    public LocalDateTime getRespondedAt() {
        return respondedAt;
    }

    public void setRespondedAt(LocalDateTime respondedAt) {
        this.respondedAt = respondedAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(LocalDateTime expiresAt) {
        this.expiresAt = expiresAt;
    }

    public DeliveryStatus getEmailStatus() {
        return emailStatus;
    }

    public void setEmailStatus(DeliveryStatus emailStatus) {
        this.emailStatus = emailStatus;
    }

    public int getEmailAttempts() {
        return emailAttempts;
    }

    public void setEmailAttempts(int emailAttempts) {
        this.emailAttempts = emailAttempts;
    }

    public String getLastEmailError() {
        return lastEmailError;
    }

    public void setLastEmailError(String lastEmailError) {
        this.lastEmailError = lastEmailError;
    }

    public DeliveryStatus getConfirmationEmailStatus() {
        return confirmationEmailStatus;
    }

    public void setConfirmationEmailStatus(DeliveryStatus confirmationEmailStatus) {
        this.confirmationEmailStatus = confirmationEmailStatus;
    }

    public int getConfirmationEmailAttempts() {
        return confirmationEmailAttempts;
    }

    public void setConfirmationEmailAttempts(int confirmationEmailAttempts) {
        this.confirmationEmailAttempts = confirmationEmailAttempts;
    }

    public String getConfirmationEmailError() {
        return confirmationEmailError;
    }

    public void setConfirmationEmailError(String confirmationEmailError) {
        this.confirmationEmailError = confirmationEmailError;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
