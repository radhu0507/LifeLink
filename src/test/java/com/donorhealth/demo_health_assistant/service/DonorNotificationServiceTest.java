package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorAlertEmail;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DonorNotificationServiceTest {

    private DonorNotificationStore store;
    private EmailService emailService;
    private DonorNotificationService service;

    @BeforeEach
    void setUp() {
        store = mock(DonorNotificationStore.class);
        emailService = mock(EmailService.class);
        service = new DonorNotificationService(store, emailService);
    }

    private DonorAlertEmail alert(long notificationId, String email) {
        return new DonorAlertEmail(
                notificationId,
                email,
                "Donor " + notificationId,
                "Patient",
                "O+",
                2,
                "City Hospital",
                "Chennai",
                "URGENT",
                "BR-000001",
                "raw-token-" + notificationId,
                LocalDateTime.of(2026, 9, 3, 10, 0));
    }

    @Test
    void dispatch_sendsEveryEmailAndMarksItSent() {
        List<DonorAlertEmail> alerts =
                List.of(alert(1L, "one@example.com"), alert(2L, "two@example.com"));
        when(store.prepareBatch(10L)).thenReturn(alerts);

        int delivered = service.dispatchDonorAlerts(10L);

        assertEquals(2, delivered);
        verify(emailService).sendDonorCallEmail(alerts.get(0));
        verify(emailService).sendDonorCallEmail(alerts.get(1));
        verify(store).markSent(1L, 1);
        verify(store).markSent(2L, 1);
        verify(store, never()).markFailed(anyLong(), anyInt(), anyString());
    }

    @Test
    void dispatch_retriesTransientFailuresThenSucceeds() {
        DonorAlertEmail alert = alert(1L, "one@example.com");
        when(store.prepareBatch(10L)).thenReturn(List.of(alert));

        doThrow(new IllegalStateException("SMTP down"))
                .doNothing()
                .when(emailService).sendDonorCallEmail(alert);

        int delivered = service.dispatchDonorAlerts(10L);

        assertEquals(1, delivered);
        verify(emailService, times(2)).sendDonorCallEmail(alert);
        verify(store).markSent(1L, 2);
    }

    @Test
    void dispatch_marksEmailFailedAfterThreeAttemptsAndContinues() {
        DonorAlertEmail failing = alert(1L, "fail@example.com");
        DonorAlertEmail succeeding = alert(2L, "ok@example.com");
        when(store.prepareBatch(10L))
                .thenReturn(List.of(failing, succeeding));

        doThrow(new IllegalStateException("SMTP down"))
                .when(emailService).sendDonorCallEmail(failing);

        int delivered = service.dispatchDonorAlerts(10L);

        assertEquals(1, delivered);
        verify(emailService, times(3)).sendDonorCallEmail(failing);
        verify(store).markFailed(
                1L,
                3,
                "SMTP down");
        verify(emailService).sendDonorCallEmail(succeeding);
        verify(store).markSent(2L, 1);
    }

    @Test
    void dispatch_isolatesFailureOfOneDonorFromTheRest() {
        DonorAlertEmail failing = alert(1L, "fail@example.com");
        DonorAlertEmail succeeding = alert(2L, "ok@example.com");
        when(store.prepareBatch(10L))
                .thenReturn(List.of(failing, succeeding));

        doThrow(new IllegalStateException("bad address"))
                .when(emailService).sendDonorCallEmail(failing);

        int delivered = service.dispatchDonorAlerts(10L);

        assertEquals(1, delivered);
        verify(store).markSent(2L, 1);
        verify(store).markFailed(eq(1L), eq(3), anyString());
    }

    @Test
    void dispatch_returnsZeroWhenUniqueConstraintRaceIsDetected() {
        when(store.prepareBatch(10L))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertEquals(0, service.dispatchDonorAlerts(10L));

        verifyNoInteractions(emailService);
    }

    @Test
    void dispatch_returnsZeroWhenPreparationFails() {
        when(store.prepareBatch(10L))
                .thenThrow(new IllegalStateException("database down"));

        assertEquals(0, service.dispatchDonorAlerts(10L));

        verifyNoInteractions(emailService);
    }

    @Test
    void dispatch_returnsZeroWhenThereAreNoAlerts() {
        when(store.prepareBatch(10L)).thenReturn(List.of());

        assertEquals(0, service.dispatchDonorAlerts(10L));

        verifyNoInteractions(emailService);
    }

    @Test
    void dispatch_recordsSuccessfulEmailEvenIfStatusUpdateFails() {
        DonorAlertEmail alert = alert(1L, "one@example.com");
        when(store.prepareBatch(10L)).thenReturn(List.of(alert));
        doThrow(new IllegalStateException("db down"))
                .when(store).markSent(1L, 1);

        int delivered = service.dispatchDonorAlerts(10L);

        assertEquals(1, delivered);
        verify(emailService).sendDonorCallEmail(alert);
    }
}
