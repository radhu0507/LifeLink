package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.BloodBankMatchFilter;
import com.donorhealth.demo_health_assistant.dto.BloodBankMatchView;
import com.donorhealth.demo_health_assistant.dto.BloodBankEmailAlert;
import com.donorhealth.demo_health_assistant.dto.BloodGroupQuantity;
import com.donorhealth.demo_health_assistant.dto.BloodRequestItemForm;
import com.donorhealth.demo_health_assistant.dto.HospitalBloodRequestForm;
import com.donorhealth.demo_health_assistant.dto.HospitalRequestSubmittedEvent;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.BloodRequestItem;
import com.donorhealth.demo_health_assistant.model.OrganizationProfile;
import com.donorhealth.demo_health_assistant.model.RequestFulfillment;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.BloodRequestRepository;
import com.donorhealth.demo_health_assistant.repository.OrganizationProfileRepository;
import com.donorhealth.demo_health_assistant.repository.RequestFulfillmentRepository;
import com.donorhealth.demo_health_assistant.security.DonorTokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Creates hospital requests, snapshots the initial match list, and queues one
 * secure response token per eligible blood bank.
 */
@Service
public class HospitalRequestService {

    private static final Set<String> VALID_GROUPS = Set.of(
            "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-");

    private final BloodRequestRepository requestRepository;
    private final RequestFulfillmentRepository fulfillmentRepository;
    private final OrganizationProfileRepository organizationRepository;
    private final BloodBankMatchingService matchingService;
    private final DonorTokenService tokenService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;
    private final long expiryHours;

    public HospitalRequestService(
            BloodRequestRepository requestRepository,
            RequestFulfillmentRepository fulfillmentRepository,
            OrganizationProfileRepository organizationRepository,
            BloodBankMatchingService matchingService,
            DonorTokenService tokenService,
            ApplicationEventPublisher eventPublisher,
            Clock clock,
            @Value("${app.bloodbank.response-expiry-hours:48}")
            long expiryHours) {
        this.requestRepository = requestRepository;
        this.fulfillmentRepository = fulfillmentRepository;
        this.organizationRepository = organizationRepository;
        this.matchingService = matchingService;
        this.tokenService = tokenService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.expiryHours = expiryHours;
    }

    @Transactional
    public BloodRequest submitHospitalRequest(
            HospitalBloodRequestForm form,
            User hospitalUser) {

        requireHospital(hospitalUser);

        OrganizationProfile hospital = organizationRepository
                .findByUserId(hospitalUser.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "Complete the hospital organisation profile first."));

        List<ItemRequest> requestedItems = validateItems(form);
        LocalDateTime requiredAt = LocalDateTime.of(
                form.getRequiredDate(), form.getRequiredTime());

        if (requiredAt.isBefore(LocalDateTime.now(clock))) {
            throw new IllegalArgumentException(
                    "The required date and time cannot be in the past.");
        }

        BloodRequest request = new BloodRequest();
        request.setRequestedBy(hospitalUser);
        request.setHospitalOrganization(hospital);
        request.setPatientName(
                form.getPatientName() == null || form.getPatientName().isBlank()
                        ? "Not specified"
                        : form.getPatientName().trim());
        request.setHospitalName(form.getHospitalName().trim());
        request.setHospitalAddress(form.getHospitalAddress().trim());
        request.setCity(form.getCity().trim());
        request.setContactNumber(form.getContactNumber().trim());
        request.setProofFilePath("hospital-request");
        request.setStatus(RequestStatus.MATCHING);
        request.setUrgency(form.getUrgency() == null
                ? RequestUrgency.NORMAL
                : form.getUrgency());
        request.setRequiredDate(form.getRequiredDate());
        request.setRequiredTime(form.getRequiredTime());

        int totalUnits = 0;
        for (ItemRequest item : requestedItems) {
            request.addItem(new BloodRequestItem(
                    request, item.bloodGroup(), item.units()));
            totalUnits += item.units();
        }

        request.setBloodGroup(requestedItems.get(0).bloodGroup());
        request.setUnitsNeeded(totalUnits);

        BloodRequest saved = requestRepository.save(request);

        List<BloodBankMatchingService.MatchedBloodBank> matches =
                matchingService.findMatches(saved);

        List<RequestFulfillment> fulfillments = new ArrayList<>();
        List<BloodBankEmailAlert> alerts = new ArrayList<>();
        LocalDateTime expiresAt = LocalDateTime.now(clock).plusHours(expiryHours);

        for (BloodBankMatchingService.MatchedBloodBank match : matches) {
            String rawToken = newUniqueToken();

            RequestFulfillment fulfillment = new RequestFulfillment();
            fulfillment.setBloodRequest(saved);
            fulfillment.setBloodBank(match.bank());
            fulfillment.setTokenHash(tokenService.hash(rawToken));
            fulfillment.setUnitsOffered(match.unitsOffered());
            fulfillment.setExpiresAt(expiresAt);

            fulfillments.add(fulfillment);

            alerts.add(new BloodBankEmailAlert(
                    null,
                    match.bank().getUser().getEmail(),
                    match.bank().getUser().getName(),
                    saved.getRequestReference(),
                    saved.getHospitalName(),
                    saved.getHospitalAddress(),
                    saved.getCity(),
                    saved.getContactNumber(),
                    hospitalUser.getEmail(),
                    saved.getUrgency(),
                    match.availability(),
                    rawToken,
                    expiresAt));
        }

