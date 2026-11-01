package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.BloodBankMatchFilter;
import com.donorhealth.demo_health_assistant.dto.BloodBankMatchView;
import com.donorhealth.demo_health_assistant.dto.BloodGroupAvailability;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.OrganizationProfileRepository;
import com.donorhealth.demo_health_assistant.security.UserPrincipal;
import com.donorhealth.demo_health_assistant.service.HospitalRequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class HospitalRequestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HospitalRequestService hospitalRequestService;

    @MockitoBean
    private OrganizationProfileRepository organizationProfileRepository;

    @Test
    void matchingPageLoadsWithEmptyResultState() throws Exception {

        User hospitalUser = user();
        BloodRequest request = hospitalRequest();

        when(hospitalRequestService.getHospitalRequest(1L, hospitalUser))
                .thenReturn(request);
        when(hospitalRequestService.getMatchViews(
                eq(request), any(User.class), any(BloodBankMatchFilter.class)))
                .thenReturn(List.of());

        mockMvc.perform(get("/hospital/requests/{id}/matching", 1L)
                        .with(authentication(tokenFor(hospitalUser))))
                .andExpect(status().isOk())
                .andExpect(view().name("hospital/matching-blood-banks"))
                .andExpect(model().attributeExists("request"))
                .andExpect(model().attributeExists("matches"))
                .andExpect(content().string(containsString("Matching blood banks")))
                .andExpect(content().string(
                        containsString("No blood bank currently matches this request")));
    }

    @Test
    void matchingPageLoadsWithMatches() throws Exception {

        User hospitalUser = user();
        BloodRequest request = hospitalRequest();

        when(hospitalRequestService.getHospitalRequest(1L, hospitalUser))
                .thenReturn(request);
        when(hospitalRequestService.getMatchViews(
                eq(request), any(User.class), any(BloodBankMatchFilter.class)))
                .thenReturn(List.of(match()));

        mockMvc.perform(get("/hospital/requests/{id}/matching", 1L)
                        .with(authentication(tokenFor(hospitalUser))))
                .andExpect(status().isOk())
                .andExpect(view().name("hospital/matching-blood-banks"))
                .andExpect(content().string(containsString("Life Blood Bank")));
    }

    @Test
    void fulfillmentStatusPageLoads() throws Exception {

        User hospitalUser = user();
        BloodRequest request = hospitalRequest();

        when(hospitalRequestService.getHospitalRequest(1L, hospitalUser))
                .thenReturn(request);
        when(hospitalRequestService.getFulfillments(request))
                .thenReturn(List.of());

        mockMvc.perform(get("/hospital/requests/{id}/fulfillment", 1L)
                        .with(authentication(tokenFor(hospitalUser))))
                .andExpect(status().isOk())
                .andExpect(view().name("hospital/request-fulfillment-status"))
                .andExpect(content().string(containsString("Fulfillment status")));
    }

    private UsernamePasswordAuthenticationToken tokenFor(User user) {
        UserPrincipal principal = new UserPrincipal(user);
        return new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
    }

    private User user() {
        User user = new User();
        user.setId(7L);
        user.setName("City Hospital");
        user.setPhone("+919876543210");
        user.setEmail("hospital@example.com");
        user.setPasswordHash("hash");
        user.setRole("HOSPITAL");
        user.setVerified(true);
        user.setEmailVerified(true);
        return user;
    }

    private BloodRequest hospitalRequest() {
        BloodRequest request = new BloodRequest();
        request.setId(1L);
        request.setPatientName("Ward 4");
        request.setBloodGroup("O+");
        request.setUnitsNeeded(5);
        request.setHospitalName("City Hospital");
        request.setHospitalAddress("1 Main Road");
        request.setCity("Chennai");
        request.setContactNumber("9876543210");
        request.setProofFilePath("hospital-request");
        request.setStatus(RequestStatus.MATCHING);
        request.setUrgency(RequestUrgency.URGENT);
        request.setRequiredDate(LocalDate.now().plusDays(2));
        request.setRequiredTime(LocalTime.of(10, 0));
        return request;
    }

    private BloodBankMatchView match() {
        return new BloodBankMatchView(
                10L,
                2L,
                "Life Blood Bank",
                "Chennai",
                "1 Main Road",
                2.4,
                false,
                "FULL",
                FulfillmentStatus.PENDING,
                DeliveryStatus.PENDING,
                5,
                List.of(new BloodGroupAvailability("O+", 5, 5)));
    }
}
