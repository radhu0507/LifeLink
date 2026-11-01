package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.BloodRequestItemForm;
import com.donorhealth.demo_health_assistant.dto.HospitalBloodRequestForm;
import com.donorhealth.demo_health_assistant.model.BloodInventory;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.BloodRequestItem;
import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.OrganizationProfile;
import com.donorhealth.demo_health_assistant.model.RequestFulfillment;
import com.donorhealth.demo_health_assistant.model.RequestStatus;
import com.donorhealth.demo_health_assistant.model.RequestUrgency;
import com.donorhealth.demo_health_assistant.model.User;
import com.donorhealth.demo_health_assistant.repository.AdminNotificationRepository;
import com.donorhealth.demo_health_assistant.repository.BloodInventoryRepository;
import com.donorhealth.demo_health_assistant.repository.BloodRequestRepository;
import com.donorhealth.demo_health_assistant.repository.OrganizationProfileRepository;
import com.donorhealth.demo_health_assistant.repository.RequestFulfillmentRepository;
import com.donorhealth.demo_health_assistant.repository.UserRepository;
import com.donorhealth.demo_health_assistant.security.DonorTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class BloodBankWorkflowIntegrationTest {

    private static final AtomicLong SEQUENCE = new AtomicLong(1000);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationProfileRepository organizationRepository;

    @Autowired
    private BloodInventoryRepository inventoryRepository;

    @Autowired
    private BloodRequestRepository requestRepository;

    @Autowired
    private RequestFulfillmentRepository fulfillmentRepository;

    @Autowired
    private AdminNotificationRepository notificationRepository;

    @Autowired
    private HospitalRequestService hospitalRequestService;

    @MockitoBean
    private EmailService emailService;

    @Autowired
    private BloodBankResponseService responseService;

    @Autowired
    private BloodBankFulfillmentService fulfillmentService;

    @Autowired
    private DonorTokenService tokenService;

    @Test
    void acceptedOfferCanBeConfirmedAndCancelledWithReservationsReleased() {
        seedAdmin();
        Account hospital = seedOrganisation(
                "HOSPITAL", "City Hospital", "Chennai", true, null, null);
        Account bank = seedOrganisation(
                "BLOOD_BANK", "Life Blood Bank", "Chennai", true, null, null);
        BloodInventory oPositive = seedInventory(bank.org(), "O+", 5);
        BloodInventory abNegative = seedInventory(bank.org(), "AB-", 2);

        HospitalBloodRequestForm form = form("Chennai");
        form.getItems().add(item("O+", 3));
        form.getItems().add(item("AB-", 1));

        BloodRequest request = hospitalRequestService.submitHospitalRequest(
                form, hospital.user());

        assertEquals(RequestStatus.MATCHING, request.getStatus());
        assertEquals(2, request.getItems().size());
        assertEquals(4, request.getUnitsNeeded());

        List<RequestFulfillment> offers = fulfillmentRepository
                .findByBloodRequestIdOrderByCreatedAtAsc(request.getId());
        assertEquals(1, offers.size());
        RequestFulfillment offer = offers.get(0);
        assertEquals(bank.org().getId(), offer.getBloodBank().getId());
        assertEquals(4, offer.getUnitsOffered());
        assertEquals(FulfillmentStatus.PENDING, offer.getStatus());

        String rawToken = "accept-and-confirm-token";
        offer.setTokenHash(tokenService.hash(rawToken));
        fulfillmentRepository.saveAndFlush(offer);

        BloodBankResponseResult preview = responseService.preview(
                rawToken, "YES");
        assertEquals(
                BloodBankResponseResult.State.PENDING_CONFIRMATION,
                preview.state());

        RequestFulfillment stillPending = fulfillmentRepository
                .findDetailedById(offer.getId())
                .orElseThrow();
        assertEquals(FulfillmentStatus.PENDING, stillPending.getStatus());
        assertEquals(null, stillPending.getRespondedAt());

        BloodBankResponseResult accepted = responseService.respond(
                rawToken, "YES");
        assertEquals(BloodBankResponseResult.State.ACCEPTED, accepted.state());
        assertEquals(4, accepted.unitsOffered());
        assertEquals(1, notificationRepository.count());

        BloodBankResponseResult repeated = responseService.respond(
                rawToken, "NO");
        assertEquals(
                BloodBankResponseResult.State.ALREADY_RESPONDED,
                repeated.state());
        assertEquals(FulfillmentStatus.ACCEPTED, repeated.status());

        LocalDateTime appointment = LocalDateTime.now().plusDays(1);
        RequestFulfillment confirmed = fulfillmentService.confirm(
                offer.getId(), null, appointment, "Keep cold chain ready.");

        assertEquals(FulfillmentStatus.CONFIRMED, confirmed.getStatus());
        assertEquals(4, confirmed.getUnitsConfirmed());
        assertEquals("O+:3, AB-:1", confirmed.getConfirmedAllocation());
        assertEquals(2, inventoryRepository.countAvailableUnits(
                bank.org().getId(), "O+"));
        assertEquals(1, inventoryRepository.countAvailableUnits(
                bank.org().getId(), "AB-"));

        BloodRequest fulfilled = requestRepository.findById(request.getId())
                .orElseThrow();
        assertEquals(RequestStatus.FULFILLED, fulfilled.getStatus());
        assertItemFulfilled(fulfilled, "O+", 3);
        assertItemFulfilled(fulfilled, "AB-", 1);

        fulfillmentService.cancel(offer.getId(), "Patient transferred.");

        RequestFulfillment cancelled = fulfillmentRepository
                .findDetailedById(offer.getId())
                .orElseThrow();
        assertEquals(FulfillmentStatus.CANCELLED, cancelled.getStatus());
        assertEquals(0, cancelled.getUnitsConfirmed());
        assertEquals(5, inventoryRepository.countAvailableUnits(
                bank.org().getId(), "O+"));
        assertEquals(2, inventoryRepository.countAvailableUnits(
                bank.org().getId(), "AB-"));

        BloodRequest reopened = requestRepository.findById(request.getId())
                .orElseThrow();
        assertEquals(RequestStatus.MATCHING, reopened.getStatus());
        assertItemFulfilled(reopened, "O+", 0);
        assertItemFulfilled(reopened, "AB-", 0);

        assertTrue(oPositive.getAvailableUnits() >= 0);
        assertTrue(abNegative.getAvailableUnits() >= 0);
    }

    @Test
    void expiredTokenCanNeverBeAccepted() {
        Account hospital = seedOrganisation(
                "HOSPITAL", "City Hospital", "Chennai", true, null, null);
        Account bank = seedOrganisation(
                "BLOOD_BANK", "Life Blood Bank", "Chennai", true, null, null);
        seedInventory(bank.org(), "O+", 2);

        HospitalBloodRequestForm form = form("Chennai");
        form.getItems().add(item("O+", 2));

        BloodRequest request = hospitalRequestService.submitHospitalRequest(
                form, hospital.user());
        RequestFulfillment offer = fulfillmentRepository
                .findByBloodRequestIdOrderByCreatedAtAsc(request.getId())
                .get(0);

        String rawToken = "expired-token";
        offer.setTokenHash(tokenService.hash(rawToken));
        offer.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        fulfillmentRepository.saveAndFlush(offer);

        BloodBankResponseResult preview = responseService.preview(
                rawToken, "YES");
        assertEquals(BloodBankResponseResult.State.EXPIRED, preview.state());

        BloodBankResponseResult response = responseService.respond(
                rawToken, "YES");
        assertEquals(BloodBankResponseResult.State.EXPIRED, response.state());

        RequestFulfillment expired = fulfillmentRepository
                .findDetailedById(offer.getId())
                .orElseThrow();
        assertEquals(FulfillmentStatus.EXPIRED, expired.getStatus());
        assertEquals(0, expired.getUnitsConfirmed());
        assertEquals(2, inventoryRepository.countAvailableUnits(
                bank.org().getId(), "O+"));
    }

    @Test
    void confirmationCannotReserveMoreThanTheBankOffered() {
        Account hospital = seedOrganisation(
                "HOSPITAL", "City Hospital", "Chennai", true, null, null);
        Account bank = seedOrganisation(
                "BLOOD_BANK", "Life Blood Bank", "Chennai", true, null, null);
        seedInventory(bank.org(), "O+", 5);

        HospitalBloodRequestForm form = form("Chennai");
        form.getItems().add(item("O+", 5));

        BloodRequest request = hospitalRequestService.submitHospitalRequest(
                form, hospital.user());
        RequestFulfillment offer = fulfillmentRepository
                .findByBloodRequestIdOrderByCreatedAtAsc(request.getId())
                .get(0);

        String rawToken = "offered-cap-token";
        offer.setTokenHash(tokenService.hash(rawToken));
        offer.setExpiresAt(LocalDateTime.now().plusHours(1));
        fulfillmentRepository.saveAndFlush(offer);

        responseService.respond(rawToken, "YES");

        RequestFulfillment accepted = fulfillmentRepository
                .findDetailedById(offer.getId())
                .orElseThrow();
        accepted.setUnitsOffered(2);
        fulfillmentRepository.saveAndFlush(accepted);

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> fulfillmentService.confirm(
                        offer.getId(),
                        3,
                        LocalDateTime.now().plusDays(1),
                        null));

        assertTrue(error.getMessage().contains("Only 2 unit(s)"));
        assertEquals(5, inventoryRepository.countAvailableUnits(
                bank.org().getId(), "O+"));

        RequestFulfillment unchanged = fulfillmentRepository
                .findDetailedById(offer.getId())
                .orElseThrow();
        assertEquals(FulfillmentStatus.ACCEPTED, unchanged.getStatus());
        assertEquals(0, unchanged.getUnitsConfirmed());

        BloodRequest stillMatching = requestRepository
                .findById(request.getId())
                .orElseThrow();
        assertEquals(RequestStatus.MATCHING, stillMatching.getStatus());
    }

    @Test
    void matchingOnlyIncludesActiveReachableBanksWithAvailableStock() {
        Account hospital = seedOrganisation(
                "HOSPITAL", "City Hospital", "Chennai", true, 13.0827, 80.2707);

        Account near = seedOrganisation(
                "BLOOD_BANK", "Near Bank", "Chennai", true, 13.0900, 80.2800);
        Account sameCityNoCoordinates = seedOrganisation(
                "BLOOD_BANK", "Same City Bank", "Chennai", true, null, null);
        Account inactive = seedOrganisation(
                "BLOOD_BANK", "Paused Bank", "Chennai", false, null, null);
        Account otherCity = seedOrganisation(
                "BLOOD_BANK", "Other City Bank", "Mumbai", true, null, null);
        Account tooFar = seedOrganisation(
                "BLOOD_BANK", "Far Bank", "Chennai", true, 28.6139, 77.2090);
        Account blankPhone = seedOrganisation(
                "BLOOD_BANK", "No Phone Bank", "Chennai", true, null, null);
        blankPhone.user().setPhone(" ");
        userRepository.saveAndFlush(blankPhone.user());

        seedInventory(near.org(), "O+", 3);
        seedInventory(sameCityNoCoordinates.org(), "O+", 3);
        seedInventory(inactive.org(), "O+", 3);
        seedInventory(otherCity.org(), "O+", 3);
        seedInventory(tooFar.org(), "O+", 3);
        seedInventory(blankPhone.org(), "O+", 3);

        BloodInventory fullyReserved = seedInventory(
                seedOrganisation(
                        "BLOOD_BANK", "Reserved Bank", "Chennai", true,
                        null, null).org(),
                "O+",
                3);
        fullyReserved.setReservedUnits(3);
        inventoryRepository.saveAndFlush(fullyReserved);

        HospitalBloodRequestForm form = form("Chennai");
        form.getItems().add(item("O+", 2));

        BloodRequest request = hospitalRequestService.submitHospitalRequest(
                form, hospital.user());

        Set<Long> matchedBankIds = fulfillmentRepository
                .findByBloodRequestIdOrderByCreatedAtAsc(request.getId())
                .stream()
                .map(offer -> offer.getBloodBank().getId())
                .collect(Collectors.toSet());

        assertEquals(3, matchedBankIds.size());
        assertTrue(matchedBankIds.contains(near.org().getId()));
        assertTrue(matchedBankIds.contains(
                sameCityNoCoordinates.org().getId()));
        assertFalse(matchedBankIds.contains(inactive.org().getId()));
        assertFalse(matchedBankIds.contains(otherCity.org().getId()));
        assertFalse(matchedBankIds.contains(tooFar.org().getId()));
        assertTrue(matchedBankIds.contains(blankPhone.org().getId()));

        RequestFulfillment nearbyOffer = fulfillmentRepository
                .findByBloodRequestIdOrderByCreatedAtAsc(request.getId())
                .stream()
                .filter(offer -> offer.getBloodBank().getId()
                        .equals(near.org().getId()))
                .findFirst()
                .orElseThrow();
        assertEquals(2, nearbyOffer.getUnitsOffered());
        assertNotNull(nearbyOffer.getExpiresAt());
    }

    @Test
    void hospitalRequestRejectsInvalidBloodGroup() {
        Account hospital = seedOrganisation(
                "HOSPITAL", "City Hospital", "Chennai", true, null, null);

        HospitalBloodRequestForm form = form("Chennai");
        form.getItems().add(item("X+", 2));

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> hospitalRequestService.submitHospitalRequest(
                        form, hospital.user()));

        assertTrue(error.getMessage().contains("Invalid blood group"));
    }

    @Test
    void hospitalRequestRejectsZeroOrNegativeUnits() {
        Account hospital = seedOrganisation(
                "HOSPITAL", "City Hospital", "Chennai", true, null, null);

        HospitalBloodRequestForm form = form("Chennai");
        form.getItems().add(item("O+", 0));

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class,
                () -> hospitalRequestService.submitHospitalRequest(
                        form, hospital.user()));

        assertTrue(error.getMessage().contains("between 1 and 50"));
    }

    @Test
    void hospitalRequestRejectsNonHospitalAccounts() {
        Account donor = seedOrganisation(
                "INDIVIDUAL", "Rahul", "Chennai", true, null, null);

        HospitalBloodRequestForm form = form("Chennai");
        form.getItems().add(item("O+", 2));

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> hospitalRequestService.submitHospitalRequest(
                        form, donor.user()));

        assertTrue(error.getMessage().contains("Only hospital accounts"));
    }

    private void seedAdmin() {
        saveUser("ADMIN", "Admin", nextPhone());
    }

    private Account seedOrganisation(
            String role,
            String name,
            String city,
            boolean active,
            Double latitude,
            Double longitude) {

        User user = saveUser(role, name, nextPhone());
        OrganizationProfile organization = new OrganizationProfile();
        organization.setUser(user);
        organization.setAddress("1 Main Road");
        organization.setCity(city);
        organization.setLicenseNumber("LIC-" + SEQUENCE.incrementAndGet());
        organization.setActive(active);
        organization.setLatitude(latitude);
        organization.setLongitude(longitude);
        return new Account(user, organizationRepository.save(organization));
    }

    private User saveUser(String role, String name, String phone) {
        long sequence = SEQUENCE.incrementAndGet();
        User user = new User();
        user.setName(name);
        user.setPhone(phone);
        user.setEmail("user" + sequence + "@example.test");
        user.setPasswordHash("not-used");
        user.setRole(role);
        user.setVerified(true);
        user.setEmailVerified(true);
        return userRepository.saveAndFlush(user);
    }

    private BloodInventory seedInventory(
            OrganizationProfile organization,
            String bloodGroup,
            int units) {

        return inventoryRepository.saveAndFlush(
                new BloodInventory(organization, bloodGroup, units));
    }

    private HospitalBloodRequestForm form(String city) {
        HospitalBloodRequestForm form = new HospitalBloodRequestForm();
        form.setPatientName("Ward 4");
        form.setHospitalName("City Hospital");
        form.setHospitalAddress("1 Main Road");
        form.setCity(city);
        form.setContactNumber("9876543210");
        form.setUrgency(RequestUrgency.URGENT);
        form.setRequiredDate(LocalDate.now().plusDays(2));
        form.setRequiredTime(LocalTime.of(12, 0));
        return form;
    }

    private BloodRequestItemForm item(String bloodGroup, int units) {
        BloodRequestItemForm item = new BloodRequestItemForm();
        item.setBloodGroup(bloodGroup);
        item.setUnitsRequired(units);
        return item;
    }

    private String nextPhone() {
        return String.format("9%09d", SEQUENCE.incrementAndGet());
    }

    private void assertItemFulfilled(
            BloodRequest request,
            String bloodGroup,
            int expected) {

        BloodRequestItem item = request.getItems().stream()
                .filter(candidate -> candidate.getBloodGroup()
                        .equals(bloodGroup))
                .findFirst()
                .orElseThrow();
        assertEquals(expected, item.getUnitsFulfilled());
    }

    private record Account(User user, OrganizationProfile org) {
    }
}
