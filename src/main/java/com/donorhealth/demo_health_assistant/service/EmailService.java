package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorAlertEmail;
import com.donorhealth.demo_health_assistant.dto.BloodBankEmailAlert;
import com.donorhealth.demo_health_assistant.dto.BloodBankResponseEvent;
import com.donorhealth.demo_health_assistant.dto.BloodGroupAvailability;
import com.donorhealth.demo_health_assistant.dto.BloodGroupQuantity;
import com.donorhealth.demo_health_assistant.dto.FulfillmentConfirmedEvent;
import com.donorhealth.demo_health_assistant.dto.HospitalRequestSubmittedEvent;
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

    /**
     * Plain-text confirmation to the requesting hospital after an admin
     * confirms a blood bank appointment.
     */
    public void sendHospitalFulfillmentEmail(
            FulfillmentConfirmedEvent event) {

        String appointment = event.appointmentAt() == null
                ? "To be arranged"
                : EXPIRY_FORMAT.format(event.appointmentAt());

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(event.hospitalEmail());
            message.setSubject(
                    "LifeLink request " + event.requestReference()
                            + " confirmed by " + event.bloodBankName());

            message.setText(
                    "Hello " + event.hospitalName() + ",\n\n"
                            + event.bloodBankName()
                            + " has accepted your blood request "
                            + event.requestReference() + ".\n\n"
                            + "Confirmed units: " + event.unitsConfirmed()
                            + " (" + event.bloodGroups() + ")\n"
                            + "Appointment: " + appointment + "\n"
                            + (event.adminNotes() == null
                                    || event.adminNotes().isBlank()
                                    ? ""
                                    : "Administrator notes: "
                                            + event.adminNotes() + "\n")
                            + "\nPlease arrive on time and bring the request "
                            + "reference. The units are reserved for you.\n\n"
                            + "LifeLink");

            mailSender.send(message);

        } catch (MailException e) {
            throw new IllegalStateException(
                    "Unable to send hospital fulfillment email for "
                            + event.requestReference(), e);
        }
    }

    public void sendBloodBankRequestEmail(BloodBankEmailAlert alert) {
        String items = alert.requiredItems().stream()
                .map(item -> item.getBloodGroup() + ": "
                        + item.getUnitsRequired() + " unit(s)")
                .reduce((first, second) -> first + "\n" + second)
                .orElse("No blood units specified");
        String expiresAt = alert.expiresAt() == null
                ? "Not specified"
                : EXPIRY_FORMAT.format(alert.expiresAt());

        String body = "Hello " + safeName(alert.bankName()) + ",\n\n"
                + "A hospital blood request matches your available inventory.\n\n"
                + "Request: " + alert.requestReference() + "\n"
                + "Hospital: " + alert.hospitalName() + "\n"
                + "Address: " + alert.hospitalAddress() + ", "
                + alert.hospitalCity() + "\n"
                + "Required blood groups and units:\n" + items + "\n"
                + "Total required units: " + alert.requiredItems().stream()
                        .mapToInt(BloodGroupAvailability::getUnitsRequired)
                        .sum() + "\n"
                + "Urgency: " + alert.urgency() + "\n"
                + "Hospital contact phone: " + alert.hospitalPhone() + "\n"
                + "Hospital contact email: " + alert.hospitalEmail() + "\n\n"
                + "Accept: " + bloodBankActionUrl(alert.rawToken(), "YES") + "\n"
                + "Decline: " + bloodBankActionUrl(alert.rawToken(), "NO") + "\n\n"
                + "Opening either link displays a confirmation page. Your "
                + "response is recorded only after you submit that page.\n"
                + "Respond before: " + expiresAt + "\n\nLifeLink";

        sendTextEmail(
                alert.bankEmail(),
                "Blood request " + alert.requestReference()
                        + " - response requested",
                body,
                "blood bank request " + alert.requestReference());
    }

    public void sendHospitalMatchingResultsEmail(
            HospitalRequestSubmittedEvent event) {
        if (event.hospitalEmail() == null || event.hospitalEmail().isBlank()) {
            return;
        }

        String matchingBanks = event.alerts().isEmpty()
                ? "No matching blood banks were found at this time."
                : event.alerts().stream()
                        .map(alert -> "- " + alert.bankName())
                        .reduce((first, second) -> first + "\n" + second)
                        .orElse("");
        String requestedItems = event.requestedItems().stream()
                .map(item -> item.bloodGroup() + ": " + item.units() + " unit(s)")
                .reduce((first, second) -> first + "\n" + second)
                .orElse("No blood units specified");
        int totalUnits = event.requestedItems().stream()
                .mapToInt(BloodGroupQuantity::units)
                .sum();
        String body = "Hello " + event.hospitalName() + ",\n\n"
                + "Your blood request " + event.requestReference()
                + " has been matched against nearby blood bank inventory.\n"
                + "Required blood groups and units:\n" + requestedItems + "\n"
                + "Total required units: " + totalUnits + "\n"
                + "Urgency: " + event.urgency() + "\n"
                + "Matching banks: " + event.alerts().size() + "\n"
                + matchingBanks + "\n\n"
                + "We will email you as blood banks respond and as "
                + "fulfillment progresses.\n\nLifeLink";

        sendTextEmail(
                event.hospitalEmail(),
                "LifeLink matching results for " + event.requestReference(),
                body,
                "hospital matching results " + event.requestReference());
    }

    public void sendAdminBloodBankResponseEmail(BloodBankResponseEvent event) {
        String body = "Blood bank response received for request "
                + event.requestReference() + ".\n\n"
                + "Hospital: " + event.hospitalName() + "\n"
                + "Blood bank: " + event.bankName() + "\n"
                + "Response: " + event.decision() + "\n"
                + "Units offered: " + event.unitsOffered() + "\n\n"
                + "Review the request in the LifeLink admin dashboard.";
        if (event.adminEmails().isEmpty()) {
            throw new IllegalStateException(
                    "No administrator email recipients are configured.");
        }
        sendTextEmail(
                event.adminEmails().toArray(String[]::new),
                "Blood bank " + event.decision().toLowerCase(Locale.ROOT)
                        + " request " + event.requestReference(),
                body,
                "admin notification " + event.requestReference());
    }

    public void sendHospitalBloodBankProgressEmail(
            BloodBankResponseEvent event) {
        if (event.hospitalEmail() == null
                || event.hospitalEmail().isBlank()) {
            return;
        }
        String hospitalBody = "Hello " + event.hospitalName() + ",\n\n"
                + event.bankName() + " has "
                + event.decision().toLowerCase(Locale.ROOT)
                + " your request " + event.requestReference() + ".\n"
                + (event.decision().equals("ACCEPTED")
                        ? "The accepted offer is awaiting administrator "
                                + "review and appointment confirmation."
                        : "We are continuing to track other responses.")
                + "\n\nLifeLink";
        sendTextEmail(
                event.hospitalEmail(),
                "LifeLink request progress " + event.requestReference(),
                hospitalBody,
                "hospital progress " + event.requestReference());
    }

    public void sendBloodBankConfirmationEmail(
            FulfillmentConfirmedEvent event) {
        String appointment = event.appointmentAt() == null
                ? "To be arranged"
                : EXPIRY_FORMAT.format(event.appointmentAt());
        String body = "Hello " + event.bloodBankName() + ",\n\n"
                + "Your offer for request " + event.requestReference()
                + " has been accepted by an administrator.\n\n"
                + "Hospital: " + event.hospitalName() + "\n"
                + "Address: " + event.hospitalAddress() + ", "
                + event.hospitalCity() + "\n"
                + "Hospital contact phone: " + event.hospitalPhone() + "\n"
                + "Hospital contact email: " + event.hospitalEmail() + "\n"
                + "Confirmed units: " + event.unitsConfirmed() + " ("
                + event.bloodGroups() + ")\n"
                + "Appointment date and time: " + appointment + "\n"
                + (event.adminNotes() == null || event.adminNotes().isBlank()
                        ? ""
                        : "Administrator notes: " + event.adminNotes() + "\n")
                + "\nPlease prepare the reserved units for the appointment.\n\n"
                + "LifeLink";

        sendTextEmail(
                event.bloodBankEmail(),
                "LifeLink request " + event.requestReference()
                        + " confirmed by administrator",
                body,
                "blood bank confirmation " + event.requestReference());
    }

    private void sendTextEmail(
            String to,
            String subject,
            String text,
            String context) {
        sendTextEmail(new String[] {to}, subject, text, context);
    }

    private void sendTextEmail(
            String[] recipients,
            String subject,
            String text,
            String context) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(recipients);
            message.setSubject(subject.replaceAll("[\\r\\n]+", " "));
            message.setText(text);
            mailSender.send(message);
        } catch (MailException e) {
            throw new IllegalStateException("Unable to send " + context, e);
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

    private String bloodBankActionUrl(String rawToken, String action) {
        return UriComponentsBuilder.fromUriString(baseUrl)
                .path("/blood-bank/respond")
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
