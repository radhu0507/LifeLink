package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.DonationRequest;
import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.DonationService;
import com.donorhealth.demo_health_assistant.service.DonationReceiptService;
import com.donorhealth.demo_health_assistant.service.BloodTestReportService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@Controller
public class DonationController {

    private final DonationService donationService;
    private final DonationReceiptService donationReceiptService;
    private final BloodTestReportService bloodTestReportService;
    public DonationController(
            DonationService donationService,
            DonationReceiptService donationReceiptService,
            BloodTestReportService bloodTestReportService) {

        this.donationService = donationService;
        this.donationReceiptService = donationReceiptService;
        this.bloodTestReportService = bloodTestReportService;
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
    public String showDonationForm(
            @AuthenticationPrincipal UserPrincipal principal,
            Model model,
            RedirectAttributes redirectAttributes) {

        Long userId = principal.getUser().getId();

        if (!bloodTestReportService.hasValidApprovedReport(userId)) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Please upload an approved and recent blood-test report before donating blood."
            );

            return "redirect:/blood-test-report";
        }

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
    @PostMapping("/donations/{id}/receipt")
    public String uploadReceipt(
            @PathVariable Long id,
            @RequestParam("receipt") MultipartFile receipt,
            @AuthenticationPrincipal UserPrincipal principal,
            RedirectAttributes redirectAttributes) {

        try {
            Donation donation = donationService
                    .getDonorHistory(principal.getUser().getId())
                    .stream()
                    .filter(d -> d.getId().equals(id))
                    .findFirst()
                    .orElseThrow(() ->
                            new IllegalArgumentException("Donation not found."));

            donationReceiptService.uploadReceipt(donation, receipt);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Donation receipt uploaded successfully. It is now pending verification.");

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    e.getMessage());

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Unable to upload the receipt. Please try again.");
        }

        return "redirect:/donations";
    }
}
