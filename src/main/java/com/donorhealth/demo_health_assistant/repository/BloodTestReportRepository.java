package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.BloodTestReport;
import com.donorhealth.demo_health_assistant.model.ReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BloodTestReportRepository
        extends JpaRepository<BloodTestReport, Long> {

    Optional<BloodTestReport> findByUserId(Long userId);

    boolean existsByUserId(Long userId);

    List<BloodTestReport> findByStatusOrderByUploadedAtAsc(
            ReportStatus status);
}