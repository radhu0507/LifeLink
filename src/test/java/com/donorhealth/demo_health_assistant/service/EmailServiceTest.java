package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorAlertEmail;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.LocalDateTime;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class EmailServiceTest {

    private JavaMailSender mailSender;
    private TemplateEngine templateEngine;
    private EmailService emailService;

    @BeforeEach
    void setUp() {
        mailSender = mock(JavaMailSender.class);
        templateEngine = mock(TemplateEngine.class);
        emailService = new EmailService(
                mailSender,
                templateEngine,
                "sender@lifelink.test",
                "https://lifelink.test/");

        when(templateEngine.process(eq("emails/donor-call-email"), any(Context.class)))
                .thenReturn("<html><body>Donor call</body></html>");
        when(mailSender.createMimeMessage())
                .thenReturn(new MimeMessage(Session.getInstance(new Properties())));
    }

    private DonorAlertEmail alert() {
        return new DonorAlertEmail(
                99L,
                "donor@example.com",
                "Alice",
                "Patient One",
                "O+",
                2,
                "City Hospital",
                "Chennai",
                "URGENT",
                "BR-000001",
                "raw-token",
                LocalDateTime.of(2026, 9, 3, 10, 0));
    }

    @Test
    void sendDonorCallEmail_rendersTemplateAndSendsHtmlMessage() throws Exception {
        emailService.sendDonorCallEmail(alert());

        ArgumentCaptor<MimeMessage> messageCaptor =
                ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(messageCaptor.capture());

        MimeMessage message = messageCaptor.getValue();
        message.saveChanges();

        assertEquals("sender@lifelink.test",
                message.getFrom()[0].toString());
        assertEquals("donor@example.com",
                message.getAllRecipients()[0].toString());
        assertTrue(message.getSubject().contains("BR-000001"));
        assertTrue(message.getSubject().contains("O+"));
        assertTrue(message.getSubject().contains("City Hospital"));
        assertTrue(message.getContent().toString().contains("Donor call"));
        assertTrue(message.getContentType().contains("text/html"));
    }

    @Test
    void sendDonorCallEmail_buildsEscapedYesAndNoActionUrls() {
        emailService.sendDonorCallEmail(alert());

        ArgumentCaptor<Context> contextCaptor =
                ArgumentCaptor.forClass(Context.class);
        verify(templateEngine).process(
                eq("emails/donor-call-email"),
                contextCaptor.capture());

        Context context = contextCaptor.getValue();
        assertEquals(
                "https://lifelink.test/donor/respond?token=raw-token&action=YES",
                context.getVariable("yesUrl"));
        assertEquals(
                "https://lifelink.test/donor/respond?token=raw-token&action=NO",
                context.getVariable("noUrl"));
        assertEquals("Alice", context.getVariable("donorName"));
        assertEquals("BR-000001", context.getVariable("requestReference"));
        assertEquals("URGENT", context.getVariable("urgency"));
    }

    @Test
    void sendDonorCallEmail_wrapsMailFailure() {
        doThrow(new MailSendException("SMTP down"))
                .when(mailSender).send(any(MimeMessage.class));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> emailService.sendDonorCallEmail(alert()));

        assertTrue(exception.getMessage().contains("notification 99"));
    }

    @Test
    void sendDonorCallEmail_usesSafeFallbackForMissingDonorName() {
        DonorAlertEmail alert = new DonorAlertEmail(
                100L,
                "donor@example.com",
                null,
                "Patient One",
                "O+",
                1,
                "City Hospital",
                "Chennai",
                "NORMAL",
                "BR-000002",
                "raw-token-2",
                LocalDateTime.of(2026, 9, 3, 10, 0));

        emailService.sendDonorCallEmail(alert);

        ArgumentCaptor<Context> contextCaptor =
                ArgumentCaptor.forClass(Context.class);
        verify(templateEngine).process(
                eq("emails/donor-call-email"),
                contextCaptor.capture());

        assertEquals("Donor", contextCaptor.getValue().getVariable("donorName"));
    }
}
