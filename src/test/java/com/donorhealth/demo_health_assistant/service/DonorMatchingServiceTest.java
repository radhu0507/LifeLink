package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.dto.DonorSearchRequest;
import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.model.DonationStatus;
import com.donorhealth.demo_health_assistant.model.DonorProfile;
import com.donorhealth.demo_health_assistant.model.EligibilityStatus;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.DonorProfileRepository;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DonorMatchingServiceTest {

    private UserRepository userRepository;
    private DonorProfileRepository donorProfileRepository;
    private DonationService donationService;
    private EligibilityService eligibilityService;
    private ReliabilityScoreService reliabilityScoreService;
    private DonorMatchingService matchingService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        donorProfileRepository = mock(DonorProfileRepository.class);
        donationService = mock(DonationService.class);
        eligibilityService = mock(EligibilityService.class);
        reliabilityScoreService = mock(ReliabilityScoreService.class);
        matchingService = new DonorMatchingService(
            userRepository,
            donorProfileRepository,
            donationService,
            eligibilityService,
            reliabilityScoreService);
        when(donorProfileRepository.findByUserId(anyLong()))
            .thenAnswer(invocation -> Optional.of(approvedProfile()));
    }

    private User donor(Long id, String name, String bloodGroup, String location) {
        User user = new User();
        user.setId(id);
        user.setName(name);
        user.setBloodGroup(bloodGroup);
        user.setLocation(location);
        user.setRole("INDIVIDUAL");
        user.setVerified(true);
        user.setEmailVerified(true);
        return user;
    }

    private DonorProfile approvedProfile() {
        DonorProfile profile = new DonorProfile();
        profile.setOnboardingCompleted(true);
        profile.setEligibilityStatus(EligibilityStatus.ELIGIBLE);
        return profile;
    }

    private DonorSearchRequest request(String bloodGroup, String location) {
        DonorSearchRequest r = new DonorSearchRequest();
        r.setBloodGroup(bloodGroup);
        r.setLocation(location);
        return r;
    }

    private void makeEligible(Long donorId) {
        when(eligibilityService.isEligibleToDonate(donorId)).thenReturn(true);
        when(eligibilityService.daysUntilEligible(donorId)).thenReturn(0L);
    }

    private void makeIneligible(Long donorId, long days) {
        when(eligibilityService.isEligibleToDonate(donorId)).thenReturn(false);
        when(eligibilityService.daysUntilEligible(donorId)).thenReturn(days);
    }

    private void lastCompletedOn(Long donorId, LocalDate date) {
        if (date == null) {
            when(donationService.getLatestCompletedDonation(donorId)).thenReturn(Optional.empty());
            return;
        }
        Donation donation = new Donation();
        donation.setDonationDate(date);
        donation.setStatus(DonationStatus.COMPLETED);
        when(donationService.getLatestCompletedDonation(donorId)).thenReturn(Optional.of(donation));
    }

    private void withReliability(Long donorId, int score) {
        when(reliabilityScoreService.scoreFor(donorId)).thenReturn(score);
    }

    // --- Compatible donor-group filtering (boundary) ---

    @Test
    void searchForAPlus_queriesOnlyCompatibleDonorGroups() {
        User donor = donor(1L, "Alice", "A+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(donor));
        makeEligible(1L);
        lastCompletedOn(1L, LocalDate.of(2026, 3, 1));

        List<DonorMatch> result = matchingService.findEligibleDonors(request("A+", null));

        assertEquals(1, result.size());
        verify(userRepository).findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+"));
        verify(userRepository, never()).findByRoleAndBloodGroupInAndLocationContainingIgnoreCase(any(), any(), any());
    }

    @Test
    void searchForO_negative_queriesOnlyOnegativeDonors() {
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-"))).thenReturn(List.of());

        matchingService.findEligibleDonors(request("O-", null));

        verify(userRepository).findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-"));
    }

    // --- Location filtering ---

    @Test
    void searchWithLocation_usesCaseInsensitiveSubstringQuery() {
        User donor = donor(1L, "Alice", "A+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupInAndLocationContainingIgnoreCase(
                "INDIVIDUAL", Set.of("O-", "O+", "A-", "A+"), "chennai"))
                .thenReturn(List.of(donor));
        makeEligible(1L);
        lastCompletedOn(1L, LocalDate.of(2026, 3, 1));

        matchingService.findEligibleDonors(request("A+", "  chennai  "));

        verify(userRepository).findByRoleAndBloodGroupInAndLocationContainingIgnoreCase(
                "INDIVIDUAL", Set.of("O-", "O+", "A-", "A+"), "chennai");
    }

    @Test
    void blankLocation_treatedAsNoLocationFilter() {
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of());

        matchingService.findEligibleDonors(request("A+", "   "));

        verify(userRepository).findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+"));
    }

    // --- Eligible-only filtering through EligibilityService ---

    @Test
    void ineligibleDonor_isExcluded() {
        User eligibleUser = donor(1L, "Alice", "A+", "Chennai");
        User ineligibleUser = donor(2L, "Bob", "O+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(eligibleUser, ineligibleUser));
        makeEligible(1L);
        makeIneligible(2L, 40L);
        lastCompletedOn(1L, LocalDate.of(2026, 3, 1));
        lastCompletedOn(2L, LocalDate.of(2026, 8, 1));

        List<DonorMatch> result = matchingService.findEligibleDonors(request("A+", null));

        assertEquals(1, result.size());
        assertEquals("Alice", result.get(0).getName());
        verify(eligibilityService).isEligibleToDonate(1L);
        verify(eligibilityService).isEligibleToDonate(2L);
        verify(eligibilityService, never()).isEligibleToDonate(0L);
    }

        @Test
        void pendingDonor_isExcludedBeforeMedicalEligibilityCheck() {
        User donor = donor(1L, "Pending", "A+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn(
            "INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
            .thenReturn(List.of(donor));
        DonorProfile profile = approvedProfile();
        profile.setEligibilityStatus(EligibilityStatus.PENDING_REVIEW);
        when(donorProfileRepository.findByUserId(1L))
            .thenReturn(Optional.of(profile));

        assertTrue(matchingService.findEligibleDonors(
            request("A+", null)).isEmpty());
        verify(eligibilityService, never()).isEligibleToDonate(1L);
        }

        @Test
        void incompleteOrMissingProfile_isExcluded() {
        User incomplete = donor(1L, "Incomplete", "A+", "Chennai");
        User missing = donor(2L, "Missing", "O+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn(
            "INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
            .thenReturn(List.of(incomplete, missing));
        DonorProfile profile = approvedProfile();
        profile.setOnboardingCompleted(false);
        when(donorProfileRepository.findByUserId(1L))
            .thenReturn(Optional.of(profile));
        when(donorProfileRepository.findByUserId(2L))
            .thenReturn(Optional.empty());

        assertTrue(matchingService.findEligibleDonors(
            request("A+", null)).isEmpty());
        }

    @Test
    void allDonorsIneligible_returnsEmptyList() {
        User donor = donor(1L, "Alice", "A+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupInAndLocationContainingIgnoreCase(
                "INDIVIDUAL", Set.of("O-", "O+", "A-", "A+"), "Chennai"))
                .thenReturn(List.of(donor));
        makeIneligible(1L, 10L);

        assertTrue(matchingService.findEligibleDonors(request("A+", "Chennai")).isEmpty());
    }

    // --- Ordering: reliability desc, then recency, then name ---

    @Test
    void resultsOrderedByReliabilityScoreDescending_first() {
        User low = donor(1L, "Alice", "A+", "Chennai");
        User high = donor(2L, "Bob", "O+", "Chennai");
        User mid = donor(3L, "Carol", "A-", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(low, high, mid));
        makeEligible(1L);
        makeEligible(2L);
        makeEligible(3L);
        lastCompletedOn(1L, LocalDate.of(2026, 8, 1));
        lastCompletedOn(2L, LocalDate.of(2026, 3, 1));
        lastCompletedOn(3L, LocalDate.of(2026, 6, 1));
        withReliability(1L, 40);
        withReliability(2L, 90);
        withReliability(3L, 60);

        List<DonorMatch> result = matchingService.findEligibleDonors(request("A+", null));

        assertEquals(List.of("Bob", "Carol", "Alice"),
                result.stream().map(DonorMatch::getName).toList());
    }

    @Test
    void equalReliability_orderedByMostRecentDonation() {
        User recent = donor(1L, "Alice", "A+", "Chennai");
        User older = donor(2L, "Bob", "O+", "Chennai");
        User never = donor(3L, "Carol", "A-", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(never, recent, older));
        makeEligible(1L);
        makeEligible(2L);
        makeEligible(3L);
        lastCompletedOn(1L, LocalDate.of(2026, 8, 1));
        lastCompletedOn(2L, LocalDate.of(2026, 3, 1));
        lastCompletedOn(3L, null);
        withReliability(1L, 70);
        withReliability(2L, 70);
        withReliability(3L, 70);

        List<DonorMatch> result = matchingService.findEligibleDonors(request("A+", null));

        assertEquals(List.of("Alice", "Bob", "Carol"),
                result.stream().map(DonorMatch::getName).toList());
        assertNull(result.get(2).getLastDonationDate());
        assertTrue(result.get(2).isEligible());
    }

    @Test
    void equalReliabilityAndRecency_orderedByNameCaseInsensitive() {
        User b = donor(1L, "bob", "A+", "Chennai");
        User a = donor(2L, "Alice", "O+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(b, a));
        makeEligible(1L);
        makeEligible(2L);
        lastCompletedOn(1L, LocalDate.of(2026, 6, 1));
        lastCompletedOn(2L, LocalDate.of(2026, 6, 1));
        withReliability(1L, 80);
        withReliability(2L, 80);

        List<DonorMatch> result = matchingService.findEligibleDonors(request("A+", null));

        assertEquals(List.of("Alice", "bob"),
                result.stream().map(DonorMatch::getName).toList());
    }

    // --- Reliability score population ---

    @Test
    void reliabilityScore_populatedFromService() {
        User donor = donor(1L, "Alice", "A+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(donor));
        makeEligible(1L);
        lastCompletedOn(1L, LocalDate.of(2026, 3, 1));
        withReliability(1L, 58);

        DonorMatch match = matchingService.findEligibleDonors(request("A+", null)).get(0);

        assertEquals(58, match.getReliabilityScore());
    }

    @Test
    void reliabilityScore_zeroForNoHistory() {
        User donor = donor(1L, "Alice", "A+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(donor));
        makeEligible(1L);
        lastCompletedOn(1L, null);
        withReliability(1L, 0);

        DonorMatch match = matchingService.findEligibleDonors(request("A+", null)).get(0);

        assertEquals(0, match.getReliabilityScore());
    }

    // --- Empty results ---

    @Test
    void noCompatibleCandidates_returnsEmptyList() {
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of());

        List<DonorMatch> result = matchingService.findEligibleDonors(request("A+", null));

        assertTrue(result.isEmpty());
        verifyNoInteractions(donationService);
        verifyNoInteractions(eligibilityService);
        verifyNoInteractions(reliabilityScoreService);
    }

    // --- Invalid requests ---

    @Test
    void invalidBloodGroup_returnsEmptyWithoutTouchingRepository() {
        List<DonorMatch> result = matchingService.findEligibleDonors(request("Z+", "Chennai"));

        assertTrue(result.isEmpty());
        verifyNoInteractions(userRepository);
        verifyNoInteractions(donationService);
        verifyNoInteractions(eligibilityService);
        verifyNoInteractions(reliabilityScoreService);
    }

    @Test
    void nullBloodGroup_returnsEmptyWithoutTouchingRepository() {
        assertTrue(matchingService.findEligibleDonors(request(null, null)).isEmpty());
        verifyNoInteractions(userRepository);
    }

    // --- Match content ---

    @Test
    void matchExposesOnlyPresentationFields() {
        User donor = donor(1L, "Alice", "A+", "Chennai");
        donor.setPhone("9876543210");
        donor.setEmail("alice@example.com");
        donor.setPasswordHash("$2a$10$hash");
        donor.setGovIdNumber("GOV123");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(donor));
        makeEligible(1L);
        lastCompletedOn(1L, LocalDate.of(2026, 3, 1));
        withReliability(1L, 85);

        DonorMatch match = matchingService.findEligibleDonors(request("A+", null)).get(0);

        assertEquals(1L, match.getDonorId());
        assertEquals("Alice", match.getName());
        assertEquals("A+", match.getBloodGroup());
        assertEquals("Chennai", match.getLocation());
        assertEquals(0L, match.getDaysUntilEligible());
        assertTrue(match.isEligible());
        assertEquals(LocalDate.of(2026, 3, 1), match.getLastDonationDate());
        assertEquals(85, match.getReliabilityScore());
        assertThrows(NoSuchMethodException.class, () -> match.getClass().getMethod("getPhone"));
        assertThrows(NoSuchMethodException.class, () -> match.getClass().getMethod("getEmail"));
        assertThrows(NoSuchMethodException.class, () -> match.getClass().getMethod("getPasswordHash"));
        assertThrows(NoSuchMethodException.class, () -> match.getClass().getMethod("getGovIdNumber"));
        assertThrows(NoSuchMethodException.class, () -> match.getClass().getMethod("isVerified"));
    }

    // --- Delegation sanity ---

    @Test
    void ratingsDelegatedToReliabilityScoreService() {
        User donor = donor(1L, "Alice", "A+", "Chennai");
        when(userRepository.findByRoleAndBloodGroupIn("INDIVIDUAL", Set.of("O-", "O+", "A-", "A+")))
                .thenReturn(List.of(donor));
        makeEligible(1L);
        lastCompletedOn(1L, LocalDate.of(2026, 3, 1));

        matchingService.findEligibleDonors(request("A+", null));

        verify(eligibilityService).daysUntilEligible(1L);
        verify(donationService).getLatestCompletedDonation(1L);
        verify(reliabilityScoreService).scoreFor(1L);
        verifyNoMoreInteractions(reliabilityScoreService);
    }
}