package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.model.BloodTestReport;
import com.donorhealth.demo_health_assistant.service.BloodTestReportService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
public class AdminReportController {

    private final BloodTestReportService bloodTestReportService;

    public AdminReportController(
            BloodTestReportService bloodTestReportService) {
        this.bloodTestReportService = bloodTestReportService;
    }

    @GetMapping("/admin/reports")
    public String showPendingReports(Model model) {

        List<BloodTestReport> reports =
                bloodTestReportService.getPendingReports();

        model.addAttribute("reports", reports);

        return "admin-reports";
    }

    @PostMapping("/admin/reports/{id}/approve")
    public String approveReport(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            bloodTestReportService.approveReport(id);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Blood-test report approved successfully."
            );

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Unable to approve the report."
            );
        }

        return "redirect:/admin/reports";
    }

    @PostMapping("/admin/reports/{id}/reject")
    public String rejectReport(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            bloodTestReportService.rejectReport(id);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Blood-test report rejected."
            );

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Unable to reject the report."
            );
        }

        return "redirect:/admin/reports";
    }
}