package com.donorhealth.demo_health_assistant.controller;

import com.donorhealth.demo_health_assistant.model.ResponseStatus;
import com.donorhealth.demo_health_assistant.service.DonorResponseResult;
import com.donorhealth.demo_health_assistant.service.DonorResponseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class DonorResponseControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DonorResponseService donorResponseService;

    private DonorResponseResult pending() {
        return new DonorResponseResult(
                DonorResponseResult.State.PENDING_CONFIRMATION,
                "BR-000007",
                "O+",
                2,
                "City Hospital",
                "Chennai",
                null);
    }

    private DonorResponseResult result(
            DonorResponseResult.State state,
            ResponseStatus existingStatus) {

        return new DonorResponseResult(
                state,
                "BR-000007",
                "O+",
                2,
                "City Hospital",
                "Chennai",
                existingStatus);
    }

    @Test
    void get_withPendingTokenShowsConfirmationWithoutRecordingResponse()
            throws Exception {

        when(donorResponseService.preview("token-1", "YES"))
                .thenReturn(pending());

        mockMvc.perform(get("/donor/respond")
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isOk())
                .andExpect(view().name("donor-response-confirm"))
                .andExpect(model().attribute("token", "token-1"))
                .andExpect(model().attribute("selectedAction", "YES"))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString(
                                "Confirm your response")))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("BR-000007")))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("O+")))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString(
                                "name=\"_csrf\"")));

        verify(donorResponseService).preview("token-1", "YES");
    }

    @Test
    void get_isPubliclyAccessibleWithoutLogin() throws Exception {
        when(donorResponseService.preview(any(), any()))
                .thenReturn(pending());

        mockMvc.perform(get("/donor/respond")
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isOk());
    }

    @Test
    void get_withInvalidTokenShowsResultPage() throws Exception {
        when(donorResponseService.preview(any(), any()))
                .thenReturn(DonorResponseResult.invalid());

        mockMvc.perform(get("/donor/respond")
                        .param("token", "bad")
                        .param("action", "YES"))
                .andExpect(status().isOk())
                .andExpect(view().name("donor-response-result"))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString(
                                "This link is not valid")));
    }

    @Test
    void get_setsNoStoreCacheHeaders() throws Exception {
        when(donorResponseService.preview(any(), any()))
                .thenReturn(pending());

        mockMvc.perform(get("/donor/respond")
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(header().string(
                        "Cache-Control",
                        org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void post_yesShowsAcceptedResult() throws Exception {
        when(donorResponseService.respond("token-1", "YES"))
                .thenReturn(result(
                        DonorResponseResult.State.ACCEPTED,
                        ResponseStatus.ACCEPTED));

        mockMvc.perform(post("/donor/respond")
                        .with(csrf())
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isOk())
                .andExpect(view().name("donor-response-result"))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString(
                                "Thank you for responding")))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("BR-000007")));
    }

    @Test
    void post_noShowsDeclinedResult() throws Exception {
        when(donorResponseService.respond("token-1", "NO"))
                .thenReturn(result(
                        DonorResponseResult.State.DECLINED,
                        ResponseStatus.DECLINED));

        mockMvc.perform(post("/donor/respond")
                        .with(csrf())
                        .param("token", "token-1")
                        .param("action", "NO"))
                .andExpect(status().isOk())
                .andExpect(view().name("donor-response-result"))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString(
                                "Your response has been recorded")));
    }

    @Test
    void post_alreadyRespondedShowsExistingStatus() throws Exception {
        when(donorResponseService.respond("token-1", "NO"))
                .thenReturn(result(
                        DonorResponseResult.State.ALREADY_RESPONDED,
                        ResponseStatus.ACCEPTED));

        mockMvc.perform(post("/donor/respond")
                        .with(csrf())
                        .param("token", "token-1")
                        .param("action", "NO"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString(
                                "already submitted your response")))
                .andExpect(content().string(
                        org.hamcrest.Matchers.containsString("ACCEPTED")));
    }

    @Test
    void post_withoutCsrfTokenIsRejected() throws Exception {
        mockMvc.perform(post("/donor/respond")
                        .param("token", "token-1")
                        .param("action", "YES"))
                .andExpect(status().isForbidden());
    }
}
