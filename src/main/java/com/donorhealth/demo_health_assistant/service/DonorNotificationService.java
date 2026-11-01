package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorAlertEmail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Orchestrates the donor alert workflow: persist first, deliver second.
 *
 * <p>This method is invoked asynchronously by the after-commit approval
 * listener. Email failures are isolated per donor, retried a few times, and
 * finally recorded as FAILED on the notification row.</p>
 */
@Service
public class DonorNotificationService {

    private static final Logger log =
            LoggerFactory.getLogger(DonorNotificationService.class);

    private static final int MAX_DELIVERY_ATTEMPTS = 3;

    private final DonorNotificationStore store;
    private final EmailService emailService;

    public DonorNotificationService(
            DonorNotificationStore store,
            EmailService emailService) {

        this.store = store;
        this.emailService = emailService;
    }

    /**
     * @return the number of alerts delivered successfully
     */
    public int dispatchDonorAlerts(Long bloodRequestId) {

        List<DonorAlertEmail> alerts;

        try {
            alerts = store.prepareBatch(bloodRequestId);

        } catch (DataIntegrityViolationException e) {
            // A concurrent dispatch won the unique-constraint race. There is
            // nothing to do: the other dispatch now owns this request.
            log.info(
                    "Duplicate donor dispatch prevented for request {}.",
                    bloodRequestId);
            return 0;

        } catch (RuntimeException e) {
            log.error(
                    "Unable to prepare donor notifications for request {}.",
                    bloodRequestId,
                    e);
            return 0;
        }

        if (alerts.isEmpty()) {
            return 0;
        }

        int delivered = 0;

        for (DonorAlertEmail alert : alerts) {
            if (deliverWithRetry(alert)) {
                delivered++;
            }
        }

        log.info(
                "Donor dispatch for request {} finished: {}/{} emails sent.",
                bloodRequestId,
                delivered,
                alerts.size());

        return delivered;
    }

    @Scheduled(fixedDelayString =
            "${app.donor-notification.retry-interval-ms:60000}")
    public void retryFailedDonorAlerts() {
        for (Long bloodRequestId : store.findRequestsWithFailedNotifications()) {
            dispatchDonorAlerts(bloodRequestId);
        }
    }

    private boolean deliverWithRetry(DonorAlertEmail alert) {

        RuntimeException lastFailure = null;

        for (int attempt = 1; attempt <= MAX_DELIVERY_ATTEMPTS; attempt++) {
            try {
                emailService.sendDonorCallEmail(alert);

                markSentSafely(alert.notificationId(), attempt);
                return true;

            } catch (RuntimeException e) {
                lastFailure = e;
                log.warn(
                        "Donor email attempt {}/{} failed for notification {}.",
                        attempt,
                        MAX_DELIVERY_ATTEMPTS,
                        alert.notificationId());
            }
        }

        markFailedSafely(
                alert.notificationId(),
                MAX_DELIVERY_ATTEMPTS,
                lastFailure == null ? "Unknown mail error" : lastFailure.getMessage());

        return false;
    }

    private void markSentSafely(Long notificationId, int attempts) {
        try {
            store.markSent(notificationId, attempts);
        } catch (RuntimeException e) {
            log.error(
                    "Email was sent but delivery status could not be updated "
                            + "for notification {}.",
                    notificationId,
                    e);
        }
    }

    private void markFailedSafely(
            Long notificationId,
            int attempts,
            String error) {

        try {
            store.markFailed(notificationId, attempts, error);
        } catch (RuntimeException e) {
            log.error(
                    "Could not record failed delivery for notification {}.",
                    notificationId,
                    e);
        }
    }
}
