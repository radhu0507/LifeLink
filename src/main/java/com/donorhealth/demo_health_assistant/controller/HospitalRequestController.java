package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.BloodBankMatchFilter;
import com.donorhealth.demo_health_assistant.dto.BloodRequestItemForm;
import com.donorhealth.demo_health_assistant.dto.HospitalBloodRequestForm;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.OrganizationProfile;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.OrganizationProfileRepository;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.HospitalRequestService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/hospital")
public class HospitalRequestController {

    private static final List<String> BLOOD_GROUPS = List.of(
            "A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-");

    private final HospitalRequestService hospitalRequestService;
    private final OrganizationProfileRepository organizationRepository;
    private final Clock clock;

    public HospitalRequestController(
            HospitalRequestService hospitalRequestService,
            OrganizationProfileRepository organizationRepository,
            Clock clock) {
        this.hospitalRequestService = hospitalRequestService;
        this.organizationRepository = organizationRepository;
        this.clock = clock;
    }

    @GetMapping("/requests")
    public String list(
            @AuthenticationPrincipal UserPrincipal principal,
            Model model) {

        User hospital = principal.getUser();

        model.addAttribute("requests",
                hospitalRequestService.listHospitalRequests(hospital));
        model.addAttribute("user", hospital);

        return "hospital/hospital-requests";
    }

    @GetMapping("/requests/new")
    public String showForm(
            @AuthenticationPrincipal UserPrincipal principal,
            Model model) {

        if (!model.containsAttribute("requestForm")) {
            model.addAttribute("requestForm",
                    defaultForm(principal.getUser()));
        }

        addFormAttributes(model);
        return "hospital/hospital-request-form";
    }

    @PostMapping("/requests/new")
    public String submit(
            @Valid @ModelAttribute("requestForm")
            HospitalBloodRequestForm form,
            BindingResult bindingResult,
            @AuthenticationPrincipal UserPrincipal principal,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            addFormAttributes(model);
            return "hospital/hospital-request-form";
        }

        try {
            BloodRequest request = hospitalRequestService
                    .submitHospitalRequest(form, principal.getUser());

            redirectAttributes.addFlashAttribute(
                    "successMessage",
                    "Request " + request.getRequestReference()
                            + " submitted. Matching blood banks have been "
                            + "alerted.");

            return "redirect:/hospital/requests/" + request.getId()
                    + "/matching";

        } catch (IllegalArgumentException | IllegalStateException e) {
            bindingResult.reject("requestError", e.getMessage());
            addFormAttributes(model);
            return "hospital/hospital-request-form";
        }
    }

    @GetMapping("/requests/{id}/matching")
    public String matching(
            @PathVariable Long id,
            @RequestParam(name = "bloodGroup", required = false) String bloodGroup,
            @RequestParam(name = "maxDistanceKm", required = false) Double maxDistanceKm,
            @RequestParam(name = "availability", required = false) String availability,
            @RequestParam(name = "status", required = false) String status,
            @AuthenticationPrincipal UserPrincipal principal,
            Model model) {

        BloodRequest request = hospitalRequestService
                .getHospitalRequest(id, principal.getUser());

        BloodBankMatchFilter filter = new BloodBankMatchFilter(
                normalizeGroup(bloodGroup),
                maxDistanceKm,
                normalizeAvailability(availability),
                normalizeStatus(status));

        model.addAttribute("request", request);
        model.addAttribute(
                "matches",
                hospitalRequestService.getMatchViews(
                        request, principal.getUser(), filter));
        model.addAttribute("user", principal.getUser());
        model.addAttribute("bloodGroups", BLOOD_GROUPS);
        model.addAttribute(
                "statuses",
                Arrays.asList(FulfillmentStatus.values()));
        model.addAttribute(
                "filter",
                filter == null ? BloodBankMatchFilter.empty() : filter);

        return "hospital/matching-blood-banks";
    }

    private String normalizeGroup(String bloodGroup) {
        if (bloodGroup == null || bloodGroup.isBlank()) {
            return null;
        }
        String normalized = bloodGroup.trim().toUpperCase(Locale.ROOT);
        return BLOOD_GROUPS.contains(normalized)
                ? normalized
                : null;
    }

    private String normalizeAvailability(String availability) {
        if (availability == null || availability.isBlank()) {
            return null;
        }
        String normalized = availability.trim().toUpperCase(Locale.ROOT);
        if ("ALL".equals(normalized) || "FULL".equals(normalized)
                || "PARTIAL".equals(normalized)) {
            return normalized;
        }
        return null;
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        try {
            FulfillmentStatus.valueOf(normalized);
            return normalized;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @GetMapping("/requests/{id}/fulfillment")
    public String fulfillmentStatus(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal,
            Model model) {

        BloodRequest request = hospitalRequestService
                .getHospitalRequest(id, principal.getUser());

        model.addAttribute("request", request);
        model.addAttribute(
                "fulfillments",
                hospitalRequestService.getFulfillments(request));
        model.addAttribute("user", principal.getUser());

        return "hospital/request-fulfillment-status";
    }

    private HospitalBloodRequestForm defaultForm(User hospital) {
        HospitalBloodRequestForm form = new HospitalBloodRequestForm();

        OrganizationProfile organization = organizationRepository
                .findByUserId(hospital.getId())
                .orElse(null);

        form.setHospitalName(hospital.getName());
        form.setContactNumber(hospital.getPhone());
        form.setCity(organization == null ? "" : organization.getCity());
        form.setHospitalAddress(
                organization == null ? "" : organization.getAddress());
        form.setRequiredDate(LocalDate.now(clock).plusDays(1));
        form.setRequiredTime(LocalTime.of(10, 0));

        BloodRequestItemForm item = new BloodRequestItemForm();
        form.getItems().add(item);

        return form;
    }

    private void addFormAttributes(Model model) {
        model.addAttribute("bloodGroups", BLOOD_GROUPS);
    }
}
