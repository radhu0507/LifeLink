package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.RegisterRequest;
import com.donorhealth.demo_health_assistant.service.DuplicateUserException;
import com.donorhealth.demo_health_assistant.service.UserService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class RegistrationController {

    private final UserService userService;

    public RegistrationController(UserService userService) {
        this.userService = userService;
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
            @Valid @ModelAttribute("registerRequest") RegisterRequest registerRequest,
            BindingResult bindingResult,
            Model model) {

        if (bindingResult.hasErrors()) {
            return "register";
        }

        try {
            userService.registerUser(registerRequest);
        } catch (DuplicateUserException e) {
            model.addAttribute("duplicateError", e.getMessage());
            return "register";
        }

        // Redirect to login with a success flag so we don't resubmit the form on refresh.
        return "redirect:/login?registered";
    }
}
