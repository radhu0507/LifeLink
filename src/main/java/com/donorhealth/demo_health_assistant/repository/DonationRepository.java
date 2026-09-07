package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.model.DonationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DonationRepository extends JpaRepository<Donation, Long> {

    List<Donation> findByDonorIdOrderByDonationDateDesc(Long donorId);

    List<Donation> findByDonorIdAndStatusOrderByDonationDateDesc(Long donorId, DonationStatus status);

    long countByDonorIdAndStatus(Long donorId, DonationStatus status);

    Optional<Donation> findFirstByDonorIdAndStatusOrderByDonationDateDesc(Long donorId, DonationStatus status);
}
