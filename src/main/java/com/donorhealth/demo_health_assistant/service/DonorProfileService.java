package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.ProfileUpdateRequest;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonorProfileService {

    private final UserRepository userRepository;

    public DonorProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public User getProfile(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    @Transactional
    public User updateProfile(User user, ProfileUpdateRequest request) {
        user.setBloodGroup(request.getBloodGroup());
        user.setLocation(request.getLocation());
        return userRepository.save(user);
    }
}
