package com.donorhealth.demo_health_assistant.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DonorCallEmailTemplateTest {

    @Autowired
    private TemplateEngine templateEngine;

    @Test
    void templateRendersAllPersonalisedValuesAndActionLinks() {
        Context context = new Context();
        context.setVariable("donorName", "Alice");
        context.setVariable("patientName", "Patient One");
        context.setVariable("bloodGroup", "O+");
        context.setVariable("units", 2);
        context.setVariable("hospitalName", "City Hospital");
        context.setVariable("city", "Chennai");
        context.setVariable("urgency", "URGENT");
        context.setVariable("requestReference", "BR-000001");
        context.setVariable("yesUrl",
                "https://lifelink.test/donor/respond?token=raw-token&action=YES");
        context.setVariable("noUrl",
                "https://lifelink.test/donor/respond?token=raw-token&action=NO");
        context.setVariable("expiryTime", "03 Sep 2026, 10:00 AM");

        String html = templateEngine.process(
                "emails/donor-call-email",
                context);

        assertTrue(html.contains("Alice"));
        assertTrue(html.contains("Patient One"));
        assertTrue(html.contains("O+"));
        assertTrue(html.contains("City Hospital"));
        assertTrue(html.contains("Chennai"));
        assertTrue(html.contains("URGENT"));
        assertTrue(html.contains("BR-000001"));
        assertTrue(html.contains("token=raw-token"));
        assertTrue(html.contains("action=YES"));
        assertTrue(html.contains("action=NO"));
        assertTrue(html.contains("03 Sep 2026, 10:00 AM"));
        assertFalse(html.contains("<script"));
    }

    @Test
    void templateEscapesDonorControlledValues() {
        Context context = new Context();
        context.setVariable("donorName", "<script>alert(1)</script>");
        context.setVariable("patientName", "Patient");
        context.setVariable("bloodGroup", "O+");
        context.setVariable("units", 1);
        context.setVariable("hospitalName", "Hospital");
        context.setVariable("city", "City");
        context.setVariable("urgency", "NORMAL");
        context.setVariable("requestReference", "BR-000002");
        context.setVariable("yesUrl", "https://example.test/yes");
        context.setVariable("noUrl", "https://example.test/no");
        context.setVariable("expiryTime", LocalDateTime.now().toString());

        String html = templateEngine.process(
                "emails/donor-call-email",
                context);

        assertFalse(html.contains("<script>alert(1)</script>"));
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
    }
}