        List<RequestFulfillment> stored =
                fulfillmentRepository.saveAll(fulfillments);

        for (int index = 0; index < stored.size(); index++) {
            BloodBankEmailAlert alert = alerts.get(index);
            alerts.set(index, new BloodBankEmailAlert(
                    stored.get(index).getId(),
                    alert.bankEmail(),
                    alert.bankName(),
                    alert.requestReference(),
                    alert.hospitalName(),
                    alert.hospitalAddress(),
                    alert.hospitalCity(),
                    alert.hospitalPhone(),
                    alert.hospitalEmail(),
                    alert.urgency(),
                    alert.requiredItems(),
                    alert.rawToken(),
                    alert.expiresAt()));
        }

        List<BloodGroupQuantity> submittedItems = saved.getItems().stream()
                .map(item -> new BloodGroupQuantity(
                        item.getBloodGroup(), item.getUnitsRequired()))
                .toList();
        eventPublisher.publishEvent(new HospitalRequestSubmittedEvent(
                saved.getId(),
                saved.getRequestReference(),
                saved.getHospitalName(),
                saved.getHospitalAddress(),
                saved.getCity(),
                saved.getContactNumber(),
                hospitalUser.getEmail(),
                saved.getUrgency(),
                submittedItems,
                List.copyOf(alerts)));

        return saved;
    }

    @Transactional(readOnly = true)
    public BloodRequest getHospitalRequest(Long requestId, User hospitalUser) {
        requireHospital(hospitalUser);

        return requestRepository
                .findByIdAndRequestedById(requestId, hospitalUser.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "Blood request not found for this hospital."));
    }

    @Transactional(readOnly = true)
    public List<BloodRequest> listHospitalRequests(User hospitalUser) {
        requireHospital(hospitalUser);
        return requestRepository.findByRequestedByIdOrderByCreatedAtDesc(
                hospitalUser.getId());
    }

    @Transactional(readOnly = true)
    public List<BloodBankMatchView> getMatchViews(
            BloodRequest request,
            User hospitalUser) {
        return getMatchViews(request, hospitalUser, BloodBankMatchFilter.empty());
    }

    @Transactional(readOnly = true)
    public List<BloodBankMatchView> getMatchViews(
            BloodRequest request,
            User hospitalUser,
            BloodBankMatchFilter filter) {

        requireHospital(hospitalUser);

        if (request.getRequestedBy() == null
                || !request.getRequestedBy().getId()
                        .equals(hospitalUser.getId())) {
            throw new IllegalStateException(
                    "Blood request not found for this hospital.");
        }

        Map<Long, RequestFulfillment> fulfillments = fulfillmentRepository
                .findByBloodRequestIdOrderByCreatedAtAsc(request.getId())
                .stream()
                .collect(Collectors.toMap(
                        f -> f.getBloodBank().getId(),
                        Function.identity()));

        List<BloodBankMatchView> views = matchingService.toViews(
                matchingService.findMatches(request),
                fulfillments);

        if (filter == null) {
            return views;
        }

        return views.stream()
                .filter(view -> filter.allows(view))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RequestFulfillment> getFulfillments(BloodRequest request) {
        return fulfillmentRepository
                .findByBloodRequestIdOrderByCreatedAtAsc(request.getId());
    }

    private List<ItemRequest> validateItems(HospitalBloodRequestForm form) {
        if (form.getItems() == null || form.getItems().isEmpty()) {
            throw new IllegalArgumentException(
                    "Add at least one blood group.");
        }

        if (form.getItems().size() > 8) {
            throw new IllegalArgumentException(
                    "A request can contain at most eight blood groups.");
        }

        Set<String> seen = new HashSet<>();
        List<ItemRequest> items = new ArrayList<>();

        for (BloodRequestItemForm item : form.getItems()) {
            if (item == null
                    || item.getBloodGroup() == null
                    || item.getUnitsRequired() == null) {
                throw new IllegalArgumentException(
                        "Every blood group row needs a group and quantity.");
            }

            String group = item.getBloodGroup()
                    .trim()
                    .toUpperCase(Locale.ROOT);

            if (!VALID_GROUPS.contains(group)) {
                throw new IllegalArgumentException(
                        "Invalid blood group: " + item.getBloodGroup());
            }

            if (!seen.add(group)) {
                throw new IllegalArgumentException(
                        "Blood group " + group + " appears more than once.");
            }

            int units = item.getUnitsRequired();
            if (units < 1 || units > 50) {
                throw new IllegalArgumentException(
                        "Units for " + group + " must be between 1 and 50.");
            }

            items.add(new ItemRequest(group, units));
        }

        return items;
    }

    private String newUniqueToken() {
        String token;
        do {
            token = tokenService.generateToken();
        } while (fulfillmentRepository.existsByTokenHash(
                tokenService.hash(token)));
        return token;
    }

    private void requireHospital(User user) {
        if (user == null || !"HOSPITAL".equalsIgnoreCase(user.getRole())) {
            throw new IllegalStateException(
                    "Only hospital accounts can use this workflow.");
        }
    }

    private record ItemRequest(String bloodGroup, int units) {
    }
}
