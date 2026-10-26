
package com.donorhealth.demo_health_assistant.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "donor_profiles")
public class DonorProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "is_first_time_donor", nullable = false)
    private boolean firstTimeDonor;

    @Column(name = "past_donation_count", nullable = false)
    private int pastDonationCount = 0;

    @Column(name = "donation_proof_path")
    private String donationProofPath;

    @Column(name = "blood_test_report_path", nullable = false)
    private String bloodTestReportPath;

    @Column(name = "blood_test_date", nullable = false)
    private LocalDate bloodTestDate;

    // Screening answers
    @Column(name = "has_tattoos", nullable = false)
    private boolean hasTattoos;

    @Column(name = "has_sexually_transmitted_disease", nullable = false)
    private boolean hasSexuallyTransmittedDisease;

    @Column(name = "has_recent_illness", nullable = false)
    private boolean hasRecentIllness;

    @Column(name = "takes_regular_medication", nullable = false)
    private boolean takesRegularMedication;

    @Column(name = "has_chronic_condition", nullable = false)
    private boolean hasChronicCondition;

    @Enumerated(EnumType.STRING)
    @Column(name = "eligibility_status", nullable = false)
    private EligibilityStatus eligibilityStatus =
            EligibilityStatus.PENDING_REVIEW;

    @Column(name = "onboarding_completed", nullable = false)
    private boolean onboardingCompleted = false;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    public DonorProfile() {
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public boolean isFirstTimeDonor() {
        return firstTimeDonor;
    }

    public void setFirstTimeDonor(boolean firstTimeDonor) {
        this.firstTimeDonor = firstTimeDonor;
    }

    public int getPastDonationCount() {
        return pastDonationCount;
    }

    public void setPastDonationCount(int pastDonationCount) {
        this.pastDonationCount = pastDonationCount;
    }

    public String getDonationProofPath() {
        return donationProofPath;
    }

    public void setDonationProofPath(String donationProofPath) {
        this.donationProofPath = donationProofPath;
    }

    public String getBloodTestReportPath() {
        return bloodTestReportPath;
    }

    public void setBloodTestReportPath(String bloodTestReportPath) {
        this.bloodTestReportPath = bloodTestReportPath;
    }

    public LocalDate getBloodTestDate() {
        return bloodTestDate;
    }

    public void setBloodTestDate(LocalDate bloodTestDate) {
        this.bloodTestDate = bloodTestDate;
    }

    public boolean isHasTattoos() {
        return hasTattoos;
    }

    public void setHasTattoos(boolean hasTattoos) {
        this.hasTattoos = hasTattoos;
    }

    public boolean isHasSexuallyTransmittedDisease() {
        return hasSexuallyTransmittedDisease;
    }

    public void setHasSexuallyTransmittedDisease(
            boolean hasSexuallyTransmittedDisease) {
        this.hasSexuallyTransmittedDisease =
                hasSexuallyTransmittedDisease;
    }

    public boolean isHasRecentIllness() {
        return hasRecentIllness;
    }

    public void setHasRecentIllness(boolean hasRecentIllness) {
        this.hasRecentIllness = hasRecentIllness;
    }

    public boolean isTakesRegularMedication() {
        return takesRegularMedication;
    }

    public void setTakesRegularMedication(boolean takesRegularMedication) {
        this.takesRegularMedication = takesRegularMedication;
    }

    public boolean isHasChronicCondition() {
        return hasChronicCondition;
    }

    public void setHasChronicCondition(boolean hasChronicCondition) {
        this.hasChronicCondition = hasChronicCondition;
    }

    public EligibilityStatus getEligibilityStatus() {
        return eligibilityStatus;
    }

    public void setEligibilityStatus(EligibilityStatus eligibilityStatus) {
        this.eligibilityStatus = eligibilityStatus;
    }

    public boolean isOnboardingCompleted() {
        return onboardingCompleted;
    }

    public void setOnboardingCompleted(boolean onboardingCompleted) {
        this.onboardingCompleted = onboardingCompleted;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }
}
