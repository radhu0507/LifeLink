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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import static com.donorhealth.demo_health_assistant.service.BloodGroupCompat.compatibleDonorGroupsFor;

/**
 * Transactional persistence half of the donor dispatch workflow.
 *
 * <p>Notifications are committed before this class returns, so no database
 * transaction ever depends on an SMTP call succeeding.</p>
 */
@Service
public class DonorNotificationStore {

    private static final Logger log =
            LoggerFactory.getLogger(DonorNotificationStore.class);

    private static final String DONOR_ROLE = "INDIVIDUAL";
    private static final int NOTIFICATION_MULTIPLIER = 3;

    private final BloodRequestRepository bloodRequestRepository;
    private final UserRepository userRepository;
    private final DonorProfileRepository donorProfileRepository;
    private final DonorEmailNotificationRepository notificationRepository;
    private final EligibilityService eligibilityService;
    private final DonorTokenService tokenService;
    private final Clock clock;
    private final long expiryHours;

    public DonorNotificationStore(
            BloodRequestRepository bloodRequestRepository,
            UserRepository userRepository,
            DonorProfileRepository donorProfileRepository,
            DonorEmailNotificationRepository notificationRepository,
            EligibilityService eligibilityService,
            DonorTokenService tokenService,
            Clock clock,
            @Value("${app.donor-notification.expiry-hours:48}")
            long expiryHours) {

        this.bloodRequestRepository = bloodRequestRepository;
        this.userRepository = userRepository;
        this.donorProfileRepository = donorProfileRepository;
        this.notificationRepository = notificationRepository;
        this.eligibilityService = eligibilityService;
        this.tokenService = tokenService;
        this.clock = clock;
        this.expiryHours = expiryHours;
    }

    /**
     * Creates and commits notification rows for an approved request.
     *
     * @return personalised email payloads, or an empty list when the request
     *         is not approved, already dispatched, or has no eligible donors
     */
    @Transactional
    public List<DonorAlertEmail> prepareBatch(Long bloodRequestId) {

        BloodRequest request = bloodRequestRepository
                .findById(bloodRequestId)
                .orElse(null);

        if (request == null) {
            log.warn(
                    "Skipping donor dispatch: request {} no longer exists.",
                    bloodRequestId);
            return List.of();
        }

        if (request.getStatus() != RequestStatus.APPROVED) {
            log.warn(
                    "Skipping donor dispatch: request {} is {}.",
                    bloodRequestId,
                    request.getStatus());
            return List.of();
        }

        Set<String> compatibleGroups =
                compatibleDonorGroupsFor(request.getBloodGroup());

        if (compatibleGroups.isEmpty()) {
            log.warn(
                    "Skipping donor dispatch: request {} has an invalid blood group.",
                    bloodRequestId);
            return List.of();
        }

        String city = normalize(request.getCity());
        LocalDateTime now = LocalDateTime.now(clock);

    if (notificationRepository.existsByBloodRequestId(bloodRequestId)) {
        return prepareFailedRetries(
            request, bloodRequestId, compatibleGroups, city, now);
    }

    List<User> candidates = userRepository.findMatchingDonors(
        DONOR_ROLE,
        compatibleGroups,
        city);

        List<Candidate> eligible = new ArrayList<>();

        for (User candidate : candidates) {
        if (!isEligibleForNotification(
            candidate, bloodRequestId, false)) {
                continue;
            }

            long previousAlerts =
                    notificationRepository.countByDonorId(candidate.getId());

            eligible.add(new Candidate(
                    candidate,
                    previousAlerts,
                    ThreadLocalRandom.current().nextLong()));
        }

        // Fair rotation: donors with the fewest previous alerts come first;
        // ties are randomly ordered so the same people are not always picked.
        eligible.sort(
                Comparator.comparingLong(Candidate::previousAlerts)
                        .thenComparingLong(Candidate::rotationKey));

        int target = NOTIFICATION_MULTIPLIER
                * Math.max(1, request.getUnitsNeeded());

        int selectionSize = Math.min(target, eligible.size());

        if (selectionSize == 0) {
            log.warn(
                    "No eligible donors found for approved request {}.",
                    bloodRequestId);
            return List.of();
        }

        List<DonorEmailNotification> entities = new ArrayList<>(selectionSize);
        List<DonorAlertEmail> payloads = new ArrayList<>(selectionSize);

        for (int index = 0; index < selectionSize; index++) {
            User donor = eligible.get(index).user();

            String rawToken = generateUniqueToken();
            String tokenHash = tokenService.hash(rawToken);
            LocalDateTime expiresAt = now.plusHours(expiryHours);

            DonorEmailNotification notification = new DonorEmailNotification();
            notification.setBloodRequest(request);
            notification.setDonor(donor);
            notification.setTokenHash(tokenHash);
            notification.setResponseStatus(ResponseStatus.PENDING);
            notification.setDeliveryStatus(DeliveryStatus.PENDING);
            notification.setExpiresAt(expiresAt);

            entities.add(notification);

            payloads.add(new DonorAlertEmail(
                    null,
                    donor.getEmail(),
                    donor.getName(),
                    request.getPatientName(),
                    request.getBloodGroup(),
                    request.getUnitsNeeded(),
                    request.getHospitalName(),
                    request.getCity(),
                    urgencyFor(request.getUnitsNeeded()),
                    requestReference(request.getId()),
                    rawToken,
                    expiresAt));
        }

        List<DonorEmailNotification> saved =
                notificationRepository.saveAll(entities);

        List<DonorAlertEmail> committed = new ArrayList<>(saved.size());

        for (int index = 0; index < saved.size(); index++) {
            DonorAlertEmail payload = payloads.get(index);
            committed.add(new DonorAlertEmail(
                    saved.get(index).getId(),
                    payload.donorEmail(),
                    payload.donorName(),
                    payload.patientName(),
                    payload.bloodGroup(),
                    payload.unitsNeeded(),
                    payload.hospitalName(),
                    payload.city(),
                    payload.urgency(),
                    payload.requestReference(),
                    payload.rawToken(),
                    payload.expiresAt()));
        }

        log.info(
                "Prepared {} donor notification(s) for request {} (target {}).",
                committed.size(),
                bloodRequestId,
                target);

        return committed;
    }

