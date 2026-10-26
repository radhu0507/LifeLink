
package com.donorhealth.demo_health_assistant.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromAddress;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendOtpEmail(
            String toEmail,
            String recipientName,
            String otp) {

        System.out.println("[OTP DEBUG] Attempting to send email.");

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
                            + "— LifeLink"
            );

            mailSender.send(message);

            System.out.println(
                    "[OTP DEBUG] Email send completed without an exception."
            );

        } catch (MailException e) {
            System.err.println(
                    "[OTP DEBUG] Failed to send OTP email."
            );
            e.printStackTrace();
            throw e;
        }
    }
}
