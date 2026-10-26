package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Small lookup repository used to find the logged-in user from the login name.
 * Kept separate so the existing user repository does not need to be edited.
 */
public interface UserLookupRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByPhone(String phone);
}
