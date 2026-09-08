package com.donorhealth.demo_health_assistant.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BloodGroupCompatTest {

    // For each donor group, the recipient groups that can safely receive it.
    private static final Map<String, Set<String>> EXPECTED_RECIPIENTS_BY_DONOR = Map.of(
            "O-", Set.of("O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"),
            "O+", Set.of("O+", "A+", "B+", "AB+"),
            "A-", Set.of("A-", "A+", "AB-", "AB+"),
            "A+", Set.of("A+", "AB+"),
            "B-", Set.of("B-", "B+", "AB-", "AB+"),
            "B+", Set.of("B+", "AB+"),
            "AB-", Set.of("AB-", "AB+"),
            "AB+", Set.of("AB+"));

    private static final List<String> ALL_GROUPS =
            List.of("O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+");

    // --- Complete matrix ---

    @Test
    void completeCompatibilityMatrix_matchesExpectedRules() {
        for (String donor : ALL_GROUPS) {
            Set<String> expectedRecipients = EXPECTED_RECIPIENTS_BY_DONOR.get(donor);
            for (String recipient : ALL_GROUPS) {
                assertEquals(
                        expectedRecipients.contains(recipient),
                        BloodGroupCompat.canDonateTo(donor, recipient),
                        "canDonateTo(" + donor + ", " + recipient + ")");
            }
        }
    }

    // --- O- universal donor ---

    @Test
    void O_negativeDonatesToAllRecipients() {
        for (String recipient : ALL_GROUPS) {
            assertTrue(BloodGroupCompat.canDonateTo("O-", recipient), "O- -> " + recipient);
        }
    }

    @Test
    void O_negativeCompatibleDonorSet_isOnlyOnegative() {
        assertEquals(Set.of("O-"), BloodGroupCompat.compatibleDonorGroupsFor("O-"));
    }

    // --- AB+ universal recipient ---

    @Test
    void AB_positiveReceivesFromAllDonors() {
        for (String donor : ALL_GROUPS) {
            assertTrue(BloodGroupCompat.canDonateTo(donor, "AB+"), donor + " -> AB+");
        }
    }

    @Test
    void AB_positiveCompatibleDonorSet_isAllGroups() {
        assertEquals(Set.copyOf(ALL_GROUPS), BloodGroupCompat.compatibleDonorGroupsFor("AB+"));
    }

    // --- Rh isolation rules ---

    @Test
    void O_positiveDoesNotDonateToRhNegativeRecipients() {
        assertFalse(BloodGroupCompat.canDonateTo("O+", "O-"));
        assertFalse(BloodGroupCompat.canDonateTo("O+", "A-"));
        assertFalse(BloodGroupCompat.canDonateTo("O+", "B-"));
        assertFalse(BloodGroupCompat.canDonateTo("O+", "AB-"));
    }

    @Test
    void A_positiveDoesNotDonateToBNegative() {
        assertFalse(BloodGroupCompat.canDonateTo("A+", "B-"));
    }

    @Test
    void ABOIncompatible_sameRh_rejected() {
        // O donors cannot give to... A- can only give to A/AB recipients at the ABO level.
        assertFalse(BloodGroupCompat.canDonateTo("A-", "O-"));
        assertFalse(BloodGroupCompat.canDonateTo("B-", "A-"));
        assertFalse(BloodGroupCompat.canDonateTo("AB-", "B-"));
    }

    @Test
    void sameGroup_isAlwaysCompatibleWhenValid() {
        for (String group : ALL_GROUPS) {
            assertTrue(BloodGroupCompat.canDonateTo(group, group), group + " -> " + group);
        }
    }

    // --- Invalid / null / blank handling ---

    @Test
    void nullDonorGroup_isNotCompatible() {
        assertFalse(BloodGroupCompat.canDonateTo(null, "A+"));
    }

    @Test
    void nullRecipientGroup_isNotCompatible() {
        assertFalse(BloodGroupCompat.canDonateTo("O-", null));
    }

    @Test
    void bothNull_isNotCompatible() {
        assertFalse(BloodGroupCompat.canDonateTo(null, null));
    }

    @Test
    void blankGroups_areInvalid() {
        assertFalse(BloodGroupCompat.isValid(""));
        assertFalse(BloodGroupCompat.isValid("   "));
        assertFalse(BloodGroupCompat.canDonateTo("O+", ""));
        assertFalse(BloodGroupCompat.canDonateTo(" ", "A+"));
    }

    @Test
    void malformedGroups_areInvalid() {
        for (String malformed : List.of("Z+", "AB", "O", "o+", "A++", "A", "b-", "AB+O", "O- ")) {
            assertFalse(BloodGroupCompat.isValid(malformed), "Should reject '" + malformed + "'");
            assertFalse(BloodGroupCompat.canDonateTo(malformed, "A+"), "Donor '" + malformed + "'");
            assertFalse(BloodGroupCompat.canDonateTo("O-", malformed), "Recipient '" + malformed + "'");
        }
    }

    @Test
    void compatibleDonorGroupsFor_invalidInput_isEmpty() {
        assertTrue(BloodGroupCompat.compatibleDonorGroupsFor(null).isEmpty());
        assertTrue(BloodGroupCompat.compatibleDonorGroupsFor("").isEmpty());
        assertTrue(BloodGroupCompat.compatibleDonorGroupsFor("AB").isEmpty());
        assertTrue(BloodGroupCompat.compatibleDonorGroupsFor("z+").isEmpty());
    }

    // --- isValid ---

    @Test
    void allValidGroups_areAccepted() {
        for (String group : ALL_GROUPS) {
            assertTrue(BloodGroupCompat.isValid(group), group);
        }
    }

    @Test
    void returnedCompatibleSet_isImmutable() {
        Set<String> result = BloodGroupCompat.compatibleDonorGroupsFor("A+");
        assertThrows(UnsupportedOperationException.class, () -> result.add("Z+"));
    }
}