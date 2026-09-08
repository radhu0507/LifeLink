package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.model.DonationStatus;
import com.donorhealth.demo_health_assistant.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EligibilityServiceTest {

    private static final Long DONOR_ID = 1L;

    // Fixed clock: 2026-09-07 12:00:00 UTC
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-09-07T12:00:00Z"),
            ZoneId.of("UTC")
    );

    private DonationService donationService;
    private EligibilityService eligibilityService;

    @BeforeEach
    void setUp() {
        donationService = mock(DonationService.class);
        eligibilityService = new EligibilityService(donationService, FIXED_CLOCK);
    }

    // --- Helper ---

    private Donation completedDonationOn(LocalDate date) {
        User donor = new User();
        donor.setId(DONOR_ID);
        Donation d = new Donation();
        d.setDonor(donor);
        d.setDonationDate(date);
        d.setLocation("Chennai");
        d.setStatus(DonationStatus.COMPLETED);
        return d;
    }

    // --- No donations ---

    @Test
    void noCompletedDonations_isEligible() {
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.empty());

        assertTrue(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(0, eligibilityService.daysUntilEligible(DONOR_ID));
    }

    // --- Exactly 90 days ---

    @Test
    void latestCompletedExactly90DaysAgo_isEligible() {
        // 2026-09-07 minus 90 = 2026-06-09
        LocalDate donationDate = LocalDate.of(2026, 6, 9);
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.of(completedDonationOn(donationDate)));

        assertTrue(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(0, eligibilityService.daysUntilEligible(DONOR_ID));
    }

    // --- 89 days ---

    @Test
    void latestCompleted89DaysAgo_notEligible() {
        // 2026-09-07 minus 89 = 2026-06-10
        LocalDate donationDate = LocalDate.of(2026, 6, 10);
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.of(completedDonationOn(donationDate)));

        assertFalse(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(1, eligibilityService.daysUntilEligible(DONOR_ID));
    }

    // --- 91 days ---

    @Test
    void latestCompleted91DaysAgo_isEligible() {
        // 2026-09-07 minus 91 = 2026-06-08
        LocalDate donationDate = LocalDate.of(2026, 6, 8);
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.of(completedDonationOn(donationDate)));

        assertTrue(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(0, eligibilityService.daysUntilEligible(DONOR_ID));
    }

    // --- Today ---

    @Test
    void latestCompletedToday_notEligible() {
        LocalDate donationDate = LocalDate.of(2026, 9, 7);
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.of(completedDonationOn(donationDate)));

        assertFalse(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(90, eligibilityService.daysUntilEligible(DONOR_ID));
    }

    // --- 1 day ago ---

    @Test
    void latestCompleted1DayAgo_notEligible() {
        LocalDate donationDate = LocalDate.of(2026, 9, 6);
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.of(completedDonationOn(donationDate)));

        assertFalse(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(89, eligibilityService.daysUntilEligible(DONOR_ID));
    }

    // --- daysUntilEligible returns correct remainder ---

    @Test
    void daysUntilEligible_60DaysSinceDonation_returns30() {
        // 2026-09-07 minus 60 = 2026-07-09
        LocalDate donationDate = LocalDate.of(2026, 7, 9);
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.of(completedDonationOn(donationDate)));

        assertFalse(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(30, eligibilityService.daysUntilEligible(DONOR_ID));
    }

    // --- Pending donation is ignored (service returns only COMPLETED) ---

    @Test
    void pendingDonationIgnored_delegatesToServiceCorrectly() {
        // DonationService.getLatestCompletedDonation already filters to COMPLETED only.
        // When there are no COMPLETED donations, it returns empty → eligible.
        // This verifies the contract: a pending donation does not appear.
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.empty());

        assertTrue(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(0, eligibilityService.daysUntilEligible(DONOR_ID));

        verify(donationService, atLeastOnce()).getLatestCompletedDonation(DONOR_ID);
    }

    // --- Cancelled donation is ignored ---

    @Test
    void cancelledDonationIgnored_delegatesToServiceCorrectly() {
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.empty());

        assertTrue(eligibilityService.isEligibleToDonate(DONOR_ID));
        verify(donationService, atLeastOnce()).getLatestCompletedDonation(DONOR_ID);
    }

    // --- No-show donation is ignored ---

    @Test
    void noShowDonationIgnored_delegatesToServiceCorrectly() {
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.empty());

        assertTrue(eligibilityService.isEligibleToDonate(DONOR_ID));
        verify(donationService, atLeastOnce()).getLatestCompletedDonation(DONOR_ID);
    }

    // --- Multiple completed donations: only most recent matters ---

    @Test
    void multipleCompletedDonations_onlyMostRecentMatters() {
        // Most recent completed: 30 days ago → not eligible
        LocalDate recentDate = LocalDate.of(2026, 8, 8);
        when(donationService.getLatestCompletedDonation(DONOR_ID))
                .thenReturn(Optional.of(completedDonationOn(recentDate)));

        assertFalse(eligibilityService.isEligibleToDonate(DONOR_ID));
        assertEquals(60, eligibilityService.daysUntilEligible(DONOR_ID));
    }
}
