package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.event.BloodRequestApprovedEvent;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.repository.BloodRequestRepository;
import com.donorhealth.demo_health_assistant.repository.UserLookupRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BloodRequestApprovalEventTest {

    private BloodRequestRepository bloodRequestRepository;
    private ApplicationEventPublisher eventPublisher;
    private BloodRequestService service;

    @BeforeEach
    void setUp() {
        bloodRequestRepository = mock(BloodRequestRepository.class);
        eventPublisher = mock(ApplicationEventPublisher.class);

        service = new BloodRequestService(
                bloodRequestRepository,
                mock(UserLookupRepository.class),
                mock(ProofStorageService.class),
                mock(DonorMatchingService.class),
                eventPublisher);
    }

    private BloodRequest request(RequestStatus status) {
        BloodRequest request = new BloodRequest();
        request.setId(42L);
        request.setPatientName("Patient");
        request.setBloodGroup("O+");
        request.setUnitsNeeded(2);
        request.setHospitalName("City Hospital");
        request.setHospitalAddress("Main Road");
        request.setCity("Chennai");
        request.setContactNumber("9876543210");
        request.setProofFilePath("proof.pdf");
        request.setStatus(status);
        return request;
    }

    @Test
    void approve_publishesEventAfterSavingApprovedRequest() {
        BloodRequest request = request(RequestStatus.PENDING);
        when(bloodRequestRepository.findById(42L))
                .thenReturn(Optional.of(request));
        when(bloodRequestRepository.save(request)).thenReturn(request);

        BloodRequest approved = service.approve(42L);

        assertEquals(RequestStatus.APPROVED, approved.getStatus());
        verify(eventPublisher).publishEvent(
                new BloodRequestApprovedEvent(42L));
    }

    @Test
    void approve_publishesExactlyOneEvent() {
        BloodRequest request = request(RequestStatus.PENDING);
        when(bloodRequestRepository.findById(42L))
                .thenReturn(Optional.of(request));
        when(bloodRequestRepository.save(request)).thenReturn(request);

        service.approve(42L);

        verify(eventPublisher, times(1))
                .publishEvent(any(BloodRequestApprovedEvent.class));
    }

    @Test
    void approve_rejectsAlreadyApprovedRequestWithoutPublishingAgain() {
        BloodRequest request = request(RequestStatus.APPROVED);
        when(bloodRequestRepository.findById(42L))
                .thenReturn(Optional.of(request));

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalStateException.class,
                () -> service.approve(42L));

        verifyNoInteractions(eventPublisher);
        verify(bloodRequestRepository, never()).save(any());
    }

    @Test
    void reject_doesNotPublishApprovalEvent() {
        BloodRequest request = request(RequestStatus.PENDING);
        when(bloodRequestRepository.findById(42L))
                .thenReturn(Optional.of(request));
        when(bloodRequestRepository.save(request)).thenReturn(request);

        service.reject(42L, "Not enough proof");

        verifyNoInteractions(eventPublisher);
    }
}
