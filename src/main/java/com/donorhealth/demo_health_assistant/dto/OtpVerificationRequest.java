package com.donorhealth.demo_health_assistant.dto;

import jakarta.validation.constraints.NotBlank;

public class OtpVerificationRequest {

    @NotBlank
    private String email;

    @NotBlank(message = "Enter the code we emailed you")
    private String otp;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getOtp() {
        return otp;
    }

    public void setOtp(String otp) {
        this.otp = otp;
    }
}
