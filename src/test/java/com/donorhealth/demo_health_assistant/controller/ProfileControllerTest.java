package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.DonorProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProfileControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DonorProfileService donorProfileService;

    private User testUser() {
        User user = new User();
        user.setId(1L);
        user.setName("Test Donor");
        user.setPhone("9876543210");
        user.setEmail("donor@example.com");
        user.setPasswordHash("$2a$10$hash");
        user.setRole("INDIVIDUAL");
        user.setGovIdNumber("GOV123");
        user.setVerified(true);
        user.setReliabilityScore(80);
        user.setBloodGroup("A+");
        user.setLocation("Chennai");
        return user;
    }

    private org.springframework.security.core.Authentication principalAuthentication() {
        UserPrincipal principal = new UserPrincipal(testUser());
        return new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
    }

    @Test
    void profileLoadsForAuthenticatedUser() throws Exception {
        when(donorProfileService.getProfile(anyLong())).thenReturn(testUser());

        mockMvc.perform(get("/profile")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication())))
                .andExpect(status().isOk())
                .andExpect(view().name("profile"))
                .andExpect(model().attributeExists("user"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Test Donor")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("A+")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Chennai")));
    }

    @Test
    void profileDoesNotExposeSensitiveData() throws Exception {
        when(donorProfileService.getProfile(anyLong())).thenReturn(testUser());

        mockMvc.perform(get("/profile")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication())))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("passwordHash"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("GOV123"))));
    }

    @Test
    void profileEditLoadsForAuthenticatedUser() throws Exception {
        when(donorProfileService.getProfile(anyLong())).thenReturn(testUser());

        mockMvc.perform(get("/profile/edit")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication())))
                .andExpect(status().isOk())
                .andExpect(view().name("profile-edit"))
                .andExpect(model().attributeExists("profileUpdateRequest"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("A+")));
    }

    @Test
    void profileUpdateWithInvalidDataShowsValidationErrors() throws Exception {
        mockMvc.perform(post("/profile")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication()))
                        .with(csrf())
                        .param("bloodGroup", "Z+")
                        .param("location", ""))
                .andExpect(status().isOk())
                .andExpect(view().name("profile-edit"))
                .andExpect(model().attributeHasErrors("profileUpdateRequest"));
    }

    @Test
    void unauthenticatedProfileRequestRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/profile"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void unauthenticatedProfileEditRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/profile/edit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }
}