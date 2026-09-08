package com.donorhealth.demo_health_assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

public class DonationRequest {

    private String recipientName;

    @NotNull(message = "Donation date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate donationDate;

    @NotBlank(message = "Location is required")
    private String location;

    public String getRecipientName() {
        return recipientName;
    }

    public void setRecipientName(String recipientName) {
        this.recipientName = recipientName;
    }

    public LocalDate getDonationDate() {
        return donationDate;
    }

    public void setDonationDate(LocalDate donationDate) {
        this.donationDate = donationDate;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }
}
