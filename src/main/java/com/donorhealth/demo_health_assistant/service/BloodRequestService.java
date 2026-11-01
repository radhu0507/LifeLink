
package com.donorhealth.demo_health_assistant.service;


import com.donorhealth.demo_health_assistant.dto.BloodRequestDto;

import com.donorhealth.demo_health_assistant.dto.DonorMatch;




import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.event.BloodRequestApprovedEvent;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.BloodRequestRepository;
import com.donorhealth.demo_health_assistant.repository.UserLookupRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class BloodRequestService {

    private static final int MAX_REMARKS_LENGTH = 500;

    private final BloodRequestRepository bloodRequestRepository;
    private final UserLookupRepository userLookupRepository;
    private final ProofStorageService proofStorageService;
    private final DonorMatchingService donorMatchingService;
    private final ApplicationEventPublisher eventPublisher;

    public BloodRequestService(
            BloodRequestRepository bloodRequestRepository,
            UserLookupRepository userLookupRepository,
            ProofStorageService proofStorageService,
            DonorMatchingService donorMatchingService,
            ApplicationEventPublisher eventPublisher) {

        this.bloodRequestRepository = bloodRequestRepository;
        this.userLookupRepository = userLookupRepository;
        this.proofStorageService = proofStorageService;
        this.donorMatchingService = donorMatchingService;
        this.eventPublisher = eventPublisher;
    }

    public record ProofFile(
            Resource resource,
            String contentType,
            String fileName) {
    }

    @Transactional(readOnly = true)
    public User resolveUser(String loginName) {

        if (loginName == null || loginName.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in to continue.");
        }

        return userLookupRepository.findByEmailIgnoreCase(loginName)
                .or(() -> userLookupRepository.findByPhone(loginName))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Account not found. Please log in again."));
    }

    @Transactional
    public BloodRequest createRequest(
            BloodRequestDto dto,
            User requester) {

        String storedName =
                proofStorageService.store(dto.getPrescriptionProof());

        try {
            BloodRequest request = new BloodRequest();

            request.setPatientName(dto.getPatientName().trim());
            request.setBloodGroup(dto.getBloodGroup());
            request.setUnitsNeeded(dto.getUnitsNeeded());
            request.setHospitalName(dto.getHospitalName().trim());
            request.setHospitalAddress(dto.getHospitalAddress().trim());
            request.setCity(dto.getCity().trim());
            request.setContactNumber(dto.getContactNumber().trim());
            request.setProofFilePath(storedName);
            request.setStatus(RequestStatus.PENDING);
            request.setRequestedBy(requester);

            return bloodRequestRepository.saveAndFlush(request);

        } catch (RuntimeException e) {
            proofStorageService.delete(storedName);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<BloodRequest> getRequestsByStatus(
            RequestStatus status) {

        return bloodRequestRepository
                .findByStatusOrderByCreatedAtDesc(status);
    }

    @Transactional(readOnly = true)
    public List<BloodRequest> getApprovedRequests() {

        return bloodRequestRepository
                .findByStatusOrderByCreatedAtDesc(
                        RequestStatus.APPROVED);
    }

    @Transactional(readOnly = true)
    public List<BloodRequest> getRequestsForUser(User user) {

        return bloodRequestRepository
                .findByRequestedByOrderByCreatedAtDesc(user);
    }

    @Transactional
    public BloodRequest approve(Long id) {

        BloodRequest request = findOrThrow(id);
        requirePending(request);

        request.setStatus(RequestStatus.APPROVED);
        request.setAdminRemarks(null);

        BloodRequest saved = bloodRequestRepository.save(request);

        // The listener uses @TransactionalEventListener(AFTER_COMMIT), so the
        // dispatch happens only if this approval transaction really commits.
        // requirePending() above also guarantees this transition fires once.
        eventPublisher.publishEvent(
                new BloodRequestApprovedEvent(saved.getId()));

        return saved;
    }

    @Transactional
    public BloodRequest reject(Long id, String remarks) {

        BloodRequest request = findOrThrow(id);
        requirePending(request);

        request.setStatus(RequestStatus.REJECTED);
        request.setAdminRemarks(cleanRemarks(remarks));

        return bloodRequestRepository.save(request);
    }

    /**
     * Returns matching donors only when the request has been approved.
     */
    @Transactional(readOnly = true)
    public List<DonorMatch> getMatchesForApprovedRequest(Long id) {

        BloodRequest request = findOrThrow(id);

        if (request.getStatus() != RequestStatus.APPROVED) {
            throw new IllegalStateException(
                    "Matches are available only for approved requests.");
        }

        return donorMatchingService
                .findEligibleDonorsForApprovedRequest(request);
    }

    @Transactional(readOnly = true)
    public ProofFile loadProof(Long id) {

        BloodRequest request = findOrThrow(id);
        String storedName = request.getProofFilePath();

        try {
            Resource resource = proofStorageService.load(storedName);
            String contentType =
                    proofStorageService.contentTypeFor(storedName);

            String extension =
                    storedName.substring(storedName.lastIndexOf('.'));

            return new ProofFile(
                    resource,
                    contentType,
                    "blood-request-" + id + extension);

        } catch (ProofStorageException e) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "The proof file could not be found.");
        }
    }

    private BloodRequest findOrThrow(Long id) {

        return bloodRequestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Blood request not found."));
    }

    private void requirePending(BloodRequest request) {

        if (request.getStatus() != RequestStatus.PENDING) {
            throw new IllegalStateException(
                    "Request #" + request.getId()
                            + " has already been "
                            + request.getStatus().name().toLowerCase()
                            + ".");
        }
    }

    private String cleanRemarks(String remarks) {

        if (remarks == null) {
            return null;
        }

        String trimmed = remarks.trim();

        if (trimmed.isEmpty()) {
            return null;
        }

        return trimmed.length() > MAX_REMARKS_LENGTH
                ? trimmed.substring(0, MAX_REMARKS_LENGTH)
                : trimmed;
    }
}
