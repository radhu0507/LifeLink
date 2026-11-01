package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.AdminFulfillmentView;
import com.donorhealth.demo_health_assistant.dto.BloodGroupQuantity;
import com.donorhealth.demo_health_assistant.dto.FulfillmentConfirmedEvent;
import com.donorhealth.demo_health_assistant.model.BloodInventory;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.BloodRequestItem;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.RequestFulfillment;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;
import com.donorhealth.demo_health_assistant.repository.BloodInventoryRepository;
import com.donorhealth.demo_health_assistant.repository.BloodRequestRepository;
import com.donorhealth.demo_health_assistant.repository.RequestFulfillmentRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Admin-only appointment confirmation and inventory reservation.
 *
 * <p>Stock is reserved only after an accepted offer is confirmed. Each reserve
 * is an atomic conditional UPDATE, and the whole confirmation is one
 * transaction, so multi-group confirmations either reserve every allocated
 * unit or none of them.</p>
 */
@Service
public class BloodBankFulfillmentService {

    private final BloodRequestRepository requestRepository;
    private final RequestFulfillmentRepository fulfillmentRepository;
    private final BloodInventoryRepository inventoryRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public BloodBankFulfillmentService(
            BloodRequestRepository requestRepository,
            RequestFulfillmentRepository fulfillmentRepository,
            BloodInventoryRepository inventoryRepository,
            ApplicationEventPublisher eventPublisher,
            Clock clock) {
        this.requestRepository = requestRepository;
        this.fulfillmentRepository = fulfillmentRepository;
        this.inventoryRepository = inventoryRepository;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AdminFulfillmentView> listAdminMatches(
            FulfillmentStatus statusFilter) {

        return fulfillmentRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .filter(f -> statusFilter == null
                        || f.getStatus() == statusFilter)
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminFulfillmentView getAdminView(Long fulfillmentId) {
        return toView(requireFulfillment(fulfillmentId));
    }

    @Transactional
    public RequestFulfillment confirm(
            Long fulfillmentId,
            Integer requestedUnits,
            LocalDateTime appointmentAt,
            String adminNotes) {

        RequestFulfillment fulfillment = requireFulfillment(fulfillmentId);

        if (fulfillment.getStatus() != FulfillmentStatus.ACCEPTED
                && fulfillment.getStatus() != FulfillmentStatus.SHORTLISTED) {
            throw new IllegalStateException(
                    "Only an accepted or shortlisted offer can be confirmed.");
        }

        if (appointmentAt == null
                || !appointmentAt.isAfter(LocalDateTime.now(clock))) {
            throw new IllegalArgumentException(
                    "Choose an appointment date and time in the future.");
        }

        BloodRequest request = fulfillment.getBloodRequest();
        List<BloodRequestItem> items = request.getItems();

        if (items.isEmpty()) {
            throw new IllegalStateException(
                    "This request has no blood group items.");
        }

        Long bankId = fulfillment.getBloodBank().getId();
        int maximumAvailable = Math.min(
                fulfillment.getUnitsOffered(),
                calculateMaximumAvailable(items, bankId));

        if (maximumAvailable <= 0) {
            throw new IllegalStateException(
                    "This blood bank has no unreserved stock for the "
                            + "remaining request.");
        }

        int units = requestedUnits == null
                ? maximumAvailable
                : requestedUnits;

        if (units < 1 || units > maximumAvailable) {
            throw new IllegalArgumentException(
                    "Only " + maximumAvailable
                            + " unit(s) are currently available. Enter a "
                            + "quantity between 1 and " + maximumAvailable + ".");
        }

        int remainingToAllocate = units;
        List<String> allocations = new ArrayList<>();

        for (BloodRequestItem item : items) {
            if (remainingToAllocate <= 0) {
                break;
            }

            int itemRemaining = item.getUnitsRemaining();
            if (itemRemaining <= 0) {
                continue;
            }

            long available = inventoryRepository.countAvailableUnits(
                    bankId, item.getBloodGroup());

            int take = Math.min(
                    remainingToAllocate,
                    Math.min(itemRemaining, (int) available));

            if (take <= 0) {
                continue;
            }

            BloodInventory inventory = inventoryRepository
                    .findByOrganizationIdAndBloodGroup(
                            bankId, item.getBloodGroup())
                    .orElseThrow(() -> new IllegalStateException(
                            "Inventory row missing for "
                                    + item.getBloodGroup()));

            int reserved = inventoryRepository.reserveIfAvailable(
                    inventory.getId(), take);

            if (reserved != 1) {
                long latest = inventoryRepository.countAvailableUnits(
                        bankId, item.getBloodGroup());
                throw new IllegalStateException(
                        "Stock changed while confirming. Only " + latest
                                + " unit(s) of " + item.getBloodGroup()
                                + " remain. Nothing was reserved.");
            }

            item.setUnitsFulfilled(item.getUnitsFulfilled() + take);
            allocations.add(item.getBloodGroup() + ":" + take);
            remainingToAllocate -= take;
        }

        if (remainingToAllocate != 0) {
            throw new IllegalStateException(
                    "Stock changed while confirming. Nothing was reserved.");
        }

        String allocationSummary = String.join(", ", allocations);

        fulfillment.setUnitsConfirmed(units);
        fulfillment.setStatus(FulfillmentStatus.CONFIRMED);
        fulfillment.setAppointmentAt(appointmentAt);
        fulfillment.setAdminNotes(trimToNull(adminNotes));
        fulfillment.setConfirmedAllocation(allocationSummary);

        fulfillmentRepository.save(fulfillment);
        refreshRequestStatus(request, items);

        eventPublisher.publishEvent(new FulfillmentConfirmedEvent(
                fulfillment.getId(),
                request.getRequestReference(),
                request.getHospitalName(),
                request.getHospitalAddress(),
                request.getCity(),
                request.getContactNumber(),
                request.getRequestedBy().getEmail(),
                fulfillment.getBloodBank().getUser().getName(),
                fulfillment.getBloodBank().getUser().getEmail(),
                fulfillment.getBloodBank().getAddress(),
                fulfillment.getBloodBank().getCity(),
                allocationSummary,
                units,
                appointmentAt,
                fulfillment.getAdminNotes()));

        return fulfillment;
    }

    @Transactional
    public void cancel(Long fulfillmentId, String reason) {
        RequestFulfillment fulfillment = requireFulfillment(fulfillmentId);

        if (fulfillment.getStatus() == FulfillmentStatus.CANCELLED
                || fulfillment.getStatus() == FulfillmentStatus.COMPLETED
                || fulfillment.getStatus() == FulfillmentStatus.FAILED) {
            throw new IllegalStateException(
                    "This offer can no longer be cancelled.");
        }

        BloodRequest request = fulfillment.getBloodRequest();
        List<BloodRequestItem> items = request.getItems();

        if (fulfillment.getStatus() == FulfillmentStatus.CONFIRMED) {
            releaseAllocation(fulfillment, items);
        }

        fulfillment.setStatus(FulfillmentStatus.CANCELLED);
        fulfillment.setUnitsConfirmed(0);
        fulfillment.setAdminNotes(appendNote(
                fulfillment.getAdminNotes(), reason));

        fulfillmentRepository.save(fulfillment);
        refreshRequestStatus(request, items);
    }

    @Transactional
    public void shortlist(Long fulfillmentId) {
        RequestFulfillment fulfillment = requireFulfillment(fulfillmentId);

        if (fulfillment.getStatus() != FulfillmentStatus.ACCEPTED) {
            throw new IllegalStateException(
                    "Only an accepted offer can be shortlisted.");
        }

        fulfillment.setStatus(FulfillmentStatus.SHORTLISTED);
        fulfillmentRepository.save(fulfillment);
    }

    private void releaseAllocation(
            RequestFulfillment fulfillment,
            List<BloodRequestItem> items) {

        String allocation = fulfillment.getConfirmedAllocation();
        if (allocation == null || allocation.isBlank()) {
            return;
        }

        Long bankId = fulfillment.getBloodBank().getId();

        for (String part : allocation.split(",")) {
            String[] pieces = part.trim().split(":");
            if (pieces.length != 2) {
                continue;
            }

            String group = pieces[0].trim().toUpperCase(Locale.ROOT);
            int units;
            try {
                units = Integer.parseInt(pieces[1].trim());
            } catch (NumberFormatException e) {
                continue;
            }

            inventoryRepository.findByOrganizationIdAndBloodGroup(
                            bankId, group)
                    .ifPresent(inventory -> inventoryRepository
                            .releaseReservation(inventory.getId(), units));

            for (BloodRequestItem item : items) {
                if (item.getBloodGroup().equalsIgnoreCase(group)) {
                    item.setUnitsFulfilled(
                            Math.max(0, item.getUnitsFulfilled() - units));
                    break;
                }
            }
        }
    }

    private int calculateMaximumAvailable(
            List<BloodRequestItem> items,
            Long bankId) {

        int maximum = 0;

        for (BloodRequestItem item : items) {
            int remaining = item.getUnitsRemaining();
            if (remaining <= 0) {
                continue;
            }

            long available = inventoryRepository.countAvailableUnits(
                    bankId, item.getBloodGroup());

            maximum += (int) Math.min(remaining, available);
        }

        return maximum;
    }

    private void refreshRequestStatus(
            BloodRequest request,
            List<BloodRequestItem> items) {

        int required = items.stream()
                .mapToInt(BloodRequestItem::getUnitsRequired)
                .sum();
        int fulfilled = items.stream()
                .mapToInt(BloodRequestItem::getUnitsFulfilled)
                .sum();

        if (required > 0 && fulfilled >= required) {
            request.setStatus(RequestStatus.FULFILLED);
        } else if (fulfilled > 0) {
            request.setStatus(RequestStatus.PARTIALLY_FULFILLED);
        } else {
            request.setStatus(RequestStatus.MATCHING);
        }

        requestRepository.save(request);
    }

    private RequestFulfillment requireFulfillment(Long fulfillmentId) {
        return fulfillmentRepository.findDetailedById(fulfillmentId)
                .orElseThrow(() -> new IllegalStateException(
                        "Blood bank offer not found."));
    }

    private AdminFulfillmentView toView(RequestFulfillment fulfillment) {
        BloodRequest request = fulfillment.getBloodRequest();

        List<BloodGroupQuantity> requestedItems = request.getItems().stream()
                .map(item -> new BloodGroupQuantity(
                        item.getBloodGroup(),
                        item.getUnitsRequired()))
                .toList();

        if (requestedItems.isEmpty() && request.getBloodGroup() != null) {
            requestedItems = List.of(new BloodGroupQuantity(
                    request.getBloodGroup(), request.getUnitsNeeded()));
        }

        return new AdminFulfillmentView(
                fulfillment.getId(),
                request.getId(),
                request.getRequestReference(),
                request.getHospitalName(),
                request.getCity(),
                request.getContactNumber(),
                request.getUrgency() == null
                        ? RequestUrgency.NORMAL
                        : request.getUrgency(),
                request.getRequiredDate(),
                request.getRequiredTime(),
                request.getStatus(),
                fulfillment.getBloodBank().getUser().getName(),
                fulfillment.getBloodBank().getCity(),
                fulfillment.getBloodBank().getAddress(),
                fulfillment.getBloodBank().getUser().getPhone(),
                fulfillment.getBloodBank().getUser().getName(),
                fulfillment.getStatus(),
                fulfillment.getEmailStatus(),
                fulfillment.getUnitsOffered(),
                fulfillment.getUnitsConfirmed(),
                fulfillment.getAppointmentAt(),
                fulfillment.getRespondedAt(),
                fulfillment.getNotifiedAt(),
                fulfillment.getExpiresAt(),
                fulfillment.getAdminNotes(),
                fulfillment.getConfirmedAllocation(),
                requestedItems);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= 500
                ? trimmed
                : trimmed.substring(0, 500);
    }

    private String appendNote(String existing, String reason) {
        String addition = trimToNull(reason);
        if (addition == null) {
            return existing;
        }
        String combined = existing == null || existing.isBlank()
                ? addition
                : existing + " | " + addition;
        return combined.length() <= 500
                ? combined
                : combined.substring(0, 500);
    }
}
