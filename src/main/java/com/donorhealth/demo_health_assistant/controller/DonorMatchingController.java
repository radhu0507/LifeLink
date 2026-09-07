package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.dto.DonorSearchRequest;
import com.donorhealth.demo_health_assistant.service.DonorMatchingService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

@Controller
public class DonorMatchingController {

    private final DonorMatchingService donorMatchingService;

    public DonorMatchingController(DonorMatchingService donorMatchingService) {
        this.donorMatchingService = donorMatchingService;
    }

    @GetMapping("/matching")
    public String showSearchForm(@ModelAttribute("searchRequest") DonorSearchRequest searchRequest) {
        return "matching";
    }

    @GetMapping("/matching/results")
    public String search(
            @Valid @ModelAttribute("searchRequest") DonorSearchRequest searchRequest,
            BindingResult bindingResult,
            Model model) {

        if (bindingResult.hasErrors()) {
            return "matching";
        }

        List<DonorMatch> matches = donorMatchingService.findEligibleDonors(searchRequest);
        model.addAttribute("matches", matches);
        return "matching";
    }
}