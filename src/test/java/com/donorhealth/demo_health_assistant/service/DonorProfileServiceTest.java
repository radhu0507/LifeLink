package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.ProfileUpdateRequest;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class DonorProfileServiceTest {

    private static final Long USER_ID = 1L;

    private UserRepository userRepository;
    private DonorProfileService donorProfileService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        donorProfileService = new DonorProfileService(userRepository);
    }

    private User existingUser() {
        User user = new User();
        user.setId(USER_ID);
        user.setName("Test Donor");
        user.setPhone("9876543210");
        user.setEmail("donor@example.com");
        user.setPasswordHash("$2a$10$hashed");
        user.setRole("INDIVIDUAL");
        user.setGovIdNumber("ABC123");
        user.setVerified(true);
        user.setReliabilityScore(75);
        return user;
    }

    void assertProtectedFieldsUnchanged(User user) {
        assertEquals("INDIVIDUAL", user.getRole());
        assertEquals("donor@example.com", user.getEmail());
        assertEquals("9876543210", user.getPhone());
        assertEquals("$2a$10$hashed", user.getPasswordHash());
        assertTrue(user.isVerified());
        assertEquals(75, user.getReliabilityScore());
        assertEquals("ABC123", user.getGovIdNumber());
    }

    @Test
    void getProfile_returnsExistingUser() {
        User user = existingUser();
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));

        User result = donorProfileService.getProfile(USER_ID);

        assertEquals(user, result);
        verify(userRepository).findById(USER_ID);
    }

    @Test
    void getProfile_userNotFound_throws() {
        when(userRepository.findById(anyLong())).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> donorProfileService.getProfile(999L));
    }

    @Test
    void updateProfile_updatesBloodGroup() {
        User user = existingUser();
        when(userRepository.save(any(User.class))).thenReturn(user);

        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setBloodGroup("B+");
        request.setLocation("Chennai");

        donorProfileService.updateProfile(user, request);

        assertEquals("B+", user.getBloodGroup());
        assertEquals("Chennai", user.getLocation());
        verify(userRepository).save(user);
    }

    @Test
    void updateProfile_updatesLocation() {
        User user = existingUser();
        when(userRepository.save(any(User.class))).thenReturn(user);

        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setBloodGroup("O+");
        request.setLocation("Coimbatore");

        donorProfileService.updateProfile(user, request);

        assertEquals("O+", user.getBloodGroup());
        assertEquals("Coimbatore", user.getLocation());
    }

    @Test
    void updateProfile_bothFieldsUpdated() {
        User user = existingUser();
        when(userRepository.save(any(User.class))).thenReturn(user);

        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setBloodGroup("AB-");
        request.setLocation("Madurai");

        donorProfileService.updateProfile(user, request);

        assertEquals("AB-", user.getBloodGroup());
        assertEquals("Madurai", user.getLocation());
        assertProtectedFieldsUnchanged(user);
    }

    @Test
    void updateProfile_doesNotChangeProtectedFields() {
        User user = existingUser();
        when(userRepository.save(any(User.class))).thenReturn(user);

        ProfileUpdateRequest request = new ProfileUpdateRequest();
        request.setBloodGroup("O-");
        request.setLocation("Tiruchirappalli");

        donorProfileService.updateProfile(user, request);

        assertProtectedFieldsUnchanged(user);
    }
}