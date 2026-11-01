package com.donorhealth.demo_health_assistant.event;

import com.donorhealth.demo_health_assistant.config.AsyncConfig;
import com.donorhealth.demo_health_assistant.service.DonorNotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Runs only after the approval transaction commits, and on a dedicated async
 * executor so the admin request is never blocked by SMTP latency.
 */
@Component
public class BloodRequestApprovedListener {

    private static final Logger log =
            LoggerFactory.getLogger(BloodRequestApprovedListener.class);

    private final DonorNotificationService donorNotificationService;

    public BloodRequestApprovedListener(
            DonorNotificationService donorNotificationService) {
        this.donorNotificationService = donorNotificationService;
    }

    @Async(AsyncConfig.DONOR_NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = false)
    public void onBloodRequestApproved(
            BloodRequestApprovedEvent event) {

        try {
            donorNotificationService.dispatchDonorAlerts(
                    event.bloodRequestId());

        } catch (RuntimeException e) {
            log.error(
                    "Unhandled donor dispatch error for request {}.",
                    event.bloodRequestId(),
                    e);
        }
    }
}
