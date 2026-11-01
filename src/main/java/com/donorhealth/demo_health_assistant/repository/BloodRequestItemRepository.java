package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.BloodRequestItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BloodRequestItemRepository
        extends JpaRepository<BloodRequestItem, Long> {

    List<BloodRequestItem> findByBloodRequestId(Long bloodRequestId);
}
