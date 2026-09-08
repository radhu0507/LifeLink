package com.donorhealth.demo_health_assistant.service;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Standard ABO/Rh blood-group compatibility rules for transfusion.
 *
 * <p>Rules used:
 * <ul>
 *   <li>ABO: donor ABO must be accepted by the recipient's ABO (O donates to
 *       O/A/B/AB, A to A/AB, B to B/AB, AB to AB).</li>
 *   <li>Rh: Rh negative donors can donate to both Rh negative and Rh positive
 *       recipients; Rh positive donors can only donate to Rh positive recipients.</li>
 * </ul>
 *
 * <p>Consequence: O- is the universal donor and AB+ is the universal recipient.
 * This class is a pure, stateless utility: no Spring dependencies.
 */
public final class BloodGroupCompat {

    /** The only accepted blood-group format, same rule used by the donor profile. */
    public static final String PATTERN = "^(A|B|AB|O)[+-]$";

    /**
     * For each recipient group, the donor groups that can donate to them.
     */
    private static final Map<String, Set<String>> DONOR_GROUPS_FOR_RECIPIENT;

    static {
        Map<String, Set<String>> map = Map.of(
                "O-",  setOf("O-"),
                "O+",  setOf("O-", "O+"),
                "A-",  setOf("O-", "A-"),
                "A+",  setOf("O-", "O+", "A-", "A+"),
                "B-",  setOf("O-", "B-"),
                "B+",  setOf("O-", "O+", "B-", "B+"),
                "AB-", setOf("O-", "A-", "B-", "AB-"),
                "AB+", setOf("O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"));
        DONOR_GROUPS_FOR_RECIPIENT = Collections.unmodifiableMap(map);
    }

    private BloodGroupCompat() {
    }

    public static boolean isValid(String bloodGroup) {
        return bloodGroup != null && bloodGroup.matches(PATTERN);
    }

    /**
     * Returns true when {@code donorGroup} can safely donate blood to
     * {@code recipientGroup}. Invalid or null values are never compatible.
     */
    public static boolean canDonateTo(String donorGroup, String recipientGroup) {
        if (!isValid(donorGroup) || !isValid(recipientGroup)) {
            return false;
        }
        return DONOR_GROUPS_FOR_RECIPIENT.get(recipientGroup).contains(donorGroup);
    }

    /**
     * Returns the (immutable) set of donor blood groups compatible with
     * donating to {@code recipientGroup}. Empty set for invalid input.
     */
    public static Set<String> compatibleDonorGroupsFor(String recipientGroup) {
        if (!isValid(recipientGroup)) {
            return Set.of();
        }
        return DONOR_GROUPS_FOR_RECIPIENT.get(recipientGroup);
    }

    private static Set<String> setOf(String... groups) {
        Set<String> set = new LinkedHashSet<>();
        Collections.addAll(set, groups);
        return Collections.unmodifiableSet(set);
    }
}