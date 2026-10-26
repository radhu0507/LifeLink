package com.donorhealth.demo_health_assistant.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Data submitted by the registration form.
 * Kept separate from the User entity so we never bind raw form data
 * (like a plain-text password) directly onto a persisted entity.
 */
public class RegisterRequest {

    // ---------- Common to every role ----------

    @NotBlank(message = "Name is required")
    private String name;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[6-9]\\d{9}$", message = "Enter a valid 10-digit phone number")
    private String phone;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email address")
    private String email;

    @NotBlank(message = "Password is required")
    @Size(min = 8, message = "Password must be at least 8 characters")
    private String password;

    @NotBlank(message = "Please select a role")
    private String role; // INDIVIDUAL, HOSPITAL, BLOOD_BANK

    private String govIdNumber;

    // ---------- Individual only ----------

    @Pattern(regexp = "^(A|B|AB|O)[+-]$", message = "Select a valid blood type")
    private String bloodGroup; // A+, A-, B+, B-, AB+, AB-, O+, O-

    @Size(max = 100, message = "Location must be 100 characters or fewer")
    private String location;

    // ---------- Hospital and blood bank only ----------

    @Size(max = 255, message = "Address must be 255 characters or fewer")
    private String address;

    @Size(max = 100, message = "City must be 100 characters or fewer")
    private String city;

    @Size(max = 50, message = "License number must be 50 characters or fewer")
    private String licenseNumber;

    // Units per blood type from the form, e.g. "A_POS" -> 12
    private Map<String, @Min(0) @Max(9999) Integer> inventory = new LinkedHashMap<>();

    // --- Getters and setters ---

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

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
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

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
    }

    public Map<String, Integer> getInventory() {
        return inventory;
    }

    public void setInventory(Map<String, Integer> inventory) {
        this.inventory = inventory;
    }
}