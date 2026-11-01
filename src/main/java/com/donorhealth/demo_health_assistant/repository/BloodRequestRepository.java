package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BloodRequestRepository extends JpaRepository<BloodRequest, Long> {

    // The entity graph loads the requester in the same query, so the admin page
    // never hits a lazy-loading error.
    @EntityGraph(attributePaths = "requestedBy")
    List<BloodRequest> findByStatus(RequestStatus status);

    @EntityGraph(attributePaths = "requestedBy")
    List<BloodRequest> findByStatusOrderByCreatedAtDesc(RequestStatus status);

    List<BloodRequest> findByRequestedBy(User user);

    List<BloodRequest> findByRequestedByOrderByCreatedAtDesc(User user);

    List<BloodRequest> findByRequestedByIdOrderByCreatedAtDesc(Long userId);

    Optional<BloodRequest> findByIdAndRequestedById(Long id, Long userId);

    List<BloodRequest> findByHospitalOrganizationIsNotNullOrderByCreatedAtDesc();
}
