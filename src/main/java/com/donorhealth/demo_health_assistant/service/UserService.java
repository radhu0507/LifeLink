package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.RegisterRequest;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User registerUser(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new DuplicateUserException("An account with this email already exists.");
        }
        if (userRepository.existsByPhone(request.getPhone())) {
            throw new DuplicateUserException("An account with this phone number already exists.");
        }

        User user = new User();
        user.setName(request.getName());
        user.setPhone(request.getPhone());
        user.setEmail(request.getEmail());
        // NEVER store the raw password — only the BCrypt hash.
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());
        user.setGovIdNumber(request.getGovIdNumber());
        user.setVerified(false);
        user.setReliabilityScore(0);

        return userRepository.save(user);
    }
}