    @Transactional(readOnly = true)
    public List<Long> findRequestsWithFailedNotifications() {
        return notificationRepository.findDistinctBloodRequestIdsByDeliveryStatus(
                DeliveryStatus.FAILED);
    }

    @Transactional
    public void markSent(Long notificationId, int attempts) {
        notificationRepository.markDeliverySent(
                notificationId,
                DeliveryStatus.SENT,
                attempts,
                LocalDateTime.now(clock));
    }

    @Transactional
    public void markFailed(
            Long notificationId,
            int attempts,
            String error) {

        String safeError = error == null
                ? "Unknown mail error"
                : error;

        if (safeError.length() > 500) {
            safeError = safeError.substring(0, 500);
        }

        notificationRepository.markDeliveryFailed(
                notificationId,
                DeliveryStatus.FAILED,
                attempts,
                safeError);
    }

    private boolean isEligibleForNotification(
            User donor,
            Long bloodRequestId,
            boolean existingNotification) {

        if (donor == null || donor.getId() == null) {
            return false;
        }

        if (!donor.isEmailVerified()) {
            return false;
        }

        if (donor.getEmail() == null || donor.getEmail().isBlank()) {
            return false;
        }

        // Existing 90-day medical eligibility rule.
        if (!eligibilityService.isEligibleToDonate(donor.getId())) {
            return false;
        }

        DonorProfile profile = donorProfileRepository
                .findByUserId(donor.getId())
                .orElse(null);

        if (profile == null
            || !profile.isOnboardingCompleted()
            || profile.getEligibilityStatus() != EligibilityStatus.ELIGIBLE) {
            return false;
        }

        // Extra safety against a race with another dispatch.
        return existingNotification || !notificationRepository
                .existsByBloodRequestIdAndDonorId(
                        bloodRequestId,
                        donor.getId());
    }

        private List<DonorAlertEmail> prepareFailedRetries(
            BloodRequest request,
            Long bloodRequestId,
            Set<String> compatibleGroups,
            String city,
            LocalDateTime now) {

        List<DonorEmailNotification> failed =
            notificationRepository.findByBloodRequestIdAndDeliveryStatus(
                bloodRequestId,
                DeliveryStatus.FAILED);

        if (failed.isEmpty()) {
            log.info(
                "Skipping donor dispatch: request {} already has notifications.",
                bloodRequestId);
            return List.of();
        }

        List<DonorEmailNotification> retryable = new ArrayList<>();
        List<DonorAlertEmail> alerts = new ArrayList<>();

        for (DonorEmailNotification notification : failed) {
            User donor = notification.getDonor();

            if (donor == null
                || !compatibleGroups.contains(donor.getBloodGroup())
                || !matchesCity(donor.getLocation(), city)
                || !isEligibleForNotification(
                donor, bloodRequestId, true)) {
            continue;
            }

            String rawToken = generateUniqueToken();
            LocalDateTime expiresAt = now.plusHours(expiryHours);

            notification.setTokenHash(tokenService.hash(rawToken));
            notification.setResponseStatus(ResponseStatus.PENDING);
            notification.setDeliveryStatus(DeliveryStatus.PENDING);
            notification.setLastDeliveryError(null);
            notification.setSentAt(null);
            notification.setExpiresAt(expiresAt);
            retryable.add(notification);

            alerts.add(createAlert(request, donor, notification.getId(),
                rawToken, expiresAt));
        }

        if (retryable.isEmpty()) {
            return List.of();
        }

        notificationRepository.saveAll(retryable);
        log.info(
            "Prepared {} failed donor notification retry/retries for request {}.",
            retryable.size(),
            bloodRequestId);
        return alerts;
        }

        private DonorAlertEmail createAlert(
            BloodRequest request,
            User donor,
            Long notificationId,
            String rawToken,
            LocalDateTime expiresAt) {

        return new DonorAlertEmail(
            notificationId,
            donor.getEmail(),
            donor.getName(),
            request.getPatientName(),
            request.getBloodGroup(),
            request.getUnitsNeeded(),
            request.getHospitalName(),
            request.getCity(),
            urgencyFor(request.getUnitsNeeded()),
            requestReference(request.getId()),
            rawToken,
            expiresAt);
        }

        private boolean matchesCity(String donorLocation, String city) {
        return city == null
            || (donorLocation != null
            && donorLocation.toLowerCase(java.util.Locale.ROOT)
            .contains(city.toLowerCase(java.util.Locale.ROOT)));
        }

    private String generateUniqueToken() {
        for (int attempt = 0; attempt < 5; attempt++) {
            String token = tokenService.generateToken();
            if (!notificationRepository.existsByTokenHash(
                    tokenService.hash(token))) {
                return token;
            }
        }
        throw new IllegalStateException(
                "Unable to generate a unique donor response token.");
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String requestReference(Long id) {
        return String.format("BR-%06d", id);
    }

    private String urgencyFor(int unitsNeeded) {
        if (unitsNeeded >= 3) {
            return "CRITICAL";
        }
        if (unitsNeeded == 2) {
            return "URGENT";
        }
        return "NORMAL";
    }

    private record Candidate(User user, long previousAlerts, long rotationKey) {
    }
}
