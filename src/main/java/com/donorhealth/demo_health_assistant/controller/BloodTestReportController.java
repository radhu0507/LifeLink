package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.BloodTestReportService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
public class BloodTestReportController {

    private final BloodTestReportService bloodTestReportService;

    public BloodTestReportController(BloodTestReportService bloodTestReportService) {
        this.bloodTestReportService = bloodTestReportService;
    }

    @GetMapping("/blood-test-report")
    public String showUploadForm() {
        return "blood-test-report";
    }

    @PostMapping("/blood-test-report")
    public String uploadReport(
            @RequestParam("file") MultipartFile file,
            @RequestParam("reportDate") LocalDate reportDate,
            @AuthenticationPrincipal UserPrincipal principal,
            RedirectAttributes redirectAttributes) {

        try {
            User user = principal.getUser();

            bloodTestReportService.uploadReport(
                    user,
                    file,
                    reportDate
            );

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Blood-test report uploaded successfully. It is now pending review."
            );

            return "redirect:/blood-test-report";

        } catch (IllegalArgumentException e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    e.getMessage()
            );

            return "redirect:/blood-test-report";

        } catch (Exception e) {

            redirectAttributes.addFlashAttribute(
                    "errorMessage",
                    "Unable to upload the report. Please try again."
            );

            return "redirect:/blood-test-report";
        }
    }
}