
package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.dto.DonorSearchRequest;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.model.DonorProfile;
import com.donorhealth.demo_health_assistant.model.EligibilityStatus;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.DonorProfileRepository;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.donorhealth.demo_health_assistant.service.BloodGroupCompat.compatibleDonorGroupsFor;

@Service
public class DonorMatchingService {

    private static final String DONOR_ROLE = "INDIVIDUAL";

    private final UserRepository userRepository;
        private final DonorProfileRepository donorProfileRepository;
    private final DonationService donationService;
    private final EligibilityService eligibilityService;
    private final ReliabilityScoreService reliabilityScoreService;

    public DonorMatchingService(
            UserRepository userRepository,
            DonorProfileRepository donorProfileRepository,
            DonationService donationService,
            EligibilityService eligibilityService,
            ReliabilityScoreService reliabilityScoreService) {

        this.userRepository = userRepository;
        this.donorProfileRepository = donorProfileRepository;
        this.donationService = donationService;
        this.eligibilityService = eligibilityService;
        this.reliabilityScoreService = reliabilityScoreService;
    }

    /**
     * Matches donors to a blood request only after admin approval.
     * The request's city is used as the location filter.
     */
    @Transactional(readOnly = true)
    public List<DonorMatch> findEligibleDonorsForApprovedRequest(
            BloodRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Blood request cannot be null.");
        }

        if (request.getStatus() != RequestStatus.APPROVED) {
            throw new IllegalStateException(
                    "Donor matching is available only for approved requests.");
        }

        DonorSearchRequest searchRequest = new DonorSearchRequest();
        searchRequest.setBloodGroup(request.getBloodGroup());
        searchRequest.setLocation(request.getCity());

        return findEligibleDonors(searchRequest);
    }

    /**
     * Finds email-verified individual donors who are eligible to donate.
     */
    @Transactional(readOnly = true)
    public List<DonorMatch> findEligibleDonors(
            DonorSearchRequest request) {

        Set<String> compatibleGroups =
                compatibleDonorGroupsFor(request.getBloodGroup());

        if (compatibleGroups.isEmpty()) {
            return List.of();
        }

        String location = normalize(request.getLocation());

        List<User> candidates = location == null
                ? userRepository.findByRoleAndBloodGroupIn(
                DONOR_ROLE, compatibleGroups)
                : userRepository
                .findByRoleAndBloodGroupInAndLocationContainingIgnoreCase(
                        DONOR_ROLE, compatibleGroups, location);

        List<DonorMatch> matches = new ArrayList<>();

        for (User candidate : candidates) {

            // Only donors who have verified their email can be matched.
            if (!candidate.isEmailVerified()) {
                continue;
            }

                        DonorProfile profile = donorProfileRepository
                                        .findByUserId(candidate.getId())
                                        .orElse(null);

                        if (profile == null
                                        || !profile.isOnboardingCompleted()
                                        || profile.getEligibilityStatus()
                                        != EligibilityStatus.ELIGIBLE) {
                                continue;
                        }

            // Preserve the existing 90-day eligibility rule.
            if (!eligibilityService.isEligibleToDonate(
                    candidate.getId())) {
                continue;
            }

            matches.add(toMatch(candidate));
        }

        matches.sort(
                Comparator.comparingInt(
                                DonorMatch::getReliabilityScore)
                        .reversed()
                        .thenComparing(
                                DonorMatch::getLastDonationDate,
                                Comparator.nullsLast(
                                        Comparator.reverseOrder()))
                        .thenComparing(
                                DonorMatch::getName,
                                String::compareToIgnoreCase));

        return matches;
    }

    private DonorMatch toMatch(User user) {

        Optional<Donation> latest =
                donationService.getLatestCompletedDonation(
                        user.getId());

        LocalDate lastDonationDate =
                latest.map(Donation::getDonationDate).orElse(null);

        long daysUntilEligible =
                eligibilityService.daysUntilEligible(user.getId());

        int reliabilityScore =
                reliabilityScoreService.scoreFor(user.getId());

        return new DonorMatch(
                user.getId(),
                user.getName(),
                user.getBloodGroup(),
                user.getLocation(),
                daysUntilEligible,
                lastDonationDate,
                reliabilityScore);
    }

    private String normalize(String location) {

        if (location == null) {
            return null;
        }

        String trimmed = location.trim();

        return trimmed.isEmpty() ? null : trimmed;
    }
}
