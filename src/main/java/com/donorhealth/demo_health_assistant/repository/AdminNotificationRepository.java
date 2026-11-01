package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.AdminNotification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;

public interface AdminNotificationRepository
        extends JpaRepository<AdminNotification, Long> {

    @EntityGraph(attributePaths = {
            "recipient",
            "bloodRequest",
            "fulfillment",
            "fulfillment.bloodBank",
            "fulfillment.bloodBank.user"})
    List<AdminNotification> findTop50ByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {
            "recipient",
            "bloodRequest",
            "fulfillment",
            "fulfillment.bloodBank",
            "fulfillment.bloodBank.user"})
    List<AdminNotification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId);

    long countByReadAtIsNull();

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AdminNotification n set n.readAt = :now where n.readAt is null")
    int markAllRead(LocalDateTime now);
}
