
package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.DonorProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface DonorProfileRepository
        extends JpaRepository<DonorProfile, Long> {

    Optional<DonorProfile> findByUserId(Long userId);

    boolean existsByUserId(Long userId);
}
