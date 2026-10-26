
package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.service.BloodRequestService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/admin/blood-requests")
public class AdminBloodRequestController {

    private static final String LIST_URL =
            "redirect:/admin/blood-requests?status=PENDING";

    private final BloodRequestService bloodRequestService;

    public AdminBloodRequestController(
            BloodRequestService bloodRequestService) {
        this.bloodRequestService = bloodRequestService;
    }

    @GetMapping
    public String list(
            @RequestParam(
                    name = "status",
                    defaultValue = "PENDING") String status,
            Model model) {

        RequestStatus selected = parseStatus(status);

        model.addAttribute(
                "requests",
                bloodRequestService.getRequestsByStatus(selected));

        model.addAttribute("selectedStatus", selected.name());
        model.addAttribute("statuses", RequestStatus.values());

        return "admin-blood-requests";
    }

    @PostMapping("/{id}/approve")
    public String approve(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            bloodRequestService.approve(id);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Request #" + id
                            + " approved. Eligible donor matching is now available.");

        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    e.getMessage());
        }

        return LIST_URL;
    }

    @PostMapping("/{id}/reject")
    public String reject(
            @PathVariable Long id,
            @RequestParam(
                    name = "remarks",
                    required = false) String remarks,
            RedirectAttributes redirectAttributes) {

        try {
            bloodRequestService.reject(id, remarks);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Request #" + id + " rejected.");

        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    e.getMessage());
        }

        return LIST_URL;
    }

    /**
     * Shows eligible donors for an approved request.
     * This endpoint is under /admin/** and must be restricted
     * to administrators by Spring Security.
     */
    @GetMapping("/{id}/matches")
    public String matches(
            @PathVariable Long id,
            Model model) {

        List<DonorMatch> matches;

        try {
            matches = bloodRequestService
                    .getMatchesForApprovedRequest(id);

        } catch (IllegalStateException e) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    e.getMessage());
        }

        model.addAttribute("matches", matches);
        model.addAttribute("requestId", id);

        return "admin-blood-request-matches";
    }

    /**
     * Streams the uploaded proof inline for the admin preview.
     */
    @GetMapping("/{id}/proof")
    public ResponseEntity<Resource> proof(
            @PathVariable Long id) {

        BloodRequestService.ProofFile proof =
                bloodRequestService.loadProof(id);

        return ResponseEntity.ok()
                .contentType(
                        MediaType.parseMediaType(proof.contentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline()
                                .filename(proof.fileName())
                                .build()
                                .toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Frame-Options", "SAMEORIGIN")
                .body(proof.resource());
    }

    private RequestStatus parseStatus(String value) {

        try {
            return RequestStatus.valueOf(
                    value.trim().toUpperCase(Locale.ROOT));

        } catch (IllegalArgumentException e) {
            return RequestStatus.PENDING;
        }
    }
}
