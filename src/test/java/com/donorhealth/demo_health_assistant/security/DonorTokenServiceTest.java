package com.donorhealth.demo_health_assistant.security;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DonorTokenServiceTest {

    private final DonorTokenService tokenService = new DonorTokenService();

    @Test
    void generatesUrlSafeTokensWithAtLeast256BitsOfEntropy() {
        String token = tokenService.generateToken();

        assertNotNull(token);
        assertTrue(token.matches("[A-Za-z0-9_-]+"));
        assertFalse(token.contains("="));
        assertTrue(token.length() >= 43);
    }

    @Test
    void generatesUniqueTokens() {
        Set<String> tokens = new HashSet<>();

        for (int i = 0; i < 1_000; i++) {
            assertTrue(tokens.add(tokenService.generateToken()));
        }
    }

    @Test
    void hashIsDeterministicSha256Hex() {
        String raw = "a-fixed-token";

        String first = tokenService.hash(raw);
        String second = tokenService.hash(raw);

        assertEquals(first, second);
        assertEquals(64, first.length());
        assertTrue(first.matches("[0-9a-f]{64}"));
        assertNotEquals(raw, first);
    }

    @Test
    void differentTokensProduceDifferentHashes() {
        assertNotEquals(
                tokenService.hash("token-one"),
                tokenService.hash("token-two"));
    }

    @Test
    void rejectsBlankTokens() {
        assertThrows(IllegalArgumentException.class, () -> tokenService.hash(null));
        assertThrows(IllegalArgumentException.class, () -> tokenService.hash("   "));
    }
}
