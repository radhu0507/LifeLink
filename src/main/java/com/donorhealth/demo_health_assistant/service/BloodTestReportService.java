package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.BloodTestReport;
import com.donorhealth.demo_health_assistant.model.ReportStatus;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.BloodTestReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class BloodTestReportService {

    private final BloodTestReportRepository reportRepository;

    private final Path uploadDirectory =
            Paths.get("uploads/blood-test-reports");

    public BloodTestReportService(
            BloodTestReportRepository reportRepository) {
        this.reportRepository = reportRepository;
    }

    @Transactional
    public BloodTestReport uploadReport(
            User user,
            MultipartFile file,
            LocalDate reportDate) throws IOException {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please select a report file.");
        }

        if (reportDate == null) {
            throw new IllegalArgumentException(
                    "Please select the report date.");
        }

        if (reportDate.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException(
                    "Report date cannot be in the future.");
        }

        String contentType = file.getContentType();

        if (contentType == null ||
                !(contentType.equals("application/pdf")
                        || contentType.equals("image/jpeg")
                        || contentType.equals("image/png"))) {

            throw new IllegalArgumentException(
                    "Only PDF, JPG, and PNG files are allowed.");
        }

        Files.createDirectories(uploadDirectory);

        String originalFilename = file.getOriginalFilename();

        String extension = "";

        if (originalFilename != null &&
                originalFilename.contains(".")) {

            extension = originalFilename.substring(
                    originalFilename.lastIndexOf("."));
        }

        String filename = UUID.randomUUID() + extension;

        Path filePath = uploadDirectory.resolve(filename);

        Files.copy(file.getInputStream(), filePath);

        BloodTestReport report = reportRepository
                .findByUserId(user.getId())
                .orElse(new BloodTestReport());

        report.setUser(user);
        report.setFilePath(filePath.toString());
        report.setReportDate(reportDate);
        report.setUploadedAt(LocalDateTime.now());

        // Every new upload must be reviewed again.
        report.setStatus(ReportStatus.PENDING);
        report.setReviewedAt(null);

        return reportRepository.save(report);
    }

    @Transactional(readOnly = true)
    public boolean hasValidApprovedReport(Long userId) {

        return reportRepository.findByUserId(userId)
                .map(report -> {

                    if (report.getStatus()
                            != ReportStatus.APPROVED) {
                        return false;
                    }

                    if (report.getReportDate() == null) {
                        return false;
                    }

                    // Current project policy:
                    // report is considered fresh for 90 days.
                    LocalDate expiryDate =
                            report.getReportDate().plusDays(90);

                    return !LocalDate.now()
                            .isAfter(expiryDate);
                })
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public List<BloodTestReport> getPendingReports() {

        return reportRepository
                .findByStatusOrderByUploadedAtAsc(
                        ReportStatus.PENDING);
    }

    @Transactional
    public BloodTestReport approveReport(Long reportId) {

        BloodTestReport report = reportRepository
                .findById(reportId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Blood-test report not found."));

        report.setStatus(ReportStatus.APPROVED);
        report.setReviewedAt(LocalDateTime.now());

        return reportRepository.save(report);
    }

    @Transactional
    public BloodTestReport rejectReport(Long reportId) {

        BloodTestReport report = reportRepository
                .findById(reportId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Blood-test report not found."));

        report.setStatus(ReportStatus.REJECTED);
        report.setReviewedAt(LocalDateTime.now());

        return reportRepository.save(report);
    }
}