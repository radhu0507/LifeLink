package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.repository.RequestFulfillmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class EmailDeliveryTracker {

    private final RequestFulfillmentRepository repository;

    public EmailDeliveryTracker(RequestFulfillmentRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean claimAlert(Long fulfillmentId, LocalDateTime now) {
        return repository.claimEmail(fulfillmentId, now) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAlertResult(
            Long fulfillmentId,
            DeliveryStatus status,
            String error,
            int extraAttempts) {
        repository.recordEmailResult(
                fulfillmentId, status, truncate(error), extraAttempts);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean claimConfirmation(Long fulfillmentId) {
        return repository.claimConfirmationEmail(fulfillmentId) == 1;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordConfirmationResult(
            Long fulfillmentId,
            DeliveryStatus status,
            String error,
            int attempts) {
        repository.recordConfirmationEmailResult(
                fulfillmentId, status, truncate(error), attempts);
    }

    private String truncate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.length() <= 500 ? value : value.substring(0, 500);
    }
}
