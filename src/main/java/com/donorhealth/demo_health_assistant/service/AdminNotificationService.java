package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.BloodBankResponseEvent;
import com.donorhealth.demo_health_assistant.model.AdminNotification;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.RequestFulfillment;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.AdminNotificationRepository;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Persists in-app admin alerts. One row per admin keeps the dashboard usable
 * when multiple administrators share the verification queue.
 */
@Service
public class AdminNotificationService {

    private final AdminNotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final Clock clock;
    private final ApplicationEventPublisher eventPublisher;

    public AdminNotificationService(
            AdminNotificationRepository notificationRepository,
            UserRepository userRepository,
            Clock clock,
            ApplicationEventPublisher eventPublisher) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.clock = clock;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void notifyAdmins(
            BloodRequest request,
            RequestFulfillment fulfillment,
            String title,
            String message) {

        List<User> admins = userRepository.findByRole("ADMIN");
        List<AdminNotification> notifications = new ArrayList<>();

        if (admins.isEmpty()) {
            notifications.add(build(
                    null, request, fulfillment, title, message));
        } else {
            for (User admin : admins) {
                notifications.add(build(
                        admin, request, fulfillment, title, message));
            }
        }

        notificationRepository.saveAll(notifications);
        eventPublisher.publishEvent(new BloodBankResponseEvent(
                admins.stream()
                        .map(User::getEmail)
                        .filter(email -> email != null && !email.isBlank())
                        .toList(),
                request.getRequestReference(),
                request.getHospitalName(),
                request.getRequestedBy().getEmail(),
                fulfillment.getBloodBank().getUser().getName(),
                fulfillment.getStatus().name(),
                fulfillment.getUnitsOffered()));
    }

    @Transactional(readOnly = true)
    public List<AdminNotification> listRecent() {
        return notificationRepository.findTop50ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public long unreadCount() {
        return notificationRepository.countByReadAtIsNull();
    }

    @Transactional
    public void markAllRead() {
        notificationRepository.markAllRead(LocalDateTime.now(clock));
    }

    private AdminNotification build(
            User recipient,
            BloodRequest request,
            RequestFulfillment fulfillment,
            String title,
            String message) {

        AdminNotification notification = new AdminNotification();
        notification.setRecipient(recipient);
        notification.setBloodRequest(request);
        notification.setFulfillment(fulfillment);
        notification.setTitle(title);
        notification.setMessage(message);
        return notification;
    }
}
