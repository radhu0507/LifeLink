package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class OtpService {

    private static final int OTP_LENGTH = 6;
    private static final int EXPIRY_MINUTES = 10;
    private final SecureRandom random = new SecureRandom();

    private final UserRepository userRepository;
    private final EmailService emailService;

    public OtpService(UserRepository userRepository, EmailService emailService) {
        this.userRepository = userRepository;
        this.emailService = emailService;
    }

    /**
     * Generates a fresh OTP, saves it on the user with an expiry time, and emails it.
     */
    @Transactional
    public void generateAndSendOtp(User user) {
        String otp = generateSixDigitCode();
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(EXPIRY_MINUTES));
        userRepository.save(user);

        emailService.sendOtpEmail(user.getEmail(), user.getName(), otp);
    }

    /**
     * Checks the submitted code against what's stored for this email.
     * Throws OtpVerificationException with a user-facing message if invalid.
     */
    @Transactional
    public void verifyOtp(String email, String submittedOtp) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new OtpVerificationException("No account found for that email."));

        if (user.isEmailVerified()) {
            return; // already verified, nothing to do
        }

        if (user.getOtpCode() == null || user.getOtpExpiry() == null) {
            throw new OtpVerificationException("No code was requested. Click resend to get a new one.");
        }

        if (LocalDateTime.now().isAfter(user.getOtpExpiry())) {
            throw new OtpVerificationException("That code expired. Click resend to get a new one.");
        }

        if (!user.getOtpCode().equals(submittedOtp.trim())) {
            throw new OtpVerificationException("Incorrect code. Please try again.");
        }

        user.setEmailVerified(true);
        user.setOtpCode(null);
        user.setOtpExpiry(null);
        userRepository.save(user);
    }

    private String generateSixDigitCode() {
        int code = 100000 + random.nextInt(900000); // always 6 digits, no leading zero issue
        return String.valueOf(code);
    }
}
