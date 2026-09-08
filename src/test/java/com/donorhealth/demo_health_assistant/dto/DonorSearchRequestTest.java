package com.donorhealth.demo_health_assistant.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DonorSearchRequestTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    private Set<ConstraintViolation<DonorSearchRequest>> validate(String bloodGroup, String location) {
        DonorSearchRequest request = new DonorSearchRequest();
        request.setBloodGroup(bloodGroup);
        request.setLocation(location);
        return validator.validate(request);
    }

    @Test
    void validRequest_hasNoViolations() {
        assertTrue(validate("A+", "Chennai").isEmpty());
    }

    @Test
    void validRequest_locationOptional_nullAccepted() {
        assertTrue(validate("O+", null).isEmpty());
    }

    @Test
    void validRequest_locationOptional_emptyAccepted() {
        assertTrue(validate("O+", "").isEmpty());
    }

    @Test
    void allEightBloodGroups_accepted() {
        for (String group : new String[]{"A+", "A-", "B+", "B-", "AB+", "AB-", "O+", "O-"}) {
            assertTrue(validate(group, "Chennai").isEmpty(), group);
        }
    }

    @Test
    void blankBloodGroup_rejected() {
        Set<ConstraintViolation<DonorSearchRequest>> violations = validate("", "Chennai");
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "bloodGroup".equals(v.getPropertyPath().toString())));
    }

    @Test
    void whitespaceBloodGroup_rejected() {
        Set<ConstraintViolation<DonorSearchRequest>> violations = validate("   ", "Chennai");
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "bloodGroup".equals(v.getPropertyPath().toString())));
    }

    @Test
    void nullBloodGroup_rejected() {
        assertFalse(validate(null, "Chennai").isEmpty());
    }

    @Test
    void invalidBloodGroupPattern_rejected() {
        Set<ConstraintViolation<DonorSearchRequest>> violations = validate("Z+", "Chennai");
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "bloodGroup".equals(v.getPropertyPath().toString())));
    }

    @Test
    void lowercaseBloodGroup_rejected_matchingProfileRule() {
        assertFalse(validate("a+", "Chennai").isEmpty());
    }

    @Test
    void overlyLongLocation_rejected() {
        String longLocation = "x".repeat(101);
        Set<ConstraintViolation<DonorSearchRequest>> violations = validate("A+", longLocation);
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "location".equals(v.getPropertyPath().toString())));
    }

    @Test
    void locationUpTo100Characters_accepted() {
        String location = "x".repeat(100);
        assertTrue(validate("A+", location).isEmpty());
    }
}