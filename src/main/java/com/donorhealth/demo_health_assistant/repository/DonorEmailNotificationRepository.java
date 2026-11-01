package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.DonorEmailNotification;
import com.donorhealth.demo_health_assistant.model.ResponseStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface DonorEmailNotificationRepository
        extends JpaRepository<DonorEmailNotification, Long> {

    Optional<DonorEmailNotification> findByTokenHash(String tokenHash);

    boolean existsByTokenHash(String tokenHash);

    boolean existsByBloodRequestId(Long bloodRequestId);

    boolean existsByBloodRequestIdAndDonorId(
            Long bloodRequestId,
            Long donorId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<DonorEmailNotification> findByBloodRequestIdAndDeliveryStatus(
            Long bloodRequestId,
            DeliveryStatus deliveryStatus);

    @Query("""
            select distinct n.bloodRequest.id
              from DonorEmailNotification n
             where n.deliveryStatus = :status
            """)
    List<Long> findDistinctBloodRequestIdsByDeliveryStatus(
            @Param("status") DeliveryStatus status);

    List<DonorEmailNotification> findByDonorIdAndResponseStatus(
            Long donorId,
            ResponseStatus responseStatus);

    List<DonorEmailNotification> findByBloodRequestId(Long bloodRequestId);

    long countByBloodRequestIdAndResponseStatus(
            Long bloodRequestId,
            ResponseStatus responseStatus);

    long countByDonorId(Long donorId);

    /**
     * Atomic conditional response update. Exactly one concurrent caller can
     * move a notification from PENDING to ACCEPTED/DECLINED, and only while it
     * has not expired. A return value of zero means the response was already
     * recorded (or the link expired) and must not be overwritten.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update DonorEmailNotification n
               set n.responseStatus = :newStatus,
                   n.respondedAt = :respondedAt
             where n.id = :id
               and n.responseStatus = :expectedStatus
               and n.expiresAt > :now
            """)
    int updateResponseIfPending(
            @Param("id") Long id,
            @Param("newStatus") ResponseStatus newStatus,
            @Param("expectedStatus") ResponseStatus expectedStatus,
            @Param("respondedAt") LocalDateTime respondedAt,
            @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update DonorEmailNotification n
               set n.responseStatus = :expiredStatus
             where n.id = :id
               and n.responseStatus = :pendingStatus
               and n.expiresAt <= :now
            """)
    int expireIfPending(
            @Param("id") Long id,
            @Param("expiredStatus") ResponseStatus expiredStatus,
            @Param("pendingStatus") ResponseStatus pendingStatus,
            @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update DonorEmailNotification n
               set n.deliveryStatus = :status,
                                   n.deliveryAttempts = n.deliveryAttempts + :attempts,
                   n.sentAt = :sentAt,
                   n.lastDeliveryError = null
             where n.id = :id
            """)
    int markDeliverySent(
            @Param("id") Long id,
            @Param("status") DeliveryStatus status,
            @Param("attempts") int attempts,
            @Param("sentAt") LocalDateTime sentAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update DonorEmailNotification n
               set n.deliveryStatus = :status,
                                   n.deliveryAttempts = n.deliveryAttempts + :attempts,
                   n.lastDeliveryError = :error
             where n.id = :id
            """)
    int markDeliveryFailed(
            @Param("id") Long id,
            @Param("status") DeliveryStatus status,
            @Param("attempts") int attempts,
            @Param("error") String error);
}
