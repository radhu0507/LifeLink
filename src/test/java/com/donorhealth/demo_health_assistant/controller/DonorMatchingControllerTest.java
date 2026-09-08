package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.dto.DonorSearchRequest;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.DonorMatchingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DonorMatchingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DonorMatchingService donorMatchingService;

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

    private List<DonorMatch> sampleMatches() {
        return List.of(
                new DonorMatch(10L, "Alice", "O+", "Chennai", 0L, LocalDate.of(2026, 8, 1), 80),
                new DonorMatch(11L, "Bob", "A-", "Chennai", 0L, LocalDate.of(2026, 3, 1), 0));
    }

    @Test
    void matchingPageLoadsForAuthenticatedUser() throws Exception {
        mockMvc.perform(get("/matching")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication())))
                .andExpect(status().isOk())
                .andExpect(view().name("matching"))
                .andExpect(model().attributeExists("searchRequest"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Find Donors")));
    }

    @Test
    void matchingResultsRenderForAuthenticatedUser() throws Exception {
        when(donorMatchingService.findEligibleDonors(any(DonorSearchRequest.class)))
                .thenReturn(sampleMatches());

        mockMvc.perform(get("/matching/results")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication()))
                        .param("bloodGroup", "A+")
                        .param("location", "Chennai"))
                .andExpect(status().isOk())
                .andExpect(view().name("matching"))
                .andExpect(model().attributeExists("matches"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Alice")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Bob")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Eligible now")));
    }

    @Test
    void matchingResultsDisplayReliabilityScore() throws Exception {
        when(donorMatchingService.findEligibleDonors(any(DonorSearchRequest.class)))
                .thenReturn(sampleMatches());

        mockMvc.perform(get("/matching/results")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication()))
                        .param("bloodGroup", "A+")
                        .param("location", "Chennai"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("80/100")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No donation history")));
    }

    @Test
    void zeroReliabilityDisplaysUnratedLabelNotZero() throws Exception {
        when(donorMatchingService.findEligibleDonors(any(DonorSearchRequest.class)))
                .thenReturn(List.of(
                        new DonorMatch(11L, "Bob", "A-", "Chennai", 0L, null, 0)));

        mockMvc.perform(get("/matching/results")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication()))
                        .param("bloodGroup", "A+")
                        .param("location", "Chennai"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No donation history")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("0/100"))));
    }

    @Test
    void matchingResultsDoNotExposeSensitiveData() throws Exception {
        when(donorMatchingService.findEligibleDonors(any(DonorSearchRequest.class)))
                .thenReturn(sampleMatches());

        mockMvc.perform(get("/matching/results")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication()))
                        .param("bloodGroup", "A+")
                        .param("location", "Chennai"))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("9876543210"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("donor@example.com"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("passwordHash"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("GOV123"))));
    }

    @Test
    void matchingResultsNoMatchesShowsEmptyMessage() throws Exception {
        when(donorMatchingService.findEligibleDonors(any(DonorSearchRequest.class)))
                .thenReturn(List.of());

        mockMvc.perform(get("/matching/results")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication()))
                        .param("bloodGroup", "A+")
                        .param("location", "Chennai"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No eligible donors found")));
    }

    @Test
    void missingBloodGroup_showsValidationError() throws Exception {
        mockMvc.perform(get("/matching/results")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication()))
                        .param("bloodGroup", "")
                        .param("location", "Chennai"))
                .andExpect(status().isOk())
                .andExpect(view().name("matching"))
                .andExpect(model().attributeHasErrors("searchRequest"));
    }

    @Test
    void invalidBloodGroup_showsValidationError() throws Exception {
        mockMvc.perform(get("/matching/results")
                        .with(SecurityMockMvcRequestPostProcessors.authentication(principalAuthentication()))
                        .param("bloodGroup", "Z+")
                        .param("location", "Chennai"))
                .andExpect(status().isOk())
                .andExpect(view().name("matching"))
                .andExpect(model().attributeHasErrors("searchRequest"));
    }

    @Test
    void unauthenticatedMatchingRedirectsToLogin() throws Exception {
        mockMvc.perform(get("/matching"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void unauthenticatedMatchingResultsRedirectToLogin() throws Exception {
        mockMvc.perform(get("/matching/results")
                        .param("bloodGroup", "A+")
                        .param("location", "Chennai"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }
}