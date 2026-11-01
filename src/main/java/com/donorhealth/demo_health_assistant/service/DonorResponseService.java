package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.DonorEmailNotification;
import com.donorhealth.demo_health_assistant.model.ResponseStatus;
import com.donorhealth.demo_health_assistant.repository.DonorEmailNotificationRepository;
import com.donorhealth.demo_health_assistant.security.DonorTokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Validates and processes one-click donor responses.
 *
 * <p>Security notes:</p>
 * <ul>
 *   <li>Only a SHA-256 hash of the token is compared with the database.</li>
 *   <li>Responses are applied with an atomic conditional UPDATE, so two
 *       simultaneous clicks can never overwrite each other.</li>
 *   <li>A YES response records willingness to be contacted for this specific
 *       request. The donor's global availability and medical eligibility are
 *       never modified here.</li>
 * </ul>
 */
@Service
public class DonorResponseService {

    public static final String ACTION_YES = "YES";
    public static final String ACTION_NO = "NO";

    private static final Logger log =
            LoggerFactory.getLogger(DonorResponseService.class);

    private final DonorEmailNotificationRepository notificationRepository;
    private final DonorTokenService tokenService;
    private final Clock clock;

    public DonorResponseService(
            DonorEmailNotificationRepository notificationRepository,
            DonorTokenService tokenService,
            Clock clock) {

        this.notificationRepository = notificationRepository;
        this.tokenService = tokenService;
        this.clock = clock;
    }

    @Transactional
    public DonorResponseResult preview(
            String rawToken,
            String action) {

        if (!isValidAction(action)) {
            return DonorResponseResult.invalid();
        }

        DonorEmailNotification notification =
                findByRawToken(rawToken);

        if (notification == null) {
            return DonorResponseResult.invalid();
        }

        LocalDateTime now = LocalDateTime.now(clock);

        // A response that was already recorded keeps its meaning even after
        // the link's expiry time; only still-pending links can expire.
        if (notification.getResponseStatus() == ResponseStatus.EXPIRED) {
            return toResult(DonorResponseResult.State.EXPIRED, notification);
        }

        if (notification.getResponseStatus() != ResponseStatus.PENDING) {
            return toResult(
                    DonorResponseResult.State.ALREADY_RESPONDED,
                    notification);
        }

        if (isExpired(notification, now)) {
            return expireAndReport(notification, now);
        }

        return toResult(
                DonorResponseResult.State.PENDING_CONFIRMATION,
                notification);
    }

    @Transactional
    public DonorResponseResult respond(
            String rawToken,
            String action) {

        if (!isValidAction(action)) {
            return DonorResponseResult.invalid();
        }

        DonorEmailNotification notification =
                findByRawToken(rawToken);

        if (notification == null) {
            return DonorResponseResult.invalid();
        }

        LocalDateTime now = LocalDateTime.now(clock);

        // Never reinterpret an already-recorded response as an expiry.
        if (notification.getResponseStatus() == ResponseStatus.EXPIRED) {
            return toResult(DonorResponseResult.State.EXPIRED, notification);
        }

        if (notification.getResponseStatus() != ResponseStatus.PENDING) {
            return toResult(
                    DonorResponseResult.State.ALREADY_RESPONDED,
                    notification);
        }

        if (isExpired(notification, now)) {
            return expireAndReport(notification, now);
        }

        ResponseStatus target = ACTION_YES.equals(
                action.trim().toUpperCase(Locale.ROOT))
                ? ResponseStatus.ACCEPTED
                : ResponseStatus.DECLINED;

        int updated = notificationRepository.updateResponseIfPending(
                notification.getId(),
                target,
                ResponseStatus.PENDING,
                now,
                now);

        if (updated == 1) {
            log.info(
                    "Donor response recorded for notification {} ({}).",
                    notification.getId(),
                    target);

            return toResult(
                    target == ResponseStatus.ACCEPTED
                            ? DonorResponseResult.State.ACCEPTED
                            : DonorResponseResult.State.DECLINED,
                    reload(notification));
        }

        // Another click won the race, or the link expired in between.
        DonorEmailNotification latest = notificationRepository
                .findById(notification.getId())
                .orElse(null);

        if (latest == null) {
            return DonorResponseResult.invalid();
        }

        if (latest.getResponseStatus() == ResponseStatus.EXPIRED) {
            return toResult(DonorResponseResult.State.EXPIRED, latest);
        }

        if (latest.getResponseStatus() != ResponseStatus.PENDING) {
            return toResult(
                    DonorResponseResult.State.ALREADY_RESPONDED,
                    latest);
        }

        return expireAndReport(latest, LocalDateTime.now(clock));
    }

    /**
     * Marks a pending notification as expired and reports the status that is
     * actually stored afterwards. If a concurrent click recorded a response
     * between the caller's read and this update, that response is reported
     * instead of an expiry.
     */
    private DonorResponseResult expireAndReport(
            DonorEmailNotification notification,
            LocalDateTime now) {

        notificationRepository.expireIfPending(
                notification.getId(),
                ResponseStatus.EXPIRED,
                ResponseStatus.PENDING,
                now);

        DonorEmailNotification latest = reload(notification);

        if (latest.getResponseStatus() != ResponseStatus.PENDING
                && latest.getResponseStatus() != ResponseStatus.EXPIRED) {
            return toResult(
                    DonorResponseResult.State.ALREADY_RESPONDED,
                    latest);
        }

        return toResult(DonorResponseResult.State.EXPIRED, latest);
    }

    private DonorEmailNotification reload(
            DonorEmailNotification notification) {

        return notificationRepository
                .findById(notification.getId())
                .orElse(notification);
    }

    private DonorEmailNotification findByRawToken(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            return null;
        }

        return notificationRepository
                .findByTokenHash(tokenService.hash(rawToken))
                .orElse(null);
    }

    private boolean isValidAction(String action) {
        if (action == null) {
            return false;
        }
        String normalized = action.trim().toUpperCase(Locale.ROOT);
        return ACTION_YES.equals(normalized) || ACTION_NO.equals(normalized);
    }

    private boolean isExpired(
            DonorEmailNotification notification,
            LocalDateTime now) {

        return notification.getExpiresAt() != null
                && !notification.getExpiresAt().isAfter(now);
    }

    private DonorResponseResult toResult(
            DonorResponseResult.State state,
            DonorEmailNotification notification) {

        BloodRequest request = notification.getBloodRequest();

        return new DonorResponseResult(
                state,
                request == null
                        ? null
                        : String.format("BR-%06d", request.getId()),
                request == null ? null : request.getBloodGroup(),
                request == null ? 0 : request.getUnitsNeeded(),
                request == null ? null : request.getHospitalName(),
                request == null ? null : request.getCity(),
                notification.getResponseStatus());
    }
}
