package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.DonationRequest;
import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.DonationService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class DonationController {

    private final DonationService donationService;

    public DonationController(DonationService donationService) {
        this.donationService = donationService;
    }

    @GetMapping("/donations")
    public String donationHistory(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        Long donorId = principal.getUser().getId();
        List<Donation> donations = donationService.getDonorHistory(donorId);
        model.addAttribute("donations", donations);
        model.addAttribute("user", principal.getUser());
        return "donation-history";
    }

    @GetMapping("/donations/new")
    public String showDonationForm(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        if (!model.containsAttribute("donationRequest")) {
            model.addAttribute("donationRequest", new DonationRequest());
        }
        model.addAttribute("user", principal.getUser());
        return "donation-form";
    }

    @PostMapping("/donations")
    public String createDonation(
            @Valid @ModelAttribute("donationRequest") DonationRequest donationRequest,
            BindingResult bindingResult,
            @AuthenticationPrincipal UserPrincipal principal,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            return "donation-form";
        }

        donationService.createDonation(principal.getUser(), donationRequest);
        redirectAttributes.addFlashAttribute("successMessage", "Donation recorded successfully.");
        return "redirect:/donations";
    }
}
