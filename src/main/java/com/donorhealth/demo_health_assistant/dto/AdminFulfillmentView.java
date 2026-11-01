package com.donorhealth.demo_health_assistant.dto;

import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * Flattened admin row joining a hospital request to one blood bank offer.
 */
public class AdminFulfillmentView {

    private final Long fulfillmentId;
    private final Long requestId;
    private final String requestReference;
    private final String hospitalName;
    private final String hospitalCity;
    private final String hospitalContact;
    private final RequestUrgency urgency;
    private final LocalDate requiredDate;
    private final LocalTime requiredTime;
    private final RequestStatus requestStatus;
    private final String bankName;
    private final String bankCity;
    private final String bankAddress;
    private final String bankPhone;
    private final String bankContactName;
    private final FulfillmentStatus fulfillmentStatus;
    private final DeliveryStatus emailStatus;
    private final int unitsOffered;
    private final int unitsConfirmed;
    private final LocalDateTime appointmentAt;
    private final LocalDateTime respondedAt;
    private final LocalDateTime notifiedAt;
    private final LocalDateTime expiresAt;
    private final String adminNotes;
    private final String confirmedAllocation;
    private final List<BloodGroupQuantity> requestedItems;

    public AdminFulfillmentView(
            Long fulfillmentId,
            Long requestId,
            String requestReference,
            String hospitalName,
            String hospitalCity,
            String hospitalContact,
            RequestUrgency urgency,
            LocalDate requiredDate,
            LocalTime requiredTime,
            RequestStatus requestStatus,
            String bankName,
            String bankCity,
            String bankAddress,
            String bankPhone,
            String bankContactName,
            FulfillmentStatus fulfillmentStatus,
            DeliveryStatus emailStatus,
            int unitsOffered,
            int unitsConfirmed,
            LocalDateTime appointmentAt,
            LocalDateTime respondedAt,
            LocalDateTime notifiedAt,
            LocalDateTime expiresAt,
            String adminNotes,
            String confirmedAllocation,
            List<BloodGroupQuantity> requestedItems) {
        this.fulfillmentId = fulfillmentId;
        this.requestId = requestId;
        this.requestReference = requestReference;
        this.hospitalName = hospitalName;
        this.hospitalCity = hospitalCity;
        this.hospitalContact = hospitalContact;
        this.urgency = urgency;
        this.requiredDate = requiredDate;
        this.requiredTime = requiredTime;
        this.requestStatus = requestStatus;
        this.bankName = bankName;
        this.bankCity = bankCity;
        this.bankAddress = bankAddress;
        this.bankPhone = bankPhone;
        this.bankContactName = bankContactName;
        this.fulfillmentStatus = fulfillmentStatus;
        this.emailStatus = emailStatus;
        this.unitsOffered = unitsOffered;
        this.unitsConfirmed = unitsConfirmed;
        this.appointmentAt = appointmentAt;
        this.respondedAt = respondedAt;
        this.notifiedAt = notifiedAt;
        this.expiresAt = expiresAt;
        this.adminNotes = adminNotes;
        this.confirmedAllocation = confirmedAllocation;
        this.requestedItems = requestedItems;
    }

    public Long getFulfillmentId() {
        return fulfillmentId;
    }

    public Long getRequestId() {
        return requestId;
    }

    public String getRequestReference() {
        return requestReference;
    }

    public String getHospitalName() {
        return hospitalName;
    }

    public String getHospitalCity() {
        return hospitalCity;
    }

    public String getHospitalContact() {
        return hospitalContact;
    }

    public RequestUrgency getUrgency() {
        return urgency;
    }

    public LocalDate getRequiredDate() {
        return requiredDate;
    }

    public LocalTime getRequiredTime() {
        return requiredTime;
    }

    public RequestStatus getRequestStatus() {
        return requestStatus;
    }

    public String getBankName() {
        return bankName;
    }

    public String getBankCity() {
        return bankCity;
    }

    public String getBankAddress() {
        return bankAddress;
    }

    public String getBankPhone() {
        return bankPhone;
    }

    public String getBankContactName() {
        return bankContactName;
    }

    public FulfillmentStatus getFulfillmentStatus() {
        return fulfillmentStatus;
    }

    public DeliveryStatus getEmailStatus() {
        return emailStatus;
    }

    public int getUnitsOffered() {
        return unitsOffered;
    }

    public int getUnitsConfirmed() {
        return unitsConfirmed;
    }

    public LocalDateTime getAppointmentAt() {
        return appointmentAt;
    }

    public LocalDateTime getRespondedAt() {
        return respondedAt;
    }

    public LocalDateTime getNotifiedAt() {
        return notifiedAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }

    public String getAdminNotes() {
        return adminNotes;
    }

    public String getConfirmedAllocation() {
        return confirmedAllocation;
    }

    public List<BloodGroupQuantity> getRequestedItems() {
        return requestedItems;
    }

    public boolean isCanConfirm() {
        return fulfillmentStatus == FulfillmentStatus.ACCEPTED
                || fulfillmentStatus == FulfillmentStatus.SHORTLISTED;
    }

    public boolean isCanCancel() {
        return fulfillmentStatus == FulfillmentStatus.ACCEPTED
                || fulfillmentStatus == FulfillmentStatus.SHORTLISTED
                || fulfillmentStatus == FulfillmentStatus.CONFIRMED;
    }
}
