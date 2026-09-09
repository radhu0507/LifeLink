package com.donorhealth.demo_health_assistant.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {
        @Id
        @GeneratedValue(strategy = GenerationType.IDENTITY)
        private Long id;

        @Column(nullable = false)
        private String name;

        @Column(nullable = false, unique = true)
        private String phone;

        @Column(nullable = false, unique = true)
        private String email;

        @Column(name = "password_hash", nullable = false)
        private String passwordHash;

        @Column(nullable = false)
        private String role; // INDIVIDUAL, HOSPITAL, BLOOD_BANK

        @Column(name = "gov_id_number")
        private String govIdNumber;

        @Column(name = "is_verified", nullable = false)
        private boolean isVerified = false;

        @Column(name = "reliability_score", nullable = false)
        private int reliabilityScore = 0;

        @Column(name = "blood_group", length = 4)
        private String bloodGroup;

        @Column(length = 100)
        private String location;

        @Column(name = "email_verified", nullable = false)
        private boolean emailVerified = false;
        @Column(name = "otp_code")
        private String otpCode;
        @Column(name = "otp_expiry")
        private LocalDateTime otpExpiry;

        // JPA requires a no-args constructor
        public User() {
        }

        // --- Getters and setters ---

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getPhone() {
            return phone;
        }

        public void setPhone(String phone) {
            this.phone = phone;
        }

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPasswordHash() {
            return passwordHash;
        }

        public void setPasswordHash(String passwordHash) {
            this.passwordHash = passwordHash;
        }

        public String getRole() {
            return role;
        }

        public void setRole(String role) {
            this.role = role;
        }

        public String getGovIdNumber() {
            return govIdNumber;
        }

        public void setGovIdNumber(String govIdNumber) {
            this.govIdNumber = govIdNumber;
        }

        public boolean isVerified() {
            return isVerified;
        }

        public void setVerified(boolean verified) {
            isVerified = verified;
        }

        public int getReliabilityScore() {
            return reliabilityScore;
        }

        public void setReliabilityScore(int reliabilityScore) {
            this.reliabilityScore = reliabilityScore;
        }

        public String getBloodGroup() {
            return bloodGroup;
        }

        public void setBloodGroup(String bloodGroup) {
            this.bloodGroup = bloodGroup;
        }

        public String getLocation() {
            return location;
        }

        public void setLocation(String location) {
            this.location = location;
        }
        public boolean isEmailVerified() {
            return emailVerified;
        }

        public void setEmailVerified(boolean emailVerified) {
            this.emailVerified = emailVerified;
        }
        public String getOtpCode() {
            return otpCode;
        }
        public void setOtpCode(String otpCode) {
            this.otpCode = otpCode;
        }
        public LocalDateTime getOtpExpiry() {
            return otpExpiry;
        }
        public void setOtpExpiry(LocalDateTime otpExpiry) {
            this.otpExpiry = otpExpiry;
        }
    }

