package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.ProfileUpdateRequest;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.DonorProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ProfileController {

    private final DonorProfileService donorProfileService;

    public ProfileController(DonorProfileService donorProfileService) {
        this.donorProfileService = donorProfileService;
    }

    @GetMapping("/profile")
    public String viewProfile(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        User user = donorProfileService.getProfile(principal.getUser().getId());
        model.addAttribute("user", user);
        return "profile";
    }

    @GetMapping("/profile/edit")
    public String editProfileForm(@AuthenticationPrincipal UserPrincipal principal, Model model) {
        User user = donorProfileService.getProfile(principal.getUser().getId());

        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setBloodGroup(user.getBloodGroup());
        request.setLocation(user.getLocation());

        model.addAttribute("user", user);
        model.addAttribute("profileUpdateRequest", request);
        return "profile-edit";
    }

    @PostMapping("/profile")
    public String updateProfile(
            @Valid @ModelAttribute("profileUpdateRequest") ProfileUpdateRequest request,
            BindingResult bindingResult,
            @AuthenticationPrincipal UserPrincipal principal,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            return "profile-edit";
        }

        User user = donorProfileService.getProfile(principal.getUser().getId());
        donorProfileService.updateProfile(user, request);
        redirectAttributes.addFlashAttribute("successMessage", "Profile updated successfully.");
        return "redirect:/profile";
    }
}
