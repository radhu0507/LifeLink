package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorAlertEmail;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.DonorEmailNotification;
import com.donorhealth.demo_health_assistant.model.DonorProfile;
import com.donorhealth.demo_health_assistant.model.EligibilityStatus;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.ResponseStatus;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.BloodRequestRepository;
import com.donorhealth.demo_health_assistant.repository.DonorEmailNotificationRepository;
import com.donorhealth.demo_health_assistant.repository.DonorProfileRepository;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import com.donorhealth.demo_health_assistant.security.DonorTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DonorNotificationStoreTest {

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-09-01T10:00:00Z"),
            ZoneOffset.UTC);

    private static final Set<String> A_PLUS_COMPATIBLE =
            Set.of("O-", "O+", "A-", "A+");

    private BloodRequestRepository bloodRequestRepository;
    private UserRepository userRepository;
    private DonorProfileRepository donorProfileRepository;
    private DonorEmailNotificationRepository notificationRepository;
    private EligibilityService eligibilityService;
    private DonorTokenService tokenService;
    private DonorNotificationStore store;

    @BeforeEach
    void setUp() {
        bloodRequestRepository = mock(BloodRequestRepository.class);
        userRepository = mock(UserRepository.class);
        donorProfileRepository = mock(DonorProfileRepository.class);
        notificationRepository = mock(DonorEmailNotificationRepository.class);
        eligibilityService = mock(EligibilityService.class);
        tokenService = new DonorTokenService();

        store = new DonorNotificationStore(
                bloodRequestRepository,
                userRepository,
                donorProfileRepository,
                notificationRepository,
                eligibilityService,
                tokenService,
                CLOCK,
                48);

        when(notificationRepository.existsByBloodRequestId(anyLong()))
                .thenReturn(false);
        when(notificationRepository.existsByBloodRequestIdAndDonorId(
                anyLong(), anyLong())).thenReturn(false);
        when(notificationRepository.existsByTokenHash(anyString()))
                .thenReturn(false);
        when(notificationRepository.countByDonorId(anyLong())).thenReturn(0L);
        when(donorProfileRepository.findByUserId(anyLong()))
                .thenAnswer(invocation -> Optional.of(approvedProfile()));
        when(eligibilityService.isEligibleToDonate(anyLong())).thenReturn(true);

        when(notificationRepository.saveAll(anyList()))
                .thenAnswer(invocation -> {
                    List<DonorEmailNotification> entities =
                            new ArrayList<>(invocation.getArgument(0));
                    long id = 100L;
                    for (DonorEmailNotification entity : entities) {
                                                if (entity.getId() == null) {
                                                        entity.setId(id++);
                                                }
                    }
                    return entities;
                });
    }

    private BloodRequest request(int units) {
        BloodRequest request = new BloodRequest();
        request.setId(1L);
        request.setPatientName("Patient One");
        request.setBloodGroup("A+");
        request.setUnitsNeeded(units);
        request.setHospitalName("City Hospital");
        request.setHospitalAddress("12 Main Road");
        request.setCity("Chennai");
        request.setContactNumber("9876543210");
        request.setProofFilePath("proof.pdf");
        request.setStatus(RequestStatus.APPROVED);
        return request;
    }

    private User donor(long id, String name, String email) {
        User donor = new User();
        donor.setId(id);
        donor.setName(name);
        donor.setEmail(email);
        donor.setPhone("900000000" + id);
        donor.setPasswordHash("hash");
        donor.setRole("INDIVIDUAL");
        donor.setBloodGroup("O+");
        donor.setLocation("Chennai");
        donor.setVerified(true);
                donor.setEmailVerified(true);
        return donor;
    }

        private DonorProfile approvedProfile() {
                DonorProfile profile = new DonorProfile();
                profile.setOnboardingCompleted(true);
                profile.setEligibilityStatus(EligibilityStatus.ELIGIBLE);
                return profile;
        }

    private void matchingDonors(BloodRequest request, List<User> donors) {
        when(bloodRequestRepository.findById(1L))
                .thenReturn(Optional.of(request));
        when(userRepository.findMatchingDonors(
                "INDIVIDUAL", A_PLUS_COMPATIBLE, "Chennai"))
                .thenReturn(donors);
    }

    @Test
    void prepareBatch_usesCompatibleGroupsAndRequestedCity() {
        matchingDonors(request(1), List.of(
                donor(1L, "Alice", "alice@example.com"),
                donor(2L, "Bob", "bob@example.com")));

        List<DonorAlertEmail> alerts = store.prepareBatch(1L);

        assertEquals(2, alerts.size());
        verify(userRepository).findMatchingDonors(
                "INDIVIDUAL", A_PLUS_COMPATIBLE, "Chennai");
        assertEquals("BR-000001", alerts.get(0).requestReference());
        assertEquals("NORMAL", alerts.get(0).urgency());
        assertEquals("City Hospital", alerts.get(0).hospitalName());
        assertEquals("Chennai", alerts.get(0).city());
        assertEquals("Patient One", alerts.get(0).patientName());
        assertEquals("A+", alerts.get(0).bloodGroup());
    }

    @Test
    void prepareBatch_excludesDeferredUnavailableDonor() {
        BloodRequest request = request(1);
        User available = donor(1L, "Available", "available@example.com");
        User deferred = donor(2L, "Deferred", "deferred@example.com");
        matchingDonors(request, List.of(available, deferred));

        DonorProfile deferredProfile = new DonorProfile();
        deferredProfile.setUser(deferred);
        deferredProfile.setEligibilityStatus(EligibilityStatus.DEFERRED);
        when(donorProfileRepository.findByUserId(2L))
                .thenReturn(Optional.of(deferredProfile));

        List<DonorAlertEmail> alerts = store.prepareBatch(1L);

        assertEquals(1, alerts.size());
        assertEquals("available@example.com", alerts.get(0).donorEmail());
        assertEquals("Available", alerts.get(0).donorName());
    }

    @Test
    void prepareBatch_excludesUnverifiedAndMedicallyIneligibleDonors() {
        BloodRequest request = request(1);
        User unverified = donor(1L, "Unverified", "unverified@example.com");
        unverified.setEmailVerified(false);
        User ineligible = donor(2L, "Ineligible", "ineligible@example.com");
        matchingDonors(request, List.of(unverified, ineligible));

        when(eligibilityService.isEligibleToDonate(2L)).thenReturn(false);

        assertTrue(store.prepareBatch(1L).isEmpty());
        verify(notificationRepository, never()).saveAll(anyList());
    }

    @Test
    void prepareBatch_createsThreeAlertsPerUnit() {
        matchingDonors(request(2), List.of(
                donor(1L, "D1", "d1@example.com"),
                donor(2L, "D2", "d2@example.com"),
                donor(3L, "D3", "d3@example.com"),
                donor(4L, "D4", "d4@example.com"),
                donor(5L, "D5", "d5@example.com"),
                donor(6L, "D6", "d6@example.com"),
                donor(7L, "D7", "d7@example.com")));

        List<DonorAlertEmail> alerts = store.prepareBatch(1L);

        assertEquals(6, alerts.size());
        assertEquals("URGENT", alerts.get(0).urgency());

        Set<String> tokens = new java.util.HashSet<>();
        for (DonorAlertEmail alert : alerts) {
            assertTrue(tokens.add(alert.rawToken()));
        }
        assertEquals(6, tokens.size());
        assertEquals(
                LocalDateTime.of(2026, 9, 3, 10, 0),
                alerts.get(0).expiresAt());
    }

    @Test
    void prepareBatch_usesAllAvailableDonorsWhenFewerThanTarget() {
        matchingDonors(request(3), List.of(
                donor(1L, "D1", "d1@example.com"),
                donor(2L, "D2", "d2@example.com")));

        List<DonorAlertEmail> alerts = store.prepareBatch(1L);

        assertEquals(2, alerts.size());
        assertEquals("CRITICAL", alerts.get(0).urgency());
    }

    @Test
    void prepareBatch_prefersDonorsWithFewerPreviousAlerts() {
        BloodRequest request = request(1);
        User fresh1 = donor(1L, "Fresh 1", "f1@example.com");
        User fresh2 = donor(2L, "Fresh 2", "f2@example.com");
        User fresh3 = donor(3L, "Fresh 3", "f3@example.com");
        User busy = donor(4L, "Busy", "busy@example.com");
        matchingDonors(request, List.of(fresh1, fresh2, fresh3, busy));

        when(notificationRepository.countByDonorId(4L)).thenReturn(25L);

        List<DonorAlertEmail> alerts = store.prepareBatch(1L);

        assertEquals(3, alerts.size());
        assertTrue(alerts.stream()
                .noneMatch(alert -> alert.donorEmail().equals("busy@example.com")));
    }

    @Test
    @SuppressWarnings("unchecked")
    void prepareBatch_persistsOnlyTokenHashes() {
        matchingDonors(request(1),
                List.of(donor(1L, "Alice", "alice@example.com")));

        List<DonorAlertEmail> alerts = store.prepareBatch(1L);
        String rawToken = alerts.get(0).rawToken();

        org.mockito.ArgumentCaptor<Iterable> captor =
                org.mockito.ArgumentCaptor.forClass(Iterable.class);
        verify(notificationRepository).saveAll(captor.capture());

        for (Object value : captor.getValue()) {
            DonorEmailNotification notification =
                    (DonorEmailNotification) value;
            assertEquals(tokenService.hash(rawToken), notification.getTokenHash());
            assertNotEquals(rawToken, notification.getTokenHash());
        }
    }

    @Test
    void prepareBatch_isIdempotentForAlreadyDispatchedRequest() {
        when(notificationRepository.existsByBloodRequestId(1L))
                .thenReturn(true);

        assertTrue(store.prepareBatch(1L).isEmpty());

        verifyNoInteractions(userRepository, eligibilityService);
        verify(notificationRepository, never()).saveAll(anyList());
    }

    @Test
    void prepareBatch_retriesFailedRowsWithoutCreatingDuplicates() {
        BloodRequest request = request(1);
        User donor = donor(1L, "Retry", "retry@example.com");
        DonorEmailNotification failed = new DonorEmailNotification();
        failed.setId(42L);
        failed.setBloodRequest(request);
        failed.setDonor(donor);
        failed.setTokenHash("old-hash");
        failed.setDeliveryStatus(DeliveryStatus.FAILED);
        failed.setResponseStatus(ResponseStatus.PENDING);
        matchingDonors(request, List.of(donor));
        when(notificationRepository.existsByBloodRequestId(1L))
                .thenReturn(true);
        when(notificationRepository.findByBloodRequestIdAndDeliveryStatus(
                1L, DeliveryStatus.FAILED))
                .thenReturn(List.of(failed));

        List<DonorAlertEmail> alerts = store.prepareBatch(1L);

        assertEquals(1, alerts.size());
        assertEquals(42L, alerts.get(0).notificationId());
        assertNotEquals("old-hash", tokenService.hash(alerts.get(0).rawToken()));
        assertEquals(DeliveryStatus.PENDING, failed.getDeliveryStatus());
        verify(notificationRepository).saveAll(List.of(failed));
        verify(userRepository, never()).findMatchingDonors(
                anyString(), anySet(), any());
    }

    @Test
    void prepareBatch_excludesPendingReviewAndMissingProfiles() {
        BloodRequest request = request(1);
        User pending = donor(1L, "Pending", "pending@example.com");
        User noProfile = donor(2L, "No profile", "no-profile@example.com");
        matchingDonors(request, List.of(pending, noProfile));
        DonorProfile pendingProfile = approvedProfile();
        pendingProfile.setEligibilityStatus(EligibilityStatus.PENDING_REVIEW);
        when(donorProfileRepository.findByUserId(1L))
                .thenReturn(Optional.of(pendingProfile));
        when(donorProfileRepository.findByUserId(2L))
                .thenReturn(Optional.empty());

        assertTrue(store.prepareBatch(1L).isEmpty());
        verify(notificationRepository, never()).saveAll(anyList());
    }

    @Test
    void prepareBatch_skipsRequestThatIsNotApproved() {
        BloodRequest request = request(1);
        request.setStatus(RequestStatus.PENDING);
        when(bloodRequestRepository.findById(1L))
                .thenReturn(Optional.of(request));

        assertTrue(store.prepareBatch(1L).isEmpty());

        verifyNoInteractions(userRepository, notificationRepository);
    }

    @Test
    void prepareBatch_skipsMissingRequest() {
        when(bloodRequestRepository.findById(1L))
                .thenReturn(Optional.empty());

        assertTrue(store.prepareBatch(1L).isEmpty());

        verifyNoInteractions(userRepository);
    }

    @Test
    void prepareBatch_returnsEmptyWhenNoEligibleDonorsExist() {
        matchingDonors(request(1), List.of());

        assertTrue(store.prepareBatch(1L).isEmpty());

        verify(notificationRepository, never()).saveAll(anyList());
    }
}
