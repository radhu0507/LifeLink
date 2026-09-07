package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.model.DonationStatus;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Service
public class EligibilityService {

    private static final int ELIGIBILITY_GAP_DAYS = 90;

    private final DonationService donationService;
    private final Clock clock;

    public EligibilityService(DonationService donationService, Clock clock) {
        this.donationService = donationService;
        this.clock = clock;
    }

    public boolean isEligibleToDonate(Long donorId) {
        return daysUntilEligible(donorId) == 0;
    }

    public long daysUntilEligible(Long donorId) {
        Optional<Donation> latestCompleted =
                donationService.getLatestCompletedDonation(donorId);

        if (latestCompleted.isEmpty()) {
            return 0;
        }

        LocalDate lastDonationDate = latestCompleted.get().getDonationDate();
        LocalDate today = LocalDate.now(clock);
        long daysSinceLastDonation = ChronoUnit.DAYS.between(lastDonationDate, today);

        if (daysSinceLastDonation >= ELIGIBILITY_GAP_DAYS) {
            return 0;
        }

        return ELIGIBILITY_GAP_DAYS - daysSinceLastDonation;
    }
}
