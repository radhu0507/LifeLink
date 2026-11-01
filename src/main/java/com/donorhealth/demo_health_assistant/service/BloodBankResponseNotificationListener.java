package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.config.AsyncConfig;
import com.donorhealth.demo_health_assistant.dto.BloodBankResponseEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class BloodBankResponseNotificationListener {

    private static final Logger log =
            LoggerFactory.getLogger(BloodBankResponseNotificationListener.class);
    private static final int MAX_ATTEMPTS = 3;

    private final EmailService emailService;

    public BloodBankResponseNotificationListener(EmailService emailService) {
        this.emailService = emailService;
    }

    @Async(AsyncConfig.BLOOD_BANK_NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBloodBankResponse(BloodBankResponseEvent event) {
        retry(() -> emailService.sendAdminBloodBankResponseEmail(event),
                "admin", event.requestReference());
        retry(() -> emailService.sendHospitalBloodBankProgressEmail(event),
                "hospital", event.requestReference());
    }

    private void retry(Runnable delivery, String recipient, String reference) {
        String lastError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                delivery.run();
                return;
            } catch (RuntimeException e) {
                lastError = e.getMessage();
            }
        }
        log.warn("{} response email failed for {} after {} attempts: {}",
                recipient, reference, MAX_ATTEMPTS, lastError);
    }
}
