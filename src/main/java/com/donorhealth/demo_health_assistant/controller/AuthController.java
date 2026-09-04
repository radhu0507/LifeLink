package com.donorhealth.demo_health_assistant.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AuthController {

    // Just renders the page. Spring Security itself handles the POST to /login
    // (that's configured in SecurityConfig via .formLogin()), so there's no
    // POST mapping needed here.
    @GetMapping("/login")
    public String showLoginForm() {
        return "login";
    }
}
