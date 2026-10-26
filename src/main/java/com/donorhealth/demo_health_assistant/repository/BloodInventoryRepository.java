package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.BloodInventory;
import com.donorhealth.demo_health_assistant.model.OrganizationProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BloodInventoryRepository extends JpaRepository<BloodInventory, Long> {

    List<BloodInventory> findByOrganization(OrganizationProfile organization);
}