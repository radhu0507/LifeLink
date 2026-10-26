
package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.RegisterRequest;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.service.DuplicateUserException;
import com.donorhealth.demo_health_assistant.service.OtpService;
import com.donorhealth.demo_health_assistant.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class RegistrationController {

    private final UserService userService;
    private final OtpService otpService;

    public RegistrationController(
            UserService userService,
            OtpService otpService) {
        this.userService = userService;
        this.otpService = otpService;
    }

    @GetMapping("/register")
    public String showRegistrationForm(Model model) {
        if (!model.containsAttribute("registerRequest")) {
            model.addAttribute("registerRequest", new RegisterRequest());
        }
        return "register";
    }

    @PostMapping("/register")
    public String processRegistration(
            @Valid @ModelAttribute("registerRequest")
            RegisterRequest registerRequest,
            BindingResult bindingResult,
            Model model) {

        // Validate fields required for each selected role.
        String role = registerRequest.getRole() == null
                ? ""
                : registerRequest.getRole().trim().toUpperCase();

        if (role.equals("INDIVIDUAL")) {
            if (isBlank(registerRequest.getBloodGroup())) {
                bindingResult.rejectValue(
                        "bloodGroup", "required",
                        "Please select your blood group.");
            }

            if (isBlank(registerRequest.getLocation())) {
                bindingResult.rejectValue(
                        "location", "required",
                        "Please enter your location.");
            }
        } else if (role.equals("HOSPITAL")
                || role.equals("BLOOD_BANK")) {

            if (isBlank(registerRequest.getAddress())) {
                bindingResult.rejectValue(
                        "address", "required",
                        "Address is required.");
            }

            if (isBlank(registerRequest.getCity())) {
                bindingResult.rejectValue(
                        "city", "required",
                        "City is required.");
            }

            if (isBlank(registerRequest.getLicenseNumber())) {
                bindingResult.rejectValue(
                        "licenseNumber", "required",
                        "License number is required.");
            }
        }

        if (bindingResult.hasErrors()) {
            return "register";
        }

        try {
            User savedUser = userService.registerUser(registerRequest);

            // Keep the existing email verification process.
            otpService.generateAndSendOtp(savedUser);

            return "redirect:/verify-otp?email="
                    + java.net.URLEncoder.encode(
                    savedUser.getEmail(),
                    java.nio.charset.StandardCharsets.UTF_8);

        } catch (DuplicateUserException e) {
            model.addAttribute("duplicateError", e.getMessage());
            return "register";

        } catch (IllegalArgumentException e) {
            model.addAttribute("registrationError", e.getMessage());
            return "register";
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
