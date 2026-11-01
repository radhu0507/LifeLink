package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByPhone(String phone);

    boolean existsByEmail(String email);

    boolean existsByPhone(String phone);

    List<User> findByRole(String role);

    List<User> findByRoleAndBloodGroupIn(String role, Collection<String> bloodGroups);

    List<User> findByRoleAndBloodGroupInAndLocationContainingIgnoreCase(
            String role, Collection<String> bloodGroups, String location);

    /**
     * Candidate donors for the automated notification workflow.
     *
     * <p>The query applies the blood-group and city filters so the database
     * does the heavy lifting. The service then applies the project's existing
     * verification and 90-day eligibility rules, plus donor onboarding
     * availability (a DEFERRED donor is not available).</p>
     */
    @Query("""
            select u
              from User u
             where u.role = :role
               and u.bloodGroup in :bloodGroups
               and (
                    :location is null
                    or lower(u.location) like lower(concat('%', :location, '%'))
               )
            """)
    List<User> findMatchingDonors(
            @Param("role") String role,
            @Param("bloodGroups") Collection<String> bloodGroups,
            @Param("location") String location);
}
