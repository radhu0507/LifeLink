
package com.donorhealth.demo_health_assistant.security;

import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.DonorProfileRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationSuccessHandler
        implements AuthenticationSuccessHandler {

    private final DonorProfileRepository donorProfileRepository;

    public CustomAuthenticationSuccessHandler(
            DonorProfileRepository donorProfileRepository) {
        this.donorProfileRepository = donorProfileRepository;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException, ServletException {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        if (isAdmin) {
            response.sendRedirect("/admin/reports");
            return;
        }

        boolean isHospital = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_HOSPITAL"));

        if (isHospital) {
            response.sendRedirect("/hospital/requests");
            return;
        }

        Object principalObject = authentication.getPrincipal();

        if (principalObject instanceof UserPrincipal principal) {
            User user = principal.getUser();

            if ("INDIVIDUAL".equalsIgnoreCase(user.getRole())) {
                boolean onboardingCompleted =
                        donorProfileRepository.findByUserId(user.getId())
                                .map(profile -> profile.isOnboardingCompleted())
                                .orElse(false);

                if (!onboardingCompleted) {
                    response.sendRedirect("/donor/onboarding");
                    return;
                }
            }
        }

        response.sendRedirect("/");
    }
}
