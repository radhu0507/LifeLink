package com.donorhealth.demo_health_assistant.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public class BloodRequestItemForm {

    @NotBlank(message = "Select a blood group.")
    @Pattern(
            regexp = "^(A|B|AB|O)[+-]$",
            message = "Blood group must be one of A+, A-, B+, B-, AB+, AB-, O+, O-.")
    private String bloodGroup;

    @NotNull(message = "Enter the number of units.")
    @Min(value = 1, message = "At least one unit is required.")
    @Max(value = 50, message = "A single blood group cannot request more than 50 units.")
    private Integer unitsRequired;

    public String getBloodGroup() {
        return bloodGroup;
    }

    public void setBloodGroup(String bloodGroup) {
        this.bloodGroup = bloodGroup;
    }

    public Integer getUnitsRequired() {
        return unitsRequired;
    }

    public void setUnitsRequired(Integer unitsRequired) {
        this.unitsRequired = unitsRequired;
    }
}
