
package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.RegisterRequest;
import com.donorhealth.demo_health_assistant.model.BloodInventory;
import com.donorhealth.demo_health_assistant.model.OrganizationProfile;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.BloodInventoryRepository;
import com.donorhealth.demo_health_assistant.repository.OrganizationProfileRepository;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final OrganizationProfileRepository organizationProfileRepository;
    private final BloodInventoryRepository bloodInventoryRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            OrganizationProfileRepository organizationProfileRepository,
            BloodInventoryRepository bloodInventoryRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.organizationProfileRepository = organizationProfileRepository;
        this.bloodInventoryRepository = bloodInventoryRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User registerUser(RegisterRequest request) {

        String role = request.getRole() == null
                ? ""
                : request.getRole().trim().toUpperCase(Locale.ROOT);

        if (!role.equals("INDIVIDUAL")
                && !role.equals("HOSPITAL")
                && !role.equals("BLOOD_BANK")) {
            throw new IllegalArgumentException("Please select a valid role.");
        }

        if (userRepository.existsByEmail(request.getEmail().trim())) {
            throw new DuplicateUserException(
                    "An account with this email already exists.");
        }

        if (userRepository.existsByPhone(request.getPhone().trim())) {
            throw new DuplicateUserException(
                    "An account with this phone number already exists.");
        }

        boolean organizationRole =
                role.equals("HOSPITAL") || role.equals("BLOOD_BANK");

        if (role.equals("INDIVIDUAL")) {
            if (isBlank(request.getBloodGroup())) {
                throw new IllegalArgumentException(
                        "Please select your blood group.");
            }

            if (isBlank(request.getLocation())) {
                throw new IllegalArgumentException(
                        "Please enter your location.");
            }

            if (!isValidBloodGroup(request.getBloodGroup().trim().toUpperCase())) {
                throw new IllegalArgumentException(
                        "Please select a valid blood group.");
            }
        }

        if (organizationRole) {
            if (isBlank(request.getAddress())
                    || isBlank(request.getCity())
                    || isBlank(request.getLicenseNumber())) {
                throw new IllegalArgumentException(
                        "Address, city and license number are required.");
            }

            if (organizationProfileRepository.existsByLicenseNumber(
                    request.getLicenseNumber().trim())) {
                throw new DuplicateUserException(
                        "This license number is already registered.");
            }

            validateInventory(request.getInventory());
        }

        User user = new User();
        user.setName(request.getName().trim());
        user.setPhone(request.getPhone().trim());
        user.setEmail(request.getEmail().trim());
        user.setPasswordHash(
                passwordEncoder.encode(request.getPassword()));
        user.setRole(role);
        user.setGovIdNumber(request.getGovIdNumber());
        user.setVerified(false);
        user.setEmailVerified(false);
        user.setReliabilityScore(0);

        if (role.equals("INDIVIDUAL")) {
            user.setBloodGroup(
                    request.getBloodGroup().trim().toUpperCase());
            user.setLocation(request.getLocation().trim());
        }

        // Save the common account first.
        User savedUser = userRepository.save(user);

        if (organizationRole) {
            OrganizationProfile profile = new OrganizationProfile();
            profile.setUser(savedUser);
            profile.setAddress(request.getAddress().trim());
            profile.setCity(request.getCity().trim());
            profile.setLicenseNumber(request.getLicenseNumber().trim());

            OrganizationProfile savedProfile =
                    organizationProfileRepository.save(profile);

            Map<String, Integer> inventory =
                    request.getInventory() == null
                            ? new LinkedHashMap<>()
                            : request.getInventory();

            String[] groups = {
                    "A+", "A-", "B+", "B-",
                    "AB+", "AB-", "O+", "O-"
            };

            for (String group : groups) {
                String key = toInventoryKey(group);
                Integer units = inventory.get(key);

                // Missing blood-group entries start at zero units.
                bloodInventoryRepository.save(
                        new BloodInventory(
                                savedProfile,
                                group,
                                units == null ? 0 : units
                        )
                );
            }
        }

        return savedUser;
    }

    private void validateInventory(Map<String, Integer> inventory) {
        if (inventory == null) {
            return;
        }

        for (Map.Entry<String, Integer> entry : inventory.entrySet()) {
            String key = entry.getKey();
            Integer units = entry.getValue();

            if (key == null || !isValidInventoryKey(key)) {
                throw new IllegalArgumentException(
                        "Invalid blood group in inventory.");
            }

            if (units == null || units < 0 || units > 9999) {
                throw new IllegalArgumentException(
                        "Inventory units must be between 0 and 9999.");
            }
        }
    }

    private boolean isValidInventoryKey(String key) {
        return key.equals("A_POS") || key.equals("A_NEG")
                || key.equals("B_POS") || key.equals("B_NEG")
                || key.equals("AB_POS") || key.equals("AB_NEG")
                || key.equals("O_POS") || key.equals("O_NEG");
    }

    private String toInventoryKey(String bloodGroup) {
        return bloodGroup.replace("+", "_POS")
                .replace("-", "_NEG");
    }

    private boolean isValidBloodGroup(String group) {
        return group.matches("^(A|B|AB|O)[+-]$");
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
