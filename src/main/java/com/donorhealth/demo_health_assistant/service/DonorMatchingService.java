package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.DonorMatch;
import com.donorhealth.demo_health_assistant.dto.DonorSearchRequest;
import com.donorhealth.demo_health_assistant.model.Donation;
import com.donorhealth.demo_health_assistant.model.User;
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

/**
 * Finds currently eligible donors compatible with a recipient's blood group.
 *
 * <p>Candidates are individuals (role {@code INDIVIDUAL}) whose blood group can
 * donate to the requested group and whose free-text location matches the search
 * (case-insensitive substring). Every 90-day eligibility decision is delegated
 * to {@link EligibilityService}; no eligibility calculation is duplicated here.
 *
 * <p>Matches are rated by {@link ReliabilityScoreService} and sorted by
 * reliability score descending, then most recent completed donation
 * descending, then name ascending. Reliability and eligibility remain separate
 * concepts; the eligibility filter is applied first and unchanged.
 */
@Service
public class DonorMatchingService {

    private static final String DONOR_ROLE = "INDIVIDUAL";

    private final UserRepository userRepository;
    private final DonationService donationService;
    private final EligibilityService eligibilityService;
    private final ReliabilityScoreService reliabilityScoreService;

    public DonorMatchingService(UserRepository userRepository,
                                DonationService donationService,
                                EligibilityService eligibilityService,
                                ReliabilityScoreService reliabilityScoreService) {
        this.userRepository = userRepository;
        this.donationService = donationService;
        this.eligibilityService = eligibilityService;
        this.reliabilityScoreService = reliabilityScoreService;
    }

    @Transactional(readOnly = true)
    public List<DonorMatch> findEligibleDonors(DonorSearchRequest request) {
        Set<String> compatibleGroups = compatibleDonorGroupsFor(request.getBloodGroup());
        if (compatibleGroups.isEmpty()) {
            return List.of();
        }

        String location = normalize(request.getLocation());
        List<User> candidates = location == null
                ? userRepository.findByRoleAndBloodGroupIn(DONOR_ROLE, compatibleGroups)
                : userRepository.findByRoleAndBloodGroupInAndLocationContainingIgnoreCase(
                        DONOR_ROLE, compatibleGroups, location);

        List<DonorMatch> matches = new ArrayList<>();
        for (User candidate : candidates) {
            if (eligibilityService.isEligibleToDonate(candidate.getId())) {
                matches.add(toMatch(candidate));
            }
        }

        matches.sort(Comparator
                .comparingInt(DonorMatch::getReliabilityScore).reversed()
                .thenComparing(DonorMatch::getLastDonationDate, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(DonorMatch::getName, String::compareToIgnoreCase));
        return matches;
    }

    private DonorMatch toMatch(User user) {
        Optional<Donation> latest =
                donationService.getLatestCompletedDonation(user.getId());
        LocalDate lastDonationDate = latest.map(Donation::getDonationDate).orElse(null);
        long daysUntilEligible = eligibilityService.daysUntilEligible(user.getId());
        int reliabilityScore = reliabilityScoreService.scoreFor(user.getId());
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