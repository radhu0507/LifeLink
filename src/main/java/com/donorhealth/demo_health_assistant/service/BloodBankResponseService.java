package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.BloodGroupQuantity;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.BloodRequestItem;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.RequestFulfillment;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;
import com.donorhealth.demo_health_assistant.repository.BloodInventoryRepository;
import com.donorhealth.demo_health_assistant.repository.RequestFulfillmentRepository;
import com.donorhealth.demo_health_assistant.security.DonorTokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Handles the one-time YES/NO response used by blood banks. GET only previews;
 * POST performs an atomic conditional update so a link can never be accepted
 * twice or after expiry.
 */
@Service
public class BloodBankResponseService {

    public static final String ACTION_YES = "YES";
    public static final String ACTION_NO = "NO";

    private final RequestFulfillmentRepository fulfillmentRepository;
    private final BloodInventoryRepository inventoryRepository;
    private final DonorTokenService tokenService;
    private final AdminNotificationService adminNotificationService;
    private final Clock clock;

    public BloodBankResponseService(
            RequestFulfillmentRepository fulfillmentRepository,
            BloodInventoryRepository inventoryRepository,
            DonorTokenService tokenService,
            AdminNotificationService adminNotificationService,
            Clock clock) {
        this.fulfillmentRepository = fulfillmentRepository;
        this.inventoryRepository = inventoryRepository;
        this.tokenService = tokenService;
        this.adminNotificationService = adminNotificationService;
        this.clock = clock;
    }

    @Transactional
    public BloodBankResponseResult preview(String rawToken, String action) {
        if (!isValidAction(action)) {
            return BloodBankResponseResult.invalid();
        }

        RequestFulfillment fulfillment = findByRawToken(rawToken);
        if (fulfillment == null) {
            return BloodBankResponseResult.invalid();
        }

        LocalDateTime now = LocalDateTime.now(clock);

        if (fulfillment.getStatus() == FulfillmentStatus.EXPIRED) {
            return toResult(BloodBankResponseResult.State.EXPIRED, fulfillment);
        }

        if (fulfillment.getStatus() != FulfillmentStatus.PENDING) {
            return toResult(
                    BloodBankResponseResult.State.ALREADY_RESPONDED,
                    fulfillment);
        }

        if (isExpired(fulfillment, now)) {
            return expireAndReport(fulfillment, now);
        }

        return toResult(
                BloodBankResponseResult.State.PENDING_CONFIRMATION,
                fulfillment);
    }

    @Transactional
    public BloodBankResponseResult respond(String rawToken, String action) {
        if (!isValidAction(action)) {
            return BloodBankResponseResult.invalid();
        }

        RequestFulfillment fulfillment = findByRawToken(rawToken);
        if (fulfillment == null) {
            return BloodBankResponseResult.invalid();
        }

        LocalDateTime now = LocalDateTime.now(clock);

        if (fulfillment.getStatus() == FulfillmentStatus.EXPIRED) {
            return toResult(BloodBankResponseResult.State.EXPIRED, fulfillment);
        }

        if (fulfillment.getStatus() != FulfillmentStatus.PENDING) {
            return toResult(
                    BloodBankResponseResult.State.ALREADY_RESPONDED,
                    fulfillment);
        }

        if (isExpired(fulfillment, now)) {
            return expireAndReport(fulfillment, now);
        }

        boolean accepted = ACTION_YES.equals(
                action.trim().toUpperCase(Locale.ROOT));

        FulfillmentStatus target = accepted
                ? FulfillmentStatus.ACCEPTED
                : FulfillmentStatus.DECLINED;

        int offered = accepted ? calculateOfferedUnits(fulfillment) : 0;

        int updated = fulfillmentRepository.respondIfPending(
                fulfillment.getId(),
                target,
                offered,
                now);

        if (updated == 1) {
            RequestFulfillment latest = reload(fulfillment);
            notifyAdmins(latest, accepted);

            return toResult(
                    accepted
                            ? BloodBankResponseResult.State.ACCEPTED
                            : BloodBankResponseResult.State.DECLINED,
                    latest);
        }

        RequestFulfillment latest = reload(fulfillment);

        if (latest.getStatus() == FulfillmentStatus.EXPIRED) {
            return toResult(BloodBankResponseResult.State.EXPIRED, latest);
        }

        if (latest.getStatus() != FulfillmentStatus.PENDING) {
            return toResult(
                    BloodBankResponseResult.State.ALREADY_RESPONDED,
                    latest);
        }

        return expireAndReport(latest, LocalDateTime.now(clock));
    }

