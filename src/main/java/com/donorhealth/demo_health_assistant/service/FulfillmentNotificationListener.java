package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.config.AsyncConfig;
import com.donorhealth.demo_health_assistant.dto.FulfillmentConfirmedEvent;
import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class FulfillmentNotificationListener {

    private static final Logger log =
            LoggerFactory.getLogger(FulfillmentNotificationListener.class);
    private static final int MAX_ATTEMPTS = 3;

    private final EmailService emailService;
    private final EmailDeliveryTracker tracker;

    public FulfillmentNotificationListener(
            EmailService emailService,
            EmailDeliveryTracker tracker) {
        this.emailService = emailService;
        this.tracker = tracker;
    }

    @Async(AsyncConfig.BLOOD_BANK_NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onFulfillmentConfirmed(FulfillmentConfirmedEvent event) {
        sendBloodBankConfirmation(event);
        retryHospitalConfirmation(event);
    }

    private void sendBloodBankConfirmation(FulfillmentConfirmedEvent event) {
        if (!tracker.claimConfirmation(event.fulfillmentId())) {
            return;
        }

        DeliveryStatus result = DeliveryStatus.FAILED;
        String lastError = null;
        int attempts = 0;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            attempts = attempt;
            try {
                emailService.sendBloodBankConfirmationEmail(event);
                result = DeliveryStatus.SENT;
                break;
            } catch (RuntimeException e) {
                lastError = e.getMessage();
            }
        }

        tracker.recordConfirmationResult(
                event.fulfillmentId(), result, lastError, attempts);
        if (result == DeliveryStatus.FAILED) {
            log.warn("Blood bank confirmation email failed for {} after {} "
                            + "attempts: {}",
                    event.requestReference(), MAX_ATTEMPTS, lastError);
        }
    }

    private void retryHospitalConfirmation(FulfillmentConfirmedEvent event) {
        if (event.hospitalEmail() == null || event.hospitalEmail().isBlank()) {
            return;
        }
        String lastError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                emailService.sendHospitalFulfillmentEmail(event);
                return;
            } catch (RuntimeException e) {
                lastError = e.getMessage();
            }
        }
        log.warn("Hospital confirmation email failed for {} after {} "
                        + "attempts: {}",
                event.requestReference(), MAX_ATTEMPTS, lastError);
    }
}
