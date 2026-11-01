
package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.model.DonorProfile;
import com.donorhealth.demo_health_assistant.repository.DonorProfileRepository;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.DonorOnboardingService;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Controller
@RequestMapping("/admin/donor-onboarding")
public class DonorOnboardingAdminController {

    private final DonorProfileRepository donorProfileRepository;
    private final DonorOnboardingService onboardingService;
    private final Path uploadDirectory;

    public DonorOnboardingAdminController(
            DonorProfileRepository donorProfileRepository,
            DonorOnboardingService onboardingService,
            @org.springframework.beans.factory.annotation.Value(
                    "${app.upload.dir:./private-uploads}") String uploadDir) {

        this.donorProfileRepository = donorProfileRepository;
        this.onboardingService = onboardingService;
        this.uploadDirectory = Paths.get(uploadDir)
                .toAbsolutePath()
                .normalize();
    }

    @GetMapping
    public String listSubmissions(
            Authentication authentication,
            Model model) {

        requireAdmin(authentication);

        List<DonorProfile> profiles =
                donorProfileRepository.findAll();

        model.addAttribute("profiles", profiles);

        return "admin-donor-onboarding";
    }

        @PostMapping("/{profileId}/approve")
        public String approveOnboarding(
                        Authentication authentication,
                        @PathVariable Long profileId,
                        RedirectAttributes redirectAttributes) {

                requireAdmin(authentication);

                try {
                        onboardingService.approveOnboarding(profileId);
                        redirectAttributes.addFlashAttribute(
                                        "successMessage", "Donor onboarding approved.");
                } catch (IllegalArgumentException | IllegalStateException e) {
                        redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
                }

                return "redirect:/admin/donor-onboarding";
        }

        @PostMapping("/{profileId}/reject")
        public String rejectOnboarding(
                        Authentication authentication,
                        @PathVariable Long profileId,
                        RedirectAttributes redirectAttributes) {

                requireAdmin(authentication);

                try {
                        onboardingService.rejectOnboarding(profileId);
                        redirectAttributes.addFlashAttribute(
                                        "successMessage", "Donor onboarding deferred.");
                } catch (IllegalArgumentException | IllegalStateException e) {
                        redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
                }

                return "redirect:/admin/donor-onboarding";
        }

    @GetMapping("/{profileId}/blood-test-report")
    public ResponseEntity<Resource> viewBloodTestReport(
            Authentication authentication,
            @PathVariable Long profileId) throws IOException {

        requireAdmin(authentication);

        DonorProfile profile = donorProfileRepository.findById(profileId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Donor profile not found."));

        return serveDocument(profile.getBloodTestReportPath());
    }

    @GetMapping("/{profileId}/donation-proof")
    public ResponseEntity<Resource> viewDonationProof(
            Authentication authentication,
            @PathVariable Long profileId) throws IOException {

        requireAdmin(authentication);

        DonorProfile profile = donorProfileRepository.findById(profileId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Donor profile not found."));

        if (profile.getDonationProofPath() == null
                || profile.getDonationProofPath().isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "No donation proof was uploaded.");
        }

        return serveDocument(profile.getDonationProofPath());
    }

    private ResponseEntity<Resource> serveDocument(String storedFilename)
            throws IOException {

        if (storedFilename == null || storedFilename.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Document not found.");
        }

        // Only a stored filename is accepted, never a user-supplied path.
        Path filePath = uploadDirectory.resolve(storedFilename)
                .normalize();

        if (!filePath.startsWith(uploadDirectory)
                || !java.nio.file.Files.isRegularFile(filePath)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Document not found.");
        }

        Resource resource = new UrlResource(filePath.toUri());

        if (!resource.exists() || !resource.isReadable()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Document is unavailable.");
        }

        String filename = filePath.getFileName().toString()
                .toLowerCase(java.util.Locale.ROOT);

        MediaType mediaType;

        if (filename.endsWith(".pdf")) {
            mediaType = MediaType.APPLICATION_PDF;
        } else if (filename.endsWith(".png")) {
            mediaType = MediaType.IMAGE_PNG;
        } else if (filename.endsWith(".jpg")
                || filename.endsWith(".jpeg")) {
            mediaType = MediaType.IMAGE_JPEG;
        } else {
            throw new ResponseStatusException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Unsupported document type.");
        }

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + filename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .header("Cache-Control", "no-store")
                .body(resource);
    }

    private void requireAdmin(Authentication authentication) {
        if (authentication == null
                || authentication.getAuthorities().stream()
                .noneMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Administrator access required.");
        }
    }
}

