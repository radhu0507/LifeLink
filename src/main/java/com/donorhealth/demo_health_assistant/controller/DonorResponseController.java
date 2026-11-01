package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.service.DonorResponseResult;
import com.donorhealth.demo_health_assistant.service.DonorResponseService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Locale;

/**
 * Public, token-authenticated donor response endpoints.
 *
 * <p>The email link only displays a confirmation page (GET). The response is
 * applied by an explicit confirmation POST, which prevents email security
 * scanners from accepting or declining on the donor's behalf.</p>
 */
@Controller
public class DonorResponseController {

    private final DonorResponseService donorResponseService;

    public DonorResponseController(
            DonorResponseService donorResponseService) {
        this.donorResponseService = donorResponseService;
    }

    @GetMapping("/donor/respond")
    public String showConfirmation(
            @RequestParam(name = "token", required = false) String token,
            @RequestParam(name = "action", required = false) String action,
            Model model,
            HttpServletResponse response) {

        preventCaching(response);

        DonorResponseResult result =
                donorResponseService.preview(token, action);

        model.addAttribute("result", result);

        if (result.isConfirmationRequired()) {
            model.addAttribute("token", token);
            model.addAttribute(
                    "selectedAction",
                    action == null
                            ? ""
                            : action.trim().toUpperCase(Locale.ROOT));
            return "donor-response-confirm";
        }

        return "donor-response-result";
    }

    @PostMapping("/donor/respond")
    public String submitResponse(
            @RequestParam(name = "token", required = false) String token,
            @RequestParam(name = "action", required = false) String action,
            Model model,
            HttpServletResponse response) {

        preventCaching(response);

        DonorResponseResult result =
                donorResponseService.respond(token, action);

        model.addAttribute("result", result);

        return "donor-response-result";
    }

    private void preventCaching(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Referrer-Policy", "no-referrer");
    }
}
