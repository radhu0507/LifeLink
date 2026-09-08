package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByPhone(String phone);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    List<User> findByRoleAndBloodGroupIn(String role, Collection<String> bloodGroups);

    List<User> findByRoleAndBloodGroupInAndLocationContainingIgnoreCase(
            String role, Collection<String> bloodGroups, String location);
}