    private void notifyAdmins(
            RequestFulfillment fulfillment,
            boolean accepted) {

        BloodRequest request = fulfillment.getBloodRequest();
        String bankName = fulfillment.getBloodBank().getUser().getName();
        String reference = request.getRequestReference();

        String title = accepted
                ? "Blood bank accepted " + reference
                : "Blood bank declined " + reference;

        String message = accepted
                ? bankName + " accepted " + reference + " for up to "
                        + fulfillment.getUnitsOffered()
                        + " unit(s). Confirm an appointment and reserve stock "
                        + "from the blood bank matching page."
                : bankName + " declined " + reference
                        + ". No inventory was reserved.";

        adminNotificationService.notifyAdmins(
                request, fulfillment, title, message);
    }

    private int calculateOfferedUnits(RequestFulfillment fulfillment) {
        BloodRequest request = fulfillment.getBloodRequest();
        Long bankId = fulfillment.getBloodBank().getId();
        int offered = 0;

        for (BloodRequestItem item : request.getItems()) {
            int remaining = item.getUnitsRemaining();
            if (remaining <= 0) {
                continue;
            }

            long available = inventoryRepository.countAvailableUnits(
                    bankId, item.getBloodGroup());

            offered += (int) Math.min(remaining, available);
        }

        return offered;
    }

    private BloodBankResponseResult expireAndReport(
            RequestFulfillment fulfillment,
            LocalDateTime now) {

        fulfillmentRepository.expireIfPending(fulfillment.getId(), now);

        RequestFulfillment latest = reload(fulfillment);

        if (latest.getStatus() != FulfillmentStatus.PENDING
                && latest.getStatus() != FulfillmentStatus.EXPIRED) {
            return toResult(
                    BloodBankResponseResult.State.ALREADY_RESPONDED,
                    latest);
        }

        return toResult(BloodBankResponseResult.State.EXPIRED, latest);
    }

    private RequestFulfillment reload(RequestFulfillment fulfillment) {
        return fulfillmentRepository.findDetailedById(fulfillment.getId())
                .orElse(fulfillment);
    }

    private RequestFulfillment findByRawToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return null;
        }

        return fulfillmentRepository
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
            RequestFulfillment fulfillment,
            LocalDateTime now) {
        return fulfillment.getExpiresAt() != null
                && !fulfillment.getExpiresAt().isAfter(now);
    }

    private BloodBankResponseResult toResult(
            BloodBankResponseResult.State state,
            RequestFulfillment fulfillment) {

        BloodRequest request = fulfillment.getBloodRequest();

        List<BloodGroupQuantity> items = new ArrayList<>();
        for (BloodRequestItem item : request.getItems()) {
            items.add(new BloodGroupQuantity(
                    item.getBloodGroup(), item.getUnitsRequired()));
        }

        if (items.isEmpty() && request.getBloodGroup() != null) {
            items.add(new BloodGroupQuantity(
                    request.getBloodGroup(), request.getUnitsNeeded()));
        }

        return new BloodBankResponseResult(
                state,
                request.getRequestReference(),
                request.getHospitalName(),
                request.getCity(),
                request.getUrgency() == null
                        ? RequestUrgency.NORMAL
                        : request.getUrgency(),
                List.copyOf(items),
                fulfillment.getBloodBank().getUser().getName(),
                fulfillment.getUnitsOffered(),
                fulfillment.getStatus(),
                fulfillment.getAppointmentAt(),
                null);
    }
}
