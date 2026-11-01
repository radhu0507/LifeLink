package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorAlertEmail;
import com.donorhealth.demo_health_assistant.dto.BloodBankEmailAlert;
import com.donorhealth.demo_health_assistant.dto.BloodGroupAvailability;
import com.donorhealth.demo_health_assistant.dto.BloodBankResponseEvent;
import com.donorhealth.demo_health_assistant.dto.FulfillmentConfirmedEvent;
import com.donorhealth.demo_health_assistant.dto.BloodGroupQuantity;
import com.donorhealth.demo_health_assistant.dto.HospitalRequestSubmittedEvent;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.LocalDateTime;
import java.util.Properties;
import java.util.List;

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

    @Test
    void sendBloodBankRequestEmailIncludesRequestDetailsAndSecureActions() {
        BloodBankEmailAlert alert = new BloodBankEmailAlert(
                11L,
                "bank@example.test",
                "Life Blood Bank",
                "HR-000011",
                "City Hospital",
                "1 Main Road",
                "Chennai",
                "+910000000000",
                "hospital@example.test",
                com.donorhealth.demo_health_assistant.model.RequestUrgency.CRITICAL,
                java.util.List.of(new BloodGroupAvailability("O+", 3, 2)),
                "private-token",
                LocalDateTime.of(2026, 11, 3, 10, 0));

        emailService.sendBloodBankRequestEmail(alert);

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        SimpleMailMessage message = messageCaptor.getValue();
        assertArrayEquals(new String[] {"bank@example.test"}, message.getTo());
        assertTrue(message.getText().contains("City Hospital"));
        assertTrue(message.getText().contains("O+: 3 unit(s)"));
        assertTrue(message.getText().contains("Total required units: 3"));
        assertTrue(message.getText().contains("CRITICAL"));
        assertTrue(message.getText().contains("+910000000000"));
        assertTrue(message.getText().contains("hospital@example.test"));
        assertTrue(message.getText().contains(
                "https://lifelink.test/blood-bank/respond?token=private-token&action=YES"));
        assertTrue(message.getText().contains(
                "https://lifelink.test/blood-bank/respond?token=private-token&action=NO"));
    }

    @Test
    void sendBloodBankConfirmationEmailIncludesAppointmentAndHospitalContact() {
        FulfillmentConfirmedEvent event = new FulfillmentConfirmedEvent(
                17L,
                "HR-000017",
                "City Hospital",
                "1 Main Road",
                "Chennai",
                "+910000000000",
                "hospital@example.test",
                "Life Blood Bank",
                "bank@example.test",
                "2 Market Street",
                "Chennai",
                "O+:2",
                2,
                LocalDateTime.of(2026, 11, 5, 10, 30),
                "Keep cold chain ready.");

        emailService.sendBloodBankConfirmationEmail(event);

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        SimpleMailMessage message = messageCaptor.getValue();
        assertArrayEquals(new String[] {"bank@example.test"}, message.getTo());
        assertTrue(message.getText().contains("City Hospital"));
        assertTrue(message.getText().contains("1 Main Road, Chennai"));
        assertTrue(message.getText().contains("+910000000000"));
        assertTrue(message.getText().contains("hospital@example.test"));
        assertTrue(message.getText().contains("05 Nov 2026, 10:30 AM"));
    }

    @Test
    void responseEmailsNotifyAdminsAndHospital() {
        BloodBankResponseEvent event = new BloodBankResponseEvent(
                java.util.List.of("admin1@example.test", "admin2@example.test"),
                "HR-000018",
                "City Hospital",
                "hospital@example.test",
                "Life Blood Bank",
                "ACCEPTED",
                2);

        emailService.sendAdminBloodBankResponseEmail(event);
        emailService.sendHospitalBloodBankProgressEmail(event);

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(2)).send(messageCaptor.capture());
        List<SimpleMailMessage> messages = messageCaptor.getAllValues();
        assertArrayEquals(
                new String[] {"admin1@example.test", "admin2@example.test"},
                messages.get(0).getTo());
        assertTrue(messages.get(0).getText().contains("ACCEPTED"));
        assertArrayEquals(
                new String[] {"hospital@example.test"},
                messages.get(1).getTo());
        assertTrue(messages.get(1).getText().contains("awaiting administrator"));
    }

    @Test
    void hospitalMatchingResultsEmailIncludesNoMatchProgress() {
        HospitalRequestSubmittedEvent event = new HospitalRequestSubmittedEvent(
                19L,
                "HR-000019",
                "City Hospital",
                "1 Main Road",
                "Chennai",
                "+910000000000",
                "hospital@example.test",
                com.donorhealth.demo_health_assistant.model.RequestUrgency.NORMAL,
                List.of(new BloodGroupQuantity("AB-", 2)),
                List.of());

        emailService.sendHospitalMatchingResultsEmail(event);

        ArgumentCaptor<SimpleMailMessage> messageCaptor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(messageCaptor.capture());
        assertArrayEquals(
                new String[] {"hospital@example.test"},
                messageCaptor.getValue().getTo());
        assertTrue(messageCaptor.getValue().getText().contains("HR-000019"));
        assertTrue(messageCaptor.getValue().getText().contains(
                "No matching blood banks were found"));
        assertTrue(messageCaptor.getValue().getText().contains(
                "fulfillment progresses"));
    }
}
