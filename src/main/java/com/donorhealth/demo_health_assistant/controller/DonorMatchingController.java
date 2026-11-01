package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.service.DonorMatchingService;
import com.donorhealth.demo_health_assistant.service.BloodRequestService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class DonorMatchingController {

    private final BloodRequestService bloodRequestService;

    public DonorMatchingController(BloodRequestService bloodRequestService) {
        this.bloodRequestService = bloodRequestService;
    }

    @GetMapping("/matching")
    public String showSearchForm(Model model) {
        model.addAttribute("approvedRequests",
                bloodRequestService.getApprovedRequests());
        return "matching";
    }

    @GetMapping("/matching/results")
    public String search(
            @RequestParam(required = false) Long requestId,
            Model model) {

        model.addAttribute("approvedRequests",
                bloodRequestService.getApprovedRequests());

        if (requestId == null) {
            model.addAttribute("errorMessage",
                    "Select an approved blood request to find eligible donors.");
            return "matching";
        }

        try {
            model.addAttribute("matches",
                    bloodRequestService.getMatchesForApprovedRequest(requestId));
            model.addAttribute("requestId", requestId);
        } catch (IllegalStateException e) {
            model.addAttribute("errorMessage", e.getMessage());
        }

        return "matching";
    }
}