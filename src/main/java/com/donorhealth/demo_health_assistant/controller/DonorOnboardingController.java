
package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.model.DonorProfile;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.DonorOnboardingService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.LocalDate;

@Controller
@RequestMapping("/donor/onboarding")
public class DonorOnboardingController {

    private final DonorOnboardingService onboardingService;

    public DonorOnboardingController(
            DonorOnboardingService onboardingService) {
        this.onboardingService = onboardingService;
    }

    @GetMapping
    public String showOnboarding(
            Authentication authentication,
            Model model) {

        UserPrincipal principal = getPrincipal(authentication);

        if (!"INDIVIDUAL".equalsIgnoreCase(
                principal.getUser().getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only individual donors can access onboarding.");
        }

        model.addAttribute("today", LocalDate.now());
        model.addAttribute("earliestBloodTestDate",
                LocalDate.now().minusDays(14));

        return "donor-onboarding";
    }

    @PostMapping("/submit")
    public String submitOnboarding(
            Authentication authentication,
            @RequestParam boolean firstTimeDonor,
            @RequestParam(defaultValue = "0") int pastDonationCount,
            @RequestParam LocalDate bloodTestDate,
            @RequestParam MultipartFile bloodTestReport,
            @RequestParam(required = false) MultipartFile donationProof,
            @RequestParam boolean hasTattoos,
            @RequestParam boolean hasSexuallyTransmittedDisease,
            @RequestParam boolean hasRecentIllness,
            @RequestParam boolean takesRegularMedication,
            @RequestParam boolean hasChronicCondition,
            Model model,
            RedirectAttributes redirectAttributes) {

        UserPrincipal principal = getPrincipal(authentication);

        System.out.println("=== ONBOARDING SUBMIT REACHED ===");

        try {
            System.out.println("=== CALLING ONBOARDING SERVICE ===");

            DonorProfile profile = onboardingService.submitOnboarding(
                    principal.getUser().getId(),
                    firstTimeDonor,
                    pastDonationCount,
                    bloodTestDate,
                    donationProof,
                    bloodTestReport,
                    hasTattoos,
                    hasSexuallyTransmittedDisease,
                    hasRecentIllness,
                    takesRegularMedication,
                    hasChronicCondition
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Your donor onboarding documents were submitted successfully. "
                            + "Your documents are now awaiting admin review."
            );

            // Redirect to home page after successful onboarding.
            return "redirect:/";

        } catch (IllegalArgumentException e) {

            model.addAttribute("errorMessage", e.getMessage());
            model.addAttribute("today", LocalDate.now());
            model.addAttribute("earliestBloodTestDate",
                    LocalDate.now().minusDays(14));

            return "donor-onboarding";

        } catch (IOException e) {

            model.addAttribute(
                    "errorMessage",
                    "A document could not be stored. Please try again."
            );

            model.addAttribute("today", LocalDate.now());
            model.addAttribute("earliestBloodTestDate",
                    LocalDate.now().minusDays(14));

            return "donor-onboarding";
        }
    }

    private UserPrincipal getPrincipal(
            Authentication authentication) {

        if (authentication == null
                || !(authentication.getPrincipal() instanceof UserPrincipal)) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in to continue.");
        }

        return (UserPrincipal) authentication.getPrincipal();
    }
}
