package com.donorhealth.demo_health_assistant.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

/**
 * Data submitted by the "request blood" form.
 * The uploaded file is checked for presence in the controller and for
 * type, size and content in the storage service.
 */
public class BloodRequestDto {

    @NotBlank(message = "Patient name is required")
    @Size(max = 100, message = "Patient name must be 100 characters or fewer")
    private String patientName;

    @NotBlank(message = "Please select a blood group")
    @Pattern(regexp = "^(A|B|AB|O)[+-]$", message = "Select a valid blood group")
    private String bloodGroup;

    @NotNull(message = "Enter the number of units needed")
    @Min(value = 1, message = "At least 1 unit is required")
    @Max(value = 20, message = "You can request at most 20 units at a time")
    private Integer unitsNeeded;

    @NotBlank(message = "Hospital name is required")
    @Size(max = 150, message = "Hospital name must be 150 characters or fewer")
    private String hospitalName;

    @NotBlank(message = "Hospital address is required")
    @Size(max = 255, message = "Hospital address must be 255 characters or fewer")
    private String hospitalAddress;

    @NotBlank(message = "City is required")
    @Size(max = 100, message = "City must be 100 characters or fewer")
    private String city;

    @NotBlank(message = "Contact number is required")
    @Pattern(regexp = "^[6-9]\\d{9}$", message = "Enter a valid 10-digit contact number")
    private String contactNumber;

    private MultipartFile prescriptionProof;

    public String getPatientName() {
        return patientName;
    }

    public void setPatientName(String patientName) {
        this.patientName = patientName;
    }

    public String getBloodGroup() {
        return bloodGroup;
    }

    public void setBloodGroup(String bloodGroup) {
        this.bloodGroup = bloodGroup;
    }

    public Integer getUnitsNeeded() {
        return unitsNeeded;
    }

    public void setUnitsNeeded(Integer unitsNeeded) {
        this.unitsNeeded = unitsNeeded;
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

    public MultipartFile getPrescriptionProof() {
        return prescriptionProof;
    }

    public void setPrescriptionProof(MultipartFile prescriptionProof) {
        this.prescriptionProof = prescriptionProof;
    }
}
