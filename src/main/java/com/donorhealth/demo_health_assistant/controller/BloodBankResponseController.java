package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.service.BloodBankResponseResult;
import com.donorhealth.demo_health_assistant.service.BloodBankResponseService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Locale;

/**
 * Public, token-authenticated blood bank response endpoints. GET only previews;
 * the explicit POST is what records the decision.
 */
@Controller
public class BloodBankResponseController {

    private final BloodBankResponseService responseService;

    public BloodBankResponseController(
            BloodBankResponseService responseService) {
        this.responseService = responseService;
    }

    @GetMapping("/blood-bank/respond")
    public String showConfirmation(
            @RequestParam(name = "token", required = false) String token,
            @RequestParam(name = "action", required = false) String action,
            Model model,
            HttpServletResponse response) {

        preventCaching(response);

        BloodBankResponseResult result =
                responseService.preview(token, action);

        model.addAttribute("result", result);

        if (result.isConfirmationRequired()) {
            model.addAttribute("token", token);
            model.addAttribute(
                    "selectedAction",
                    action == null
                            ? ""
                            : action.trim().toUpperCase(Locale.ROOT));
            return "bloodbank/bloodbank-response-confirmation";
        }

        return "bloodbank/bloodbank-response-result";
    }

    @PostMapping("/blood-bank/respond")
    public String submitResponse(
            @RequestParam(name = "token", required = false) String token,
            @RequestParam(name = "action", required = false) String action,
            Model model,
            HttpServletResponse response) {

        preventCaching(response);

        BloodBankResponseResult result =
                responseService.respond(token, action);

        model.addAttribute("result", result);

        return "bloodbank/bloodbank-response-result";
    }

    private void preventCaching(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Referrer-Policy", "no-referrer");
    }
}
