package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import com.donorhealth.demo_health_assistant.service.OtpService;
import com.donorhealth.demo_health_assistant.service.OtpVerificationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

@Controller
public class OtpController {

    private final OtpService otpService;
    private final UserRepository userRepository;

    public OtpController(OtpService otpService, UserRepository userRepository) {
        this.otpService = otpService;
        this.userRepository = userRepository;
    }

    @GetMapping("/verify-otp")
    public String showVerifyForm(@RequestParam String email,
                                  @RequestParam(required = false) String resent,
                                  @RequestParam(required = false) String unverified,
                                  Model model) {
        model.addAttribute("email", email);
        if (resent != null) {
            model.addAttribute("info", "A new code has been sent to " + email);
        }
        if (unverified != null) {
            model.addAttribute("info", "Please verify your email before logging in. Enter the code below, or resend a new one.");
        }
        return "verify-otp";
    }

    @PostMapping("/verify-otp")
    public String processVerify(@RequestParam String email,
                                 @RequestParam String otp,
                                 Model model) {
        try {
            otpService.verifyOtp(email, otp);
        } catch (OtpVerificationException e) {
            model.addAttribute("email", email);
            model.addAttribute("error", e.getMessage());
            return "verify-otp";
        }
        return "redirect:/login?verified";
    }

    @PostMapping("/verify-otp/resend")
    public String resendOtp(@RequestParam String email) {
        User user = userRepository.findByEmail(email).orElse(null);
        if (user != null && !user.isEmailVerified()) {
            otpService.generateAndSendOtp(user);
        }
        String redirectUrl = UriComponentsBuilder
            .fromPath("/verify-otp")
            .queryParam("email", email)
            .queryParam("resent")
            .build()
            .encode()
            .toUriString();
        return "redirect:" + redirectUrl;
    }
}
