package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.service.AdminNotificationService;
import com.donorhealth.demo_health_assistant.service.BloodBankFulfillmentService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.Locale;

@Controller
@RequestMapping("/admin/blood-bank-matches")
public class AdminBloodBankController {

    private final BloodBankFulfillmentService fulfillmentService;
    private final AdminNotificationService notificationService;

    public AdminBloodBankController(
            BloodBankFulfillmentService fulfillmentService,
            AdminNotificationService notificationService) {
        this.fulfillmentService = fulfillmentService;
        this.notificationService = notificationService;
    }

    @GetMapping
    public String list(
            @RequestParam(name = "status", required = false) String status,
            Model model) {

        FulfillmentStatus filter = parseStatus(status);

        addSharedAttributes(model);
        model.addAttribute(
                "matches",
                fulfillmentService.listAdminMatches(filter));
        model.addAttribute(
                "selectedStatus",
                filter == null ? "" : filter.name());
        model.addAttribute("statuses", FulfillmentStatus.values());

        return "admin/blood-bank-matches";
    }

    @GetMapping("/{id}/appointment")
    public String appointmentForm(
            @PathVariable Long id,
            Model model) {

        addSharedAttributes(model);
        model.addAttribute(
                "match",
                fulfillmentService.getAdminView(id));

        return "admin/blood-bank-appointment";
    }

    @PostMapping("/{id}/confirm")
    public String confirm(
            @PathVariable Long id,
            @RequestParam(name = "unitsConfirmed", required = false)
            Integer unitsConfirmed,
            @RequestParam(name = "appointmentAt")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
            LocalDateTime appointmentAt,
            @RequestParam(name = "adminNotes", required = false)
            String adminNotes,
            RedirectAttributes redirectAttributes) {

        try {
            fulfillmentService.confirm(
                    id, unitsConfirmed, appointmentAt, adminNotes);

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Appointment confirmed and stock reserved. "
                            + "The blood bank and hospital were notified.");

            return "redirect:/admin/blood-bank-matches";

        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/admin/blood-bank-matches/" + id
                    + "/appointment";
        }
    }

    @PostMapping("/{id}/cancel")
    public String cancel(
            @PathVariable Long id,
            @RequestParam(name = "reason", required = false) String reason,
            RedirectAttributes redirectAttributes) {

        try {
            fulfillmentService.cancel(id, reason);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Offer cancelled. Any reserved units were released.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }

        return "redirect:/admin/blood-bank-matches";
    }

    @PostMapping("/{id}/shortlist")
    public String shortlist(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes) {

        try {
            fulfillmentService.shortlist(id);
            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Offer shortlisted for appointment confirmation.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }

        return "redirect:/admin/blood-bank-matches";
    }

    @PostMapping("/notifications/read")
    public String markNotificationsRead() {
        notificationService.markAllRead();
        return "redirect:/admin/blood-bank-matches";
    }

    private void addSharedAttributes(Model model) {
        model.addAttribute("notifications", notificationService.listRecent());
        model.addAttribute(
                "unreadNotifications",
                notificationService.unreadCount());
    }

    private FulfillmentStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            return FulfillmentStatus.valueOf(
                    value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
