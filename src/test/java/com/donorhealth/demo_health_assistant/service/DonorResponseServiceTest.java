package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.DonorEmailNotification;
import com.donorhealth.demo_health_assistant.model.ResponseStatus;
import com.donorhealth.demo_health_assistant.repository.DonorEmailNotificationRepository;
import com.donorhealth.demo_health_assistant.security.DonorTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DonorResponseServiceTest {

    private static final String RAW_TOKEN = "raw-secret-token";

    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-09-01T10:00:00Z"),
            ZoneOffset.UTC);

    private static final LocalDateTime NOW =
            LocalDateTime.of(2026, 9, 1, 10, 0);

    private DonorEmailNotificationRepository repository;
    private DonorTokenService tokenService;
    private DonorResponseService service;

    @BeforeEach
    void setUp() {
        repository = mock(DonorEmailNotificationRepository.class);
        tokenService = new DonorTokenService();
        service = new DonorResponseService(repository, tokenService, CLOCK);
    }

    private BloodRequest request() {
        BloodRequest request = new BloodRequest();
        request.setId(7L);
        request.setPatientName("Patient");
        request.setBloodGroup("O+");
        request.setUnitsNeeded(2);
        request.setHospitalName("City Hospital");
        request.setHospitalAddress("Main Road");
        request.setCity("Chennai");
        request.setContactNumber("9876543210");
        request.setProofFilePath("proof.pdf");
        return request;
    }

    private DonorEmailNotification notification(
            ResponseStatus status,
            LocalDateTime expiresAt) {

        DonorEmailNotification notification = new DonorEmailNotification();
        notification.setId(11L);
        notification.setBloodRequest(request());
        notification.setTokenHash(tokenService.hash(RAW_TOKEN));
        notification.setResponseStatus(status);
        notification.setExpiresAt(expiresAt);
        return notification;
    }

    private void found(DonorEmailNotification notification) {
        when(repository.findByTokenHash(tokenService.hash(RAW_TOKEN)))
                .thenReturn(Optional.of(notification));
    }

    // --- Preview (GET) ---

    @Test
    void preview_pendingToken_requiresExplicitConfirmation() {
        found(notification(ResponseStatus.PENDING, NOW.plusHours(48)));

        DonorResponseResult result = service.preview(RAW_TOKEN, "YES");

        assertEquals(
                DonorResponseResult.State.PENDING_CONFIRMATION,
                result.state());
        assertTrue(result.isConfirmationRequired());
        assertEquals("BR-000007", result.requestReference());
        assertEquals("O+", result.bloodGroup());
        assertEquals(2, result.unitsNeeded());
        verify(repository, never()).updateResponseIfPending(
                anyLong(), any(), any(), any(), any());
    }

    @Test
    void preview_neverWritesAResponse() {
        found(notification(ResponseStatus.PENDING, NOW.plusHours(48)));

        service.preview(RAW_TOKEN, "NO");

        verify(repository, never()).updateResponseIfPending(
                anyLong(), any(), any(), any(), any());
        verify(repository, never()).expireIfPending(
                anyLong(), any(), any(), any());
    }

    @Test
    void preview_expiredToken_marksItExpired() {
        found(notification(ResponseStatus.PENDING, NOW.minusSeconds(1)));
        when(repository.findById(11L))
                .thenReturn(Optional.of(notification(
                        ResponseStatus.EXPIRED, NOW.minusSeconds(1))));

        DonorResponseResult result = service.preview(RAW_TOKEN, "YES");

        assertEquals(DonorResponseResult.State.EXPIRED, result.state());
        verify(repository).expireIfPending(
                11L,
                ResponseStatus.EXPIRED,
                ResponseStatus.PENDING,
                NOW);
    }

    @Test
    void preview_alreadyAccepted_returnsAlreadyRespondedWithoutOverwrite() {
        found(notification(ResponseStatus.ACCEPTED, NOW.plusHours(48)));

        DonorResponseResult result = service.preview(RAW_TOKEN, "NO");

        assertEquals(
                DonorResponseResult.State.ALREADY_RESPONDED,
                result.state());
        assertEquals(ResponseStatus.ACCEPTED, result.existingStatus());
        verify(repository, never()).updateResponseIfPending(
                anyLong(), any(), any(), any(), any());
    }

    @Test
    void preview_acceptedButExpired_stillReportsAlreadyResponded() {
        DonorEmailNotification accepted =
                notification(ResponseStatus.ACCEPTED, NOW.minusHours(1));
        found(accepted);

        DonorResponseResult result = service.preview(RAW_TOKEN, "YES");

        assertEquals(
                DonorResponseResult.State.ALREADY_RESPONDED,
                result.state());
        assertEquals(ResponseStatus.ACCEPTED, result.existingStatus());
        verify(repository, never()).expireIfPending(
                anyLong(), any(), any(), any());
    }

    @Test
    void preview_alreadyDeclined_returnsAlreadyResponded() {
        found(notification(ResponseStatus.DECLINED, NOW.plusHours(48)));

        DonorResponseResult result = service.preview(RAW_TOKEN, "YES");

        assertEquals(
                DonorResponseResult.State.ALREADY_RESPONDED,
                result.state());
        assertEquals(ResponseStatus.DECLINED, result.existingStatus());
    }

    // --- Invalid input ---

    @Test
    void preview_unknownToken_returnsInvalidWithoutWritingAnything() {
        when(repository.findByTokenHash(anyString()))
                .thenReturn(Optional.empty());

        DonorResponseResult result = service.preview("not-a-token", "YES");

        assertEquals(DonorResponseResult.State.INVALID, result.state());
        verify(repository).findByTokenHash(tokenService.hash("not-a-token"));
        verify(repository, never()).updateResponseIfPending(
                anyLong(), any(), any(), any(), any());
        verify(repository, never()).expireIfPending(
                anyLong(), any(), any(), any());
    }

    @Test
    void preview_nullToken_returnsInvalid() {
        assertEquals(
                DonorResponseResult.State.INVALID,
                service.preview(null, "YES").state());
        verifyNoInteractions(repository);
    }

    @Test
    void preview_invalidAction_returnsInvalid() {
        assertEquals(
                DonorResponseResult.State.INVALID,
                service.preview(RAW_TOKEN, "MAYBE").state());
        assertEquals(
                DonorResponseResult.State.INVALID,
                service.preview(RAW_TOKEN, null).state());
        verifyNoInteractions(repository);
    }

    // --- Respond (POST) ---

    @Test
    void respond_yes_recordsAcceptedWithAtomicConditionalUpdate() {
        DonorEmailNotification pending =
                notification(ResponseStatus.PENDING, NOW.plusHours(48));
        found(pending);
        when(repository.updateResponseIfPending(
                11L,
                ResponseStatus.ACCEPTED,
                ResponseStatus.PENDING,
                NOW,
                NOW)).thenReturn(1);
        when(repository.findById(11L))
                .thenReturn(Optional.of(notification(
                        ResponseStatus.ACCEPTED, NOW.plusHours(48))));

        DonorResponseResult result = service.respond(RAW_TOKEN, "YES");

        assertEquals(DonorResponseResult.State.ACCEPTED, result.state());
        assertEquals(ResponseStatus.ACCEPTED, result.existingStatus());
    }

    @Test
    void respond_no_recordsDeclined() {
        DonorEmailNotification pending =
                notification(ResponseStatus.PENDING, NOW.plusHours(48));
        found(pending);
        when(repository.updateResponseIfPending(
                11L,
                ResponseStatus.DECLINED,
                ResponseStatus.PENDING,
                NOW,
                NOW)).thenReturn(1);
        when(repository.findById(11L))
                .thenReturn(Optional.of(notification(
                        ResponseStatus.DECLINED, NOW.plusHours(48))));

        DonorResponseResult result = service.respond(RAW_TOKEN, "NO");

        assertEquals(DonorResponseResult.State.DECLINED, result.state());
        assertEquals(ResponseStatus.DECLINED, result.existingStatus());
    }

    @Test
    void respond_isCaseInsensitiveAndTrimsAction() {
        found(notification(ResponseStatus.PENDING, NOW.plusHours(48)));
        when(repository.updateResponseIfPending(
                eq(11L),
                eq(ResponseStatus.ACCEPTED),
                eq(ResponseStatus.PENDING),
                eq(NOW),
                eq(NOW))).thenReturn(1);
        when(repository.findById(11L))
                .thenReturn(Optional.of(notification(
                        ResponseStatus.ACCEPTED, NOW.plusHours(48))));

        DonorResponseResult result = service.respond(RAW_TOKEN, "  yes  ");

        assertEquals(DonorResponseResult.State.ACCEPTED, result.state());
    }

    @Test
    void respond_usesTokenHashForLookupAndNeverRawToken() {
        found(notification(ResponseStatus.PENDING, NOW.plusHours(48)));
        when(repository.updateResponseIfPending(
                anyLong(), any(), any(), any(), any())).thenReturn(0);
        when(repository.findById(11L))
                .thenReturn(Optional.of(notification(
                        ResponseStatus.ACCEPTED, NOW.plusHours(48))));

        service.respond(RAW_TOKEN, "YES");

        verify(repository).findByTokenHash(tokenService.hash(RAW_TOKEN));
        verify(repository, never()).findByTokenHash(RAW_TOKEN);
    }

    @Test
    void respond_doesNotOverwriteAnExistingAcceptedResponse() {
        found(notification(ResponseStatus.PENDING, NOW.plusHours(48)));
        when(repository.updateResponseIfPending(
                anyLong(), any(), any(), any(), any())).thenReturn(0);
        when(repository.findById(11L))
                .thenReturn(Optional.of(notification(
                        ResponseStatus.ACCEPTED, NOW.plusHours(48))));

        DonorResponseResult result = service.respond(RAW_TOKEN, "NO");

        assertEquals(
                DonorResponseResult.State.ALREADY_RESPONDED,
                result.state());
        assertEquals(ResponseStatus.ACCEPTED, result.existingStatus());
    }

    @Test
    void respond_declinedButExpired_stillReportsAlreadyResponded() {
        DonorEmailNotification declined =
                notification(ResponseStatus.DECLINED, NOW.minusHours(1));
        found(declined);

        DonorResponseResult result = service.respond(RAW_TOKEN, "YES");

        assertEquals(
                DonorResponseResult.State.ALREADY_RESPONDED,
                result.state());
        assertEquals(ResponseStatus.DECLINED, result.existingStatus());
        verify(repository, never()).updateResponseIfPending(
                anyLong(), any(), any(), any(), any());
        verify(repository, never()).expireIfPending(
                anyLong(), any(), any(), any());
    }

    @Test
    void respond_doesNotOverwriteAnExistingDeclinedResponse() {
        found(notification(ResponseStatus.PENDING, NOW.plusHours(48)));
        when(repository.updateResponseIfPending(
                anyLong(), any(), any(), any(), any())).thenReturn(0);
        when(repository.findById(11L))
                .thenReturn(Optional.of(notification(
                        ResponseStatus.DECLINED, NOW.plusHours(48))));

        DonorResponseResult result = service.respond(RAW_TOKEN, "YES");

        assertEquals(
                DonorResponseResult.State.ALREADY_RESPONDED,
                result.state());
        assertEquals(ResponseStatus.DECLINED, result.existingStatus());
    }

    @Test
    void respond_expiredToken_returnsExpiredWithoutUpdatingResponse() {
        found(notification(ResponseStatus.PENDING, NOW.minusMinutes(1)));
        when(repository.findById(11L))
                .thenReturn(Optional.of(notification(
                        ResponseStatus.EXPIRED, NOW.minusMinutes(1))));

        DonorResponseResult result = service.respond(RAW_TOKEN, "YES");

        assertEquals(DonorResponseResult.State.EXPIRED, result.state());
        verify(repository, never()).updateResponseIfPending(
                anyLong(), any(), any(), any(), any());
        verify(repository).expireIfPending(
                11L,
                ResponseStatus.EXPIRED,
                ResponseStatus.PENDING,
                NOW);
    }

    @Test
    void respond_missingNotification_returnsInvalid() {
        when(repository.findByTokenHash(anyString()))
                .thenReturn(Optional.empty());

        assertEquals(
                DonorResponseResult.State.INVALID,
                service.respond(RAW_TOKEN, "YES").state());
    }

    @Test
    void respond_invalidAction_returnsInvalidWithoutRepositoryLookup() {
        assertEquals(
                DonorResponseResult.State.INVALID,
                service.respond(RAW_TOKEN, "MAYBE").state());
        verifyNoInteractions(repository);
    }

    @Test
    void respond_raceThatLeavesRowPending_endsAsExpired() {
        DonorEmailNotification pending =
                notification(ResponseStatus.PENDING, NOW.plusHours(48));
        found(pending);
        when(repository.updateResponseIfPending(
                anyLong(), any(), any(), any(), any())).thenReturn(0);
        when(repository.findById(11L)).thenReturn(Optional.of(pending));

        DonorResponseResult result = service.respond(RAW_TOKEN, "YES");

        assertEquals(DonorResponseResult.State.EXPIRED, result.state());
        verify(repository).expireIfPending(
                11L,
                ResponseStatus.EXPIRED,
                ResponseStatus.PENDING,
                NOW);
    }
}
