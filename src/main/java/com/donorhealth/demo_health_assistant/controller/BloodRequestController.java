
package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.BloodRequestDto;
import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.service.BloodRequestService;
import com.donorhealth.demo_health_assistant.service.ProofStorageException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class BloodRequestController {

    private static final String INDIVIDUAL_ROLE = "INDIVIDUAL";

    private final BloodRequestService bloodRequestService;

    public BloodRequestController(
            BloodRequestService bloodRequestService) {
        this.bloodRequestService = bloodRequestService;
    }

    @GetMapping("/blood-request/create")
    public String showCreateForm(
            Authentication authentication,
            Model model) {

        requireIndividual(authentication);

        if (!model.containsAttribute("bloodRequestDto")) {
            model.addAttribute(
                    "bloodRequestDto",
                    new BloodRequestDto());
        }

        return "create-blood-request";
    }

    @PostMapping(
            value = "/blood-request/create",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public String submitCreateForm(
            @Valid @ModelAttribute("bloodRequestDto")
            BloodRequestDto bloodRequestDto,
            BindingResult bindingResult,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        User requester = requireIndividual(authentication);

        MultipartFile proof =
                bloodRequestDto.getPrescriptionProof();

        if (proof == null || proof.isEmpty()) {
            bindingResult.rejectValue(
                    "prescriptionProof",
                    "proof.required",
                    "Please upload the doctor's prescription or hospital proof.");
        }

        if (bindingResult.hasErrors()) {
            return "create-blood-request";
        }

        try {
            bloodRequestService.createRequest(
                    bloodRequestDto,
                    requester);
        } catch (ProofStorageException e) {
            bindingResult.rejectValue(
                    "prescriptionProof",
                    "proof.invalid",
                    e.getMessage());
            return "create-blood-request";
        }

        redirectAttributes.addFlashAttribute(
                "successMessage",
                "Your request has been submitted. It will be visible to donors once an admin verifies your proof.");

        return "redirect:/blood-request/my";
    }

    @GetMapping("/blood-request/my")
    public String myRequests(
            Authentication authentication,
            Model model) {

        User user = resolveUser(authentication);

        model.addAttribute(
                "requests",
                bloodRequestService.getRequestsForUser(user));

        return "my-blood-requests";
    }

    @GetMapping("/blood-requests")
    public String approvedRequests(Model model) {

        model.addAttribute(
                "requests",
                bloodRequestService.getApprovedRequests());

        return "approved-blood-requests";
    }

    /**
     * Displays eligible donors for an approved request.
     * An individual can view matches only for their own request.
     */
    @GetMapping("/blood-request/{id}/matches")
    public String showDonorMatches(
            @PathVariable Long id,
            Authentication authentication,
            Model model) {

        User user = resolveUser(authentication);

        BloodRequest request = bloodRequestService
                .getRequestsForUser(user)
                .stream()
                .filter(r -> r.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Blood request not found."));

        if (request.getStatus() != RequestStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Donor matches are available only after the request is approved.");
        }

        List<DonorMatch> matches =
                bloodRequestService.getMatchesForApprovedRequest(id);

        model.addAttribute("request", request);
        model.addAttribute("matches", matches);

        return "blood-request-matches";
    }

    // ---------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------

    private User resolveUser(Authentication authentication) {

        if (authentication == null) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Please log in to continue.");
        }

        return bloodRequestService.resolveUser(
                authentication.getName());
    }

    private User requireIndividual(
            Authentication authentication) {

        User user = resolveUser(authentication);

        if (!INDIVIDUAL_ROLE.equalsIgnoreCase(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only individual accounts can raise blood requests.");
        }

        return user;
    }
}
