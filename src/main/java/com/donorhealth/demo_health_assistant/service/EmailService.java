package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorAlertEmail;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

@Service
public class EmailService {

    private static final Logger log =
            LoggerFactory.getLogger(EmailService.class);

    private static final DateTimeFormatter EXPIRY_FORMAT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.ENGLISH);

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final String fromAddress;
    private final String baseUrl;

    public EmailService(
            JavaMailSender mailSender,
            TemplateEngine templateEngine,
            @Value("${spring.mail.username:no-reply@lifelink.local}")
            String fromAddress,
            @Value("${app.base-url:http://localhost:8080}")
            String baseUrl) {

        this.mailSender = mailSender;
        this.templateEngine = templateEngine;
        this.fromAddress = fromAddress;
        this.baseUrl = stripTrailingSlash(baseUrl);
    }

    public void sendOtpEmail(
            String toEmail,
            String recipientName,
            String otp) {

        try {
            SimpleMailMessage message = new SimpleMailMessage();

            message.setFrom(fromAddress);
            message.setTo(toEmail);
            message.setSubject("Your LifeLink verification code");

            message.setText(
                    "Hi " + recipientName + ",\n\n"
                            + "Your LifeLink verification code is: " + otp + "\n\n"
                            + "This code expires in 10 minutes. "
                            + "If you didn't request this, you can ignore this email.\n\n"
                            + "LifeLink"
            );

            mailSender.send(message);

        } catch (MailException e) {
            log.error("Failed to send OTP email.", e);
            throw e;
        }
    }

    /**
     * Sends one personalised HTML donor call-to-action email.
     *
     * @throws IllegalStateException when the template cannot be prepared or
     *                               the mail server rejects the message
     */
    public void sendDonorCallEmail(DonorAlertEmail alert) {

        String yesUrl = actionUrl(alert.rawToken(), "YES");
        String noUrl = actionUrl(alert.rawToken(), "NO");

        Context context = new Context(Locale.getDefault());
        context.setVariable("donorName", safeName(alert.donorName()));
        context.setVariable("patientName", alert.patientName());
        context.setVariable("bloodGroup", alert.bloodGroup());
        context.setVariable("units", alert.unitsNeeded());
        context.setVariable("hospitalName", alert.hospitalName());
        context.setVariable("city", alert.city());
        context.setVariable("urgency", alert.urgency());
        context.setVariable("requestReference", alert.requestReference());
        context.setVariable("yesUrl", yesUrl);
        context.setVariable("noUrl", noUrl);
        context.setVariable(
                "expiryTime",
                alert.expiresAt() == null
                        ? ""
                        : EXPIRY_FORMAT.format(alert.expiresAt()));

        String html = templateEngine.process(
                "emails/donor-call-email",
                context);

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper =
                    new MimeMessageHelper(message, false, "UTF-8");

            helper.setFrom(fromAddress);
            helper.setTo(alert.donorEmail());
            helper.setSubject(subjectFor(alert));
            helper.setText(html, true);

            mailSender.send(message);

        } catch (MessagingException | MailException e) {
            throw new IllegalStateException(
                    "Unable to send donor alert email for notification "
                            + alert.notificationId(),
                    e);
        }
    }

    private String subjectFor(DonorAlertEmail alert) {
        String subject = "LifeLink blood request " + alert.requestReference()
                + ": " + alert.bloodGroup()
                + " needed at " + alert.hospitalName();

        // Defensive: hospital names are user-supplied, so strip line breaks
        // that could otherwise be interpreted as extra mail headers.
        return subject.replaceAll("[\\r\\n]+", " ");
    }

    private String actionUrl(String rawToken, String action) {
        return UriComponentsBuilder.fromUriString(baseUrl)
                .path("/donor/respond")
                .queryParam("token", rawToken)
                .queryParam("action", action)
                .build()
                .encode()
                .toUriString();
    }

    private String safeName(String name) {
        return name == null || name.isBlank() ? "Donor" : name;
    }

    private String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "http://localhost:8080";
        }
        return url.replaceAll("/+$", "");
    }
}
