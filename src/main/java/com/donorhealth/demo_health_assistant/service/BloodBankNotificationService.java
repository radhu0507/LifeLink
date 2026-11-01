package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.BloodBankEmailAlert;
import com.donorhealth.demo_health_assistant.dto.HospitalRequestSubmittedEvent;
import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class BloodBankNotificationService {

    private static final Logger log =
            LoggerFactory.getLogger(BloodBankNotificationService.class);
    private static final int MAX_ATTEMPTS = 3;

    private final EmailService emailService;
    private final EmailDeliveryTracker tracker;
    private final Clock clock;

    public BloodBankNotificationService(
            EmailService emailService,
            EmailDeliveryTracker tracker,
            Clock clock) {
        this.emailService = emailService;
        this.tracker = tracker;
        this.clock = clock;
    }

    public void dispatch(List<BloodBankEmailAlert> alerts) {
        if (alerts == null || alerts.isEmpty()) {
            return;
        }

        for (BloodBankEmailAlert alert : alerts) {
            deliverOne(alert);
        }
    }

    public void sendHospitalMatchingResults(
            HospitalRequestSubmittedEvent event) {
        RuntimeException lastFailure = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                emailService.sendHospitalMatchingResultsEmail(event);
                return;
            } catch (RuntimeException e) {
                lastFailure = e;
            }
        }
        throw new IllegalStateException(
                "Unable to deliver hospital matching results for "
                        + event.requestReference() + " after "
                        + MAX_ATTEMPTS + " attempts.",
                lastFailure);
    }

    private void deliverOne(BloodBankEmailAlert alert) {
        if (alert == null || alert.fulfillmentId() == null) {
            return;
        }
        if (alert.bankEmail() == null || alert.bankEmail().isBlank()) {
            throw new IllegalArgumentException(
                    "A blood bank notification requires a recipient email.");
        }
        if (!tracker.claimAlert(
                alert.fulfillmentId(), LocalDateTime.now(clock))) {
            return;
        }

        boolean sent = false;
        String lastError = null;
        int extraAttempts = 0;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                emailService.sendBloodBankRequestEmail(alert);
                sent = true;
                break;
            } catch (RuntimeException e) {
                lastError = e.getMessage();
                if (attempt < MAX_ATTEMPTS) {
                    extraAttempts++;
                }
            }
        }

        tracker.recordAlertResult(
                alert.fulfillmentId(),
                sent ? DeliveryStatus.SENT : DeliveryStatus.FAILED,
                sent ? null : lastError,
                extraAttempts);

        if (sent) {
            log.info("Blood bank email sent for fulfillment {}.",
                    alert.fulfillmentId());
        } else {
            log.warn("Blood bank email failed for fulfillment {} after {} "
                            + "attempts: {}",
                    alert.fulfillmentId(), MAX_ATTEMPTS, lastError);
        }
    }
}
