package com.donorhealth.demo_health_assistant.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ProfileUpdateRequestTest {

    private static Validator validator;

    @BeforeAll
    static void setUpValidator() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    private Set<ConstraintViolation<ProfileUpdateRequest>> validate(String bloodGroup, String location) {
        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setBloodGroup(bloodGroup);
        request.setLocation(location);
        return validator.validate(request);
    }

    @Test
    void validProfile_hasNoViolations() {
        Set<ConstraintViolation<ProfileUpdateRequest>> violations =
                validate("A+", "Chennai");

        assertTrue(violations.isEmpty());
    }

    @Test
    void validBloodGroup_Opositive_accepted() {
        assertTrue(validate("O+", "Mumbai").isEmpty());
    }

    @Test
    void validBloodGroup_ABnegative_accepted() {
        assertTrue(validate("AB-", "Delhi").isEmpty());
    }

    @Test
    void invalidBloodGroup_rejected() {
        Set<ConstraintViolation<ProfileUpdateRequest>> violations =
                validate("Z+", "Chennai");

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "bloodGroup".equals(v.getPropertyPath().toString())));
    }

    @Test
    void blankBloodGroup_rejected() {
        Set<ConstraintViolation<ProfileUpdateRequest>> violations =
                validate("", "Chennai");

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "bloodGroup".equals(v.getPropertyPath().toString())));
    }

    @Test
    void blankLocation_rejected() {
        Set<ConstraintViolation<ProfileUpdateRequest>> violations =
                validate("O+", "");

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "location".equals(v.getPropertyPath().toString())));
    }

    @Test
    void whitespaceLocation_rejected() {
        Set<ConstraintViolation<ProfileUpdateRequest>> violations =
                validate("O+", "   ");

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "location".equals(v.getPropertyPath().toString())));
    }

    @Test
    void overlyLongLocation_rejected() {
        String longLocation = "x".repeat(101);
        Set<ConstraintViolation<ProfileUpdateRequest>> violations =
                validate("O+", longLocation);

        assertFalse(violations.isEmpty());
        assertTrue(violations.stream()
                .anyMatch(v -> "location".equals(v.getPropertyPath().toString())));
    }

    @Test
    void validBloodGroup_Aplus_accepted() {
        assertTrue(validate("A+", "Hyderabad").isEmpty());
    }
}