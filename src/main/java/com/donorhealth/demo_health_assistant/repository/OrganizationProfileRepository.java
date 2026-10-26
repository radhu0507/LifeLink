package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.OrganizationProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganizationProfileRepository extends JpaRepository<OrganizationProfile, Long> {

    boolean existsByLicenseNumber(String licenseNumber);

    Optional<OrganizationProfile> findByUserId(Long userId);
}
