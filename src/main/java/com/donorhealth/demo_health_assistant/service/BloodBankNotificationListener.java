package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.config.AsyncConfig;
import com.donorhealth.demo_health_assistant.dto.HospitalRequestSubmittedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class BloodBankNotificationListener {

    private static final Logger log =
            LoggerFactory.getLogger(BloodBankNotificationListener.class);

    private final BloodBankNotificationService notificationService;

    public BloodBankNotificationListener(
            BloodBankNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Async(AsyncConfig.BLOOD_BANK_NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onHospitalRequestSubmitted(
            HospitalRequestSubmittedEvent event) {
        try {
            notificationService.dispatch(event.alerts());
        } catch (RuntimeException e) {
            log.error("Blood bank request emails could not be dispatched for {}.",
                    event.requestReference(), e);
        }
        try {
            notificationService.sendHospitalMatchingResults(event);
        } catch (RuntimeException e) {
            log.warn("Hospital matching-results email failed for {}: {}",
                    event.requestReference(), e.getMessage());
        }
    }
}
