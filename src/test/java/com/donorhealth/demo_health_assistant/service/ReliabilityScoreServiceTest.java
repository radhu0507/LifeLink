package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.DonationStatus;
import com.donorhealth.demo_health_assistant.repository.DonationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReliabilityScoreServiceTest {

    private static final Long DONOR_ID = 1L;

    private DonationRepository donationRepository;
    private ReliabilityScoreService reliabilityScoreService;

    @BeforeEach
    void setUp() {
        donationRepository = mock(DonationRepository.class);
        reliabilityScoreService = new ReliabilityScoreService(donationRepository);
    }

    private void stubCounts(long completed, long noShow) {
        when(donationRepository.countByDonorIdAndStatus(DONOR_ID, DonationStatus.COMPLETED))
                .thenReturn(completed);
        when(donationRepository.countByDonorIdAndStatus(DONOR_ID, DonationStatus.NO_SHOW))
                .thenReturn(noShow);
    }

    // --- No history ---

    @Test
    void noDonations_scoreIsZero() {
        stubCounts(0, 0);
        assertEquals(0, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    // --- Completed only growth ---

    @Test
    void oneCompleted_approximately29() {
        stubCounts(1, 0);
        assertEquals(29, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    @Test
    void threeCompleted_approximately58() {
        stubCounts(3, 0);
        assertEquals(58, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    @Test
    void fiveCompleted_scoreFromFormula() {
        // log2(6)/log2(11) ~ 0.747 => 74.7 => 75
        stubCounts(5, 0);
        assertEquals(75, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    @Test
    void tenCompleted_noNoShow_scoreIs100() {
        stubCounts(10, 0);
        assertEquals(100, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    // --- Completed + no-show combinations ---

    @Test
    void oneCompletedOneNoShow_approximately14() {
        stubCounts(1, 1);
        assertEquals(14, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    @Test
    void tenCompletedTenNoShow_scoreIs50() {
        stubCounts(10, 10);
        assertEquals(50, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    @Test
    void equalCompletedAndNoShow_reducesWithExperience() {
        stubCounts(3, 3);
        // E = log2(4)/log2(11) ~ 0.5805, Q = 0.5 => 100*0.5805*0.5 ~ 29
        assertEquals(29, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    @Test
    void noShowReducesAnImpeccableCount() {
        stubCounts(10, 1);
        // E = 1.0, Q = 10/11 ~ 0.909 => ~91
        assertEquals(91, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    // --- All no-show ---

    @Test
    void allNoShow_scoreIsZero() {
        stubCounts(0, 5);
        assertEquals(0, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    @Test
    void allNoShow_single_record_isZero() {
        stubCounts(0, 1);
        assertEquals(0, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    // --- CANCELLED excluded ---

    @Test
    void cancelledDonations_doNotAffectScore() {
        // Only completed and no-show counts are queried; cancelled is never counted.
        // C=2 => log2(3)/log2(11) ~ 0.458 => 45.8 => 46
        stubCounts(2, 0);
        assertEquals(46, reliabilityScoreService.scoreFor(DONOR_ID));
        verify(donationRepository, never()).countByDonorIdAndStatus(eq(DONOR_ID), eq(DonationStatus.CANCELLED));
    }

    // --- PENDING excluded ---

    @Test
    void pendingDonations_doNotAffectScore() {
        stubCounts(0, 0);
        // A donor with only pending records has no resolved history => score 0.
        assertEquals(0, reliabilityScoreService.scoreFor(DONOR_ID));
        verify(donationRepository, never()).countByDonorIdAndStatus(eq(DONOR_ID), eq(DonationStatus.PENDING));
    }

    @Test
    void pendingWithSomeCompleted_doesNotInflate() {
        // PENDING never queried; score based purely on completed/no-show.
        stubCounts(3, 0);
        assertEquals(58, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    // --- Rounding ---

    @Test
    void rounding_appliesAtTheProductLevel() {
        // C=2 => log2(3)/log2(11) ~ 0.458, Q = 1 => 100*0.458 ~ 45.8 => 46
        stubCounts(2, 0);
        assertEquals(46, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    // --- Null / unknown donor ---

    @Test
    void nullDonorId_returnsZeroWithoutQuerying() {
        assertEquals(0, reliabilityScoreService.scoreFor(null));
        verifyNoInteractions(donationRepository);
    }

    @Test
    void unknownDonor_noHistory_returnsZero() {
        when(donationRepository.countByDonorIdAndStatus(anyLong(), any())).thenReturn(0L);
        assertEquals(0, reliabilityScoreService.scoreFor(999L));
    }

    // --- Cap ---

    @Test
    void farBeyondCapSatPoint_scoreStillCappedAt100() {
        stubCounts(50, 0);
        assertEquals(100, reliabilityScoreService.scoreFor(DONOR_ID));
    }

    // --- No eligibility dependency ---

    @Test
    void doesNotInteractWithEligibilityLogic() {
        stubCounts(5, 1);
        reliabilityScoreService.scoreFor(DONOR_ID);
        // Only donation status counts are used; verify no other repository call.
        verify(donationRepository).countByDonorIdAndStatus(DONOR_ID, DonationStatus.COMPLETED);
        verify(donationRepository).countByDonorIdAndStatus(DONOR_ID, DonationStatus.NO_SHOW);
        verifyNoMoreInteractions(donationRepository);
    }
}