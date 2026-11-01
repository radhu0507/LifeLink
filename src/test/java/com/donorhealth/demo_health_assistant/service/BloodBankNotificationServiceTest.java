package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.BloodBankEmailAlert;
import com.donorhealth.demo_health_assistant.dto.BloodGroupAvailability;
import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BloodBankNotificationServiceTest {

    @Test
    void retriesEmailFailuresAndRecordsFinalFailure() {
        EmailService emailService = mock(EmailService.class);
        EmailDeliveryTracker tracker = mock(EmailDeliveryTracker.class);
        when(tracker.claimAlert(eq(42L), any())).thenReturn(true);
        doThrow(new IllegalStateException("SMTP unavailable"))
                .when(emailService).sendBloodBankRequestEmail(any());

        BloodBankNotificationService service = new BloodBankNotificationService(
                emailService,
                tracker,
                Clock.fixed(Instant.parse("2026-11-01T10:00:00Z"),
                        ZoneOffset.UTC));

        service.dispatch(List.of(alert()));

        verify(emailService, times(3)).sendBloodBankRequestEmail(any());
        verify(tracker).recordAlertResult(
                42L, DeliveryStatus.FAILED, "SMTP unavailable", 2);
    }

    @Test
    void duplicateDispatchDoesNotResendClaimedAlert() {
        EmailService emailService = mock(EmailService.class);
        EmailDeliveryTracker tracker = mock(EmailDeliveryTracker.class);
        when(tracker.claimAlert(eq(42L), any())).thenReturn(false);

        BloodBankNotificationService service = new BloodBankNotificationService(
                emailService,
                tracker,
                Clock.systemUTC());

        service.dispatch(List.of(alert()));

        verifyNoInteractions(emailService);
        verify(tracker, never()).recordAlertResult(
                anyLong(), any(), any(), anyInt());
    }

    private BloodBankEmailAlert alert() {
        return new BloodBankEmailAlert(
                42L,
                "bank@example.test",
                "Central Blood Bank",
                "HR-000042",
                "City Hospital",
                "1 Main Road",
                "Chennai",
                "+910000000000",
                "hospital@example.test",
                RequestUrgency.URGENT,
                List.of(new BloodGroupAvailability("O+", 2, 2)),
                "one-time-token",
                LocalDateTime.of(2026, 11, 3, 10, 0));
    }
}
