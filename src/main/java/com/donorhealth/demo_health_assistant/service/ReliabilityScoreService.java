package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.model.DonationStatus;
import com.donorhealth.demo_health_assistant.repository.DonationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Computes a donor reliability score on the fly from actual donation history.
 *
 * <p>The score measures how consistently a donor follows through on committed
 * donations. Only resolved statuses contribute: {@code COMPLETED} is positive,
 * {@code NO_SHOW} is negative, {@code CANCELLED} and {@code PENDING} are
 * excluded (they carry no resolved verdict).
 *
 * <p>The score is dynamic: it is recomputed from {@link DonationRepository}
 * on every call, so future status changes are always reflected consistently.
 *
 * <p>Formula (0-100 integer):
 * <pre>
 * C = count(COMPLETED)
 * N = count(NO_SHOW)
 * R = C + N
 * E = log2(C + 1) / log2(11)      experience factor, saturates at C = 10
 * Q = (R == 0) ? 0 : C / R        follow-through factor
 * Score = round(100 * E * Q)
 * </pre>
 *
 * <p>This service intentionally does NOT call or duplicate the 90-day
 * eligibility logic; eligibility and reliability are separate concerns.
 */
@Service
public class ReliabilityScoreService {

    private static final double EXPERIENCE_SATURATION = 11.0; // log2(11) ~ 3.459
    private static final int MAX_SCORE = 100;

    private final DonationRepository donationRepository;

    public ReliabilityScoreService(DonationRepository donationRepository) {
        this.donationRepository = donationRepository;
    }

    @Transactional(readOnly = true)
    public int scoreFor(Long donorId) {
        if (donorId == null) {
            return 0;
        }

        long completed = donationRepository.countByDonorIdAndStatus(donorId, DonationStatus.COMPLETED);
        long noShow = donationRepository.countByDonorIdAndStatus(donorId, DonationStatus.NO_SHOW);
        long resolved = completed + noShow;

        if (resolved == 0) {
            return 0;
        }

        double experience = log2(completed + 1) / log2(EXPERIENCE_SATURATION);
        double followThrough = (double) completed / resolved;
        int raw = (int) Math.round(MAX_SCORE * experience * followThrough);
        return Math.min(MAX_SCORE, raw);
    }

    private double log2(double value) {
        return Math.log(value) / Math.log(2);
    }
}