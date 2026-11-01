package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.RequestFulfillment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RequestFulfillmentRepository
        extends JpaRepository<RequestFulfillment, Long> {

    @EntityGraph(attributePaths = {
            "bloodRequest",
            "bloodRequest.requestedBy",
            "bloodBank",
            "bloodBank.user"})
    Optional<RequestFulfillment> findByTokenHash(String tokenHash);

    @EntityGraph(attributePaths = {
            "bloodRequest",
            "bloodRequest.requestedBy",
            "bloodBank",
            "bloodBank.user"})
    Optional<RequestFulfillment> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"bloodRequest", "bloodBank", "bloodBank.user"})
    List<RequestFulfillment> findByBloodRequestIdOrderByCreatedAtAsc(
            Long bloodRequestId);

    @EntityGraph(attributePaths = {
            "bloodRequest",
            "bloodRequest.requestedBy",
            "bloodBank",
            "bloodBank.user"})
    List<RequestFulfillment> findAllByOrderByCreatedAtDesc();

    boolean existsByBloodRequestIdAndBloodBankId(
            Long bloodRequestId,
            Long bloodBankId);

    boolean existsByTokenHash(String tokenHash);

    List<RequestFulfillment> findByStatusAndExpiresAtBefore(
            FulfillmentStatus status,
            LocalDateTime now);

    @Query("""
            select coalesce(sum(f.unitsConfirmed), 0)
              from RequestFulfillment f
             where f.bloodRequest.id = :requestId
               and f.status in (
                   com.donorhealth.demo_health_assistant.model.FulfillmentStatus.CONFIRMED,
                   com.donorhealth.demo_health_assistant.model.FulfillmentStatus.COMPLETED)
            """)
    long sumConfirmedUnits(@Param("requestId") Long requestId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update RequestFulfillment f
               set f.status = :target,
                   f.respondedAt = :now,
                   f.unitsOffered = :unitsOffered
             where f.id = :id
               and f.status = com.donorhealth.demo_health_assistant.model.FulfillmentStatus.PENDING
               and f.expiresAt > :now
            """)
    int respondIfPending(
            @Param("id") Long id,
            @Param("target") FulfillmentStatus target,
            @Param("unitsOffered") int unitsOffered,
            @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update RequestFulfillment f
               set f.status = com.donorhealth.demo_health_assistant.model.FulfillmentStatus.EXPIRED
             where f.id = :id
               and f.status = com.donorhealth.demo_health_assistant.model.FulfillmentStatus.PENDING
               and f.expiresAt <= :now
            """)
    int expireIfPending(
            @Param("id") Long id,
            @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update RequestFulfillment f
               set f.emailStatus = com.donorhealth.demo_health_assistant.model.DeliveryStatus.SENDING,
                   f.emailAttempts = f.emailAttempts + 1,
                   f.notifiedAt = :now
             where f.id = :id
               and f.emailStatus = com.donorhealth.demo_health_assistant.model.DeliveryStatus.PENDING
            """)
    int claimEmail(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update RequestFulfillment f
               set f.emailStatus = :status,
                   f.lastEmailError = :error,
                   f.emailAttempts = f.emailAttempts + :extraAttempts
             where f.id = :id
            """)
    int recordEmailResult(
            @Param("id") Long id,
            @Param("status") DeliveryStatus status,
            @Param("error") String error,
            @Param("extraAttempts") int extraAttempts);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update RequestFulfillment f
               set f.confirmationEmailStatus = :status,
                   f.confirmationEmailError = :error,
                   f.confirmationEmailAttempts = f.confirmationEmailAttempts + :attempts
             where f.id = :id
            """)
    int recordConfirmationEmailResult(
            @Param("id") Long id,
            @Param("status") DeliveryStatus status,
            @Param("error") String error,
            @Param("attempts") int attempts);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update RequestFulfillment f
               set f.confirmationEmailStatus = com.donorhealth.demo_health_assistant.model.DeliveryStatus.SENDING
             where f.id = :id
               and (f.confirmationEmailStatus is null
                    or f.confirmationEmailStatus = com.donorhealth.demo_health_assistant.model.DeliveryStatus.PENDING)
            """)
    int claimConfirmationEmail(@Param("id") Long id);
}
