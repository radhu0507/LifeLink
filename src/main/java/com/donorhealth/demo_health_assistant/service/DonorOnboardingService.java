
package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.DonorProfile;
import com.donorhealth.demo_health_assistant.model.EligibilityStatus;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.DonorProfileRepository;
import com.donorhealth.demo_health_assistant.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class DonorOnboardingService {

    private static final long MAX_FILE_SIZE = 10 * 1024 * 1024;

    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of("pdf", "png", "jpg", "jpeg");

    private final DonorProfileRepository donorProfileRepository;
    private final UserRepository userRepository;
    private final Path uploadDirectory;

    public DonorOnboardingService(
            DonorProfileRepository donorProfileRepository,
            UserRepository userRepository,
            @Value("${app.upload.dir:./private-uploads}") String uploadDir) {

        this.donorProfileRepository = donorProfileRepository;
        this.userRepository = userRepository;
        this.uploadDirectory = Paths.get(uploadDir)
                .toAbsolutePath()
                .normalize();
    }

    @Transactional
    public DonorProfile submitOnboarding(
            Long userId,
            boolean firstTimeDonor,
            int pastDonationCount,
            LocalDate bloodTestDate,
            MultipartFile donationProof,
            MultipartFile bloodTestReport,
            boolean hasTattoos,
            boolean hasSexuallyTransmittedDisease,
            boolean hasRecentIllness,
            boolean takesRegularMedication,
            boolean hasChronicCondition) throws IOException {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found."));

        if (!"INDIVIDUAL".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException(
                    "Only individual donors can submit onboarding.");
        }

        if (!user.isEmailVerified()) {
            throw new IllegalArgumentException(
                    "Verify your email before donor onboarding.");
        }

        if (pastDonationCount < 0 || pastDonationCount > 1000) {
            throw new IllegalArgumentException(
                    "Enter a valid past donation count.");
        }

        if (firstTimeDonor && pastDonationCount != 0) {
            throw new IllegalArgumentException(
                    "First-time donors must have zero past donations.");
        }

        if (!firstTimeDonor && pastDonationCount == 0) {
            throw new IllegalArgumentException(
                    "Enter at least one past donation, or select first-time donor.");
        }

        if (bloodTestDate == null) {
            throw new IllegalArgumentException(
                    "Blood test date is required.");
        }

        long daysOld = ChronoUnit.DAYS.between(
                bloodTestDate, LocalDate.now());

        if (daysOld < 0 || daysOld > 14) {
            throw new IllegalArgumentException(
                    "The blood test must be dated within the last 14 days.");
        }

        if (bloodTestReport == null || bloodTestReport.isEmpty()) {
            throw new IllegalArgumentException(
                    "A blood test report is required.");
        }

        if (!firstTimeDonor &&
                (donationProof == null || donationProof.isEmpty())) {
            throw new IllegalArgumentException(
                    "Upload proof of previous donations.");
        }

        validateFile(bloodTestReport);

        if (!firstTimeDonor) {
            validateFile(donationProof);
        }

        DonorProfile profile = donorProfileRepository
                .findByUserId(userId)
                .orElseGet(DonorProfile::new);

        profile.setUser(user);
        profile.setFirstTimeDonor(firstTimeDonor);
        profile.setPastDonationCount(pastDonationCount);
        profile.setBloodTestDate(bloodTestDate);

        profile.setHasTattoos(hasTattoos);
        profile.setHasSexuallyTransmittedDisease(
                hasSexuallyTransmittedDisease);
        profile.setHasRecentIllness(hasRecentIllness);
        profile.setTakesRegularMedication(takesRegularMedication);
        profile.setHasChronicCondition(hasChronicCondition);

        String newReportPath = storeFile(bloodTestReport);
        profile.setBloodTestReportPath(newReportPath);

        if (!firstTimeDonor) {
            String proofPath = storeFile(donationProof);
            profile.setDonationProofPath(proofPath);
        } else {
            profile.setDonationProofPath(null);
        }

        // Answers are recorded for review; they do not establish
        // medical eligibility automatically.
        profile.setEligibilityStatus(EligibilityStatus.PENDING_REVIEW);
        profile.setOnboardingCompleted(true);
        profile.setSubmittedAt(LocalDateTime.now());

        // Do not increase reliability based solely on unverified claims.
        // A verified donation-proof review can award points later.

        return donorProfileRepository.save(profile);
    }

        @Transactional
        public DonorProfile approveOnboarding(Long profileId) {
                DonorProfile profile = findProfileForReview(profileId);
                requireReviewable(profile);
                profile.setEligibilityStatus(EligibilityStatus.ELIGIBLE);
                return donorProfileRepository.save(profile);
        }

        @Transactional
        public DonorProfile rejectOnboarding(Long profileId) {
                DonorProfile profile = findProfileForReview(profileId);
                requireReviewable(profile);
                profile.setEligibilityStatus(EligibilityStatus.DEFERRED);
                return donorProfileRepository.save(profile);
        }

        private DonorProfile findProfileForReview(Long profileId) {
                return donorProfileRepository.findById(profileId)
                                .orElseThrow(() -> new IllegalArgumentException(
                                                "Donor onboarding profile not found."));
        }

        private void requireReviewable(DonorProfile profile) {
                if (!profile.isOnboardingCompleted()) {
                        throw new IllegalStateException(
                                        "Only completed donor onboarding profiles can be reviewed.");
                }

                if (profile.getEligibilityStatus()
                                != EligibilityStatus.PENDING_REVIEW) {
                        throw new IllegalStateException(
                                        "Only pending donor onboarding profiles can be reviewed.");
                }
        }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(
                    "Please select a document to upload.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Each document must be 10 MB or smaller.");
        }

        String originalName = file.getOriginalFilename();

        if (originalName == null || originalName.isBlank()) {
            throw new IllegalArgumentException(
                    "The uploaded file has no filename.");
        }

        String filename = Paths.get(originalName)
                .getFileName()
                .toString();

        int dot = filename.lastIndexOf('.');

        if (dot < 0 || dot == filename.length() - 1) {
            throw new IllegalArgumentException(
                    "Only PDF, PNG, JPG, or JPEG files are allowed.");
        }

        String extension = filename.substring(dot + 1)
                .toLowerCase(Locale.ROOT);

        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException(
                    "Only PDF, PNG, JPG, or JPEG files are allowed.");
        }
    }

    private String storeFile(MultipartFile file) throws IOException {
        Files.createDirectories(uploadDirectory);

        String originalName = Paths.get(file.getOriginalFilename())
                .getFileName()
                .toString();

        String extension = originalName.substring(
                        originalName.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);

        String storedFilename = UUID.randomUUID() + "." + extension;

        Path destination = uploadDirectory.resolve(storedFilename)
                .normalize();

        if (!destination.startsWith(uploadDirectory)) {
            throw new IOException("Invalid upload destination.");
        }

        file.transferTo(destination);

        // Store only the generated filename in the database.
        return storedFilename;
    }
}

