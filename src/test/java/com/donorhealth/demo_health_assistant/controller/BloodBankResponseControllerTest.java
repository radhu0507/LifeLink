package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.dto.BloodGroupQuantity;
import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;
import com.donorhealth.demo_health_assistant.service.BloodBankResponseResult;
import com.donorhealth.demo_health_assistant.service.BloodBankResponseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class BloodBankResponseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BloodBankResponseService bloodBankResponseService;

    @Test
    void get_confirmationPageIsRenderedForPendingOffer() throws Exception {

        when(bloodBankResponseService.preview(eq("token-1"), eq("YES")))
                .thenReturn(pending());

        mockMvc.perform(get("/blood-bank/respond")
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isOk())
                .andExpect(view().name("bloodbank/bloodbank-response-confirmation"))
                .andExpect(model().attributeExists("result"))
                .andExpect(model().attribute("token", "token-1"))
                .andExpect(model().attribute("selectedAction", "YES"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("token-1")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("O+")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("5")));
    }

    @Test
    void get_confirmationPageIsPubliclyAccessibleWithoutLogin() throws Exception {

        when(bloodBankResponseService.preview(any(), any()))
                .thenReturn(pending());

        mockMvc.perform(get("/blood-bank/respond")
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isOk());
    }

    @Test
    void get_resultPageShowsAcceptedState() throws Exception {

        when(bloodBankResponseService.preview(eq("token-1"), eq("YES")))
                .thenReturn(accepted());

        mockMvc.perform(get("/blood-bank/respond")
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isOk())
                .andExpect(view().name("bloodbank/bloodbank-response-result"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Thank you for confirming")));
    }

    @Test
    void get_resultPageShowsInvalidState() throws Exception {

        when(bloodBankResponseService.preview(any(), any()))
                .thenReturn(BloodBankResponseResult.invalid());

        mockMvc.perform(get("/blood-bank/respond")
                        .param("token", "bad")
                        .param("action", "YES"))
                .andExpect(status().isOk())
                .andExpect(view().name("bloodbank/bloodbank-response-result"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("This link is not valid")));
    }

    @Test
    void post_responseRecordsDecisionAndShowsResult() throws Exception {

        when(bloodBankResponseService.respond(eq("token-1"), eq("YES")))
                .thenReturn(accepted());

        mockMvc.perform(post("/blood-bank/respond")
                        .with(csrf())
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isOk())
                .andExpect(view().name("bloodbank/bloodbank-response-result"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Thank you for confirming")));
    }

    @Test
    void post_responseWithoutCsrfTokenIsRejected() throws Exception {

        mockMvc.perform(post("/blood-bank/respond")
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isForbidden());
    }

    private BloodBankResponseResult pending() {
        return new BloodBankResponseResult(
                BloodBankResponseResult.State.PENDING_CONFIRMATION,
                "HR-000001",
                "City Hospital",
                "Chennai",
                RequestUrgency.URGENT,
                List.of(new BloodGroupQuantity("O+", 5)),
                "Life Blood Bank",
                5,
                FulfillmentStatus.PENDING,
                LocalDateTime.now().plusDays(1),
                "YES");
    }

    private BloodBankResponseResult accepted() {
        return new BloodBankResponseResult(
                BloodBankResponseResult.State.ACCEPTED,
                "HR-000001",
                "City Hospital",
                "Chennai",
                RequestUrgency.URGENT,
                List.of(new BloodGroupQuantity("O+", 5)),
                "Life Blood Bank",
                5,
                FulfillmentStatus.ACCEPTED,
                LocalDateTime.now().plusDays(1),
                "YES");
    }
}
