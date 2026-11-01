package com.donorhealth.demo_health_assistant.dto;

import com.donorhealth.demo_health_assistant.model.RequestUrgency;
import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class HospitalBloodRequestForm {

    @Size(max = 100, message = "Patient or ward name is too long.")
    private String patientName;

    @NotBlank(message = "Hospital name is required.")
    @Size(max = 150)
    private String hospitalName;

    @NotBlank(message = "Hospital address is required.")
    @Size(max = 255)
    private String hospitalAddress;

    @NotBlank(message = "City is required.")
    @Size(max = 100)
    private String city;

    @NotBlank(message = "Contact number is required.")
    @Pattern(
            regexp = "^\\+?[0-9][0-9 -]{8,15}$",
            message = "Enter a valid contact number.")
    private String contactNumber;

    @NotNull(message = "Select the urgency.")
    private RequestUrgency urgency = RequestUrgency.NORMAL;

    @NotNull(message = "Select the date the blood is needed.")
    @FutureOrPresent(message = "The required date cannot be in the past.")
    private LocalDate requiredDate;

    @NotNull(message = "Select the time the blood is needed.")
    private LocalTime requiredTime;

    @Valid
    @NotEmpty(message = "Add at least one blood group.")
    @Size(max = 8, message = "A request can contain at most eight blood groups.")
    private List<BloodRequestItemForm> items = new ArrayList<>();

    public String getPatientName() {
        return patientName;
    }

    public void setPatientName(String patientName) {
        this.patientName = patientName;
    }

    public String getHospitalName() {
        return hospitalName;
    }

    public void setHospitalName(String hospitalName) {
        this.hospitalName = hospitalName;
    }

    public String getHospitalAddress() {
        return hospitalAddress;
    }

    public void setHospitalAddress(String hospitalAddress) {
        this.hospitalAddress = hospitalAddress;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }

    public RequestUrgency getUrgency() {
        return urgency;
    }

    public void setUrgency(RequestUrgency urgency) {
        this.urgency = urgency;
    }

    public LocalDate getRequiredDate() {
        return requiredDate;
    }

    public void setRequiredDate(LocalDate requiredDate) {
        this.requiredDate = requiredDate;
    }

    public LocalTime getRequiredTime() {
        return requiredTime;
    }

    public void setRequiredTime(LocalTime requiredTime) {
        this.requiredTime = requiredTime;
    }

    public List<BloodRequestItemForm> getItems() {
        return items;
    }

    public void setItems(List<BloodRequestItemForm> items) {
        this.items = items == null ? new ArrayList<>() : items;
    }
}
