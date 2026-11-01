package com.donorhealth.demo_health_assistant.service;

import com.donorhealth.demo_health_assistant.dto.BloodBankMatchView;
import com.donorhealth.demo_health_assistant.dto.BloodGroupAvailability;
import com.donorhealth.demo_health_assistant.model.BloodInventory;
import com.donorhealth.demo_health_assistant.model.BloodRequest;
import com.donorhealth.demo_health_assistant.model.BloodRequestItem;
import com.donorhealth.demo_health_assistant.model.DeliveryStatus;
import com.donorhealth.demo_health_assistant.model.FulfillmentStatus;
import com.donorhealth.demo_health_assistant.model.OrganizationProfile;
import com.donorhealth.demo_health_assistant.model.RequestFulfillment;
import com.donorhealth.demo_health_assistant.repository.BloodInventoryRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Finds blood banks with live, unreserved stock for a request.
 *
 * <p>This service is read-only with respect to inventory. Reserved units are
 * subtracted in the query, so a bank with 2 available units is never shown as
 * having 5, and nothing is held until an admin confirms an appointment.</p>
 */
@Service
public class BloodBankMatchingService {

    private final BloodInventoryRepository inventoryRepository;
    private final double radiusKm;

    public BloodBankMatchingService(
            BloodInventoryRepository inventoryRepository,
            @Value("${app.bloodbank.matching.radius-km:50}") double radiusKm) {
        this.inventoryRepository = inventoryRepository;
        this.radiusKm = radiusKm;
    }

    @Transactional(readOnly = true)
    public List<MatchedBloodBank> findMatches(BloodRequest request) {
        Map<String, Integer> requested = requestedGroups(request);
        if (requested.isEmpty()) {
            return List.of();
        }

        List<BloodInventory> rows = inventoryRepository.findAvailableInventory(
                requested.keySet());

        Map<Long, List<BloodInventory>> byBank = rows.stream()
                .collect(Collectors.groupingBy(
                        row -> row.getOrganization().getId(),
                        LinkedHashMap::new,
                        Collectors.toList()));

        List<MatchedBloodBank> matches = new ArrayList<>();

        for (List<BloodInventory> bankRows : byBank.values()) {
            if (bankRows.isEmpty()) {
                continue;
            }

            OrganizationProfile bank = bankRows.get(0).getOrganization();
            if (!bank.isActive()) {
                continue;
            }

            if (bank.getUser() == null
                    || bank.getUser().getEmail() == null
                    || bank.getUser().getEmail().isBlank()) {
                continue;
            }

            Optional<Distance> distance = distanceTo(request, bank);
            if (distance.isEmpty()) {
                continue;
            }

            if (!distance.get().estimated()
                    && distance.get().kilometres() > radiusKm) {
                continue;
            }

            Map<String, Integer> availableByGroup = bankRows.stream()
                    .collect(Collectors.toMap(
                            BloodInventory::getBloodGroup,
                            BloodInventory::getAvailableUnits,
                            Integer::sum));

            List<BloodGroupAvailability> availability = new ArrayList<>();
            int totalOffered = 0;
            boolean fullyAvailable = true;

            for (Map.Entry<String, Integer> entry : requested.entrySet()) {
                int available = availableByGroup.getOrDefault(
                        entry.getKey(), 0);
                int offered = Math.min(entry.getValue(), available);

                availability.add(new BloodGroupAvailability(
                        entry.getKey(), entry.getValue(), available));

                totalOffered += offered;
                if (available < entry.getValue()) {
                    fullyAvailable = false;
                }
            }

            if (totalOffered <= 0) {
                continue;
            }

            matches.add(new MatchedBloodBank(
                    bank,
                    distance.get().kilometres(),
                    distance.get().estimated(),
                    fullyAvailable ? "FULL" : "PARTIAL",
                    List.copyOf(availability),
                    totalOffered));
        }

        matches.sort(Comparator
                .comparingDouble(MatchedBloodBank::distanceKm)
                .thenComparing(
                        Comparator.comparingInt(MatchedBloodBank::unitsOffered)
                                .reversed())
                .thenComparing(match -> match.bank().getUser().getName(),
                        String.CASE_INSENSITIVE_ORDER));

        return matches;
    }

    public List<BloodBankMatchView> toViews(
            List<MatchedBloodBank> matches,
            Map<Long, RequestFulfillment> fulfillmentsByBankId) {

        return matches.stream()
                .map(match -> {
                    RequestFulfillment fulfillment = fulfillmentsByBankId.get(
                            match.bank().getId());

                    return new BloodBankMatchView(
                            fulfillment == null ? null : fulfillment.getId(),
                            match.bank().getId(),
                            match.bank().getUser().getName(),
                            match.bank().getCity(),
                            match.bank().getAddress(),
                            match.distanceKm(),
                            match.distanceEstimated(),
                            match.capability(),
                            fulfillment == null
                                    ? FulfillmentStatus.PENDING
                                    : fulfillment.getStatus(),
                            fulfillment == null
                                    ? DeliveryStatus.PENDING
                                    : fulfillment.getEmailStatus(),
                            fulfillment == null
                                    ? match.unitsOffered()
                                    : fulfillment.getUnitsOffered(),
                            match.availability());
                })
                .toList();
    }

    public Map<String, Integer> requestedGroups(BloodRequest request) {
        Map<String, Integer> requested = new LinkedHashMap<>();

        if (!request.getItems().isEmpty()) {
            for (BloodRequestItem item : request.getItems()) {
                requested.merge(
                        item.getBloodGroup().toUpperCase(Locale.ROOT),
                        item.getUnitsRequired(),
                        Integer::sum);
            }
            return requested;
        }

        if (request.getBloodGroup() != null && request.getUnitsNeeded() > 0) {
            requested.put(
                    request.getBloodGroup().toUpperCase(Locale.ROOT),
                    request.getUnitsNeeded());
        }

        return requested;
    }

    private Optional<Distance> distanceTo(
            BloodRequest request,
            OrganizationProfile bank) {

        OrganizationProfile hospital = request.getHospitalOrganization();

        if (hospital != null
                && hospital.getLatitude() != null
                && hospital.getLongitude() != null
                && bank.getLatitude() != null
                && bank.getLongitude() != null) {

            return Optional.of(new Distance(
                    haversineKm(
                            hospital.getLatitude(),
                            hospital.getLongitude(),
                            bank.getLatitude(),
                            bank.getLongitude()),
                    false));
        }

        if (sameCity(request.getCity(), bank.getCity())) {
            return Optional.of(new Distance(0.0, true));
        }

        return Optional.empty();
    }

    private boolean sameCity(String first, String second) {
        return first != null
                && second != null
                && !first.isBlank()
                && first.trim().equalsIgnoreCase(second.trim());
    }

    private static double haversineKm(
            double lat1,
            double lon1,
            double lat2,
            double lon2) {

        double earthRadiusKm = 6371.0088;
        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);

        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2)
                * Math.sin(lonDistance / 2);

        return earthRadiusKm * 2 * Math.atan2(
                Math.sqrt(a), Math.sqrt(1 - a));
    }

    public record MatchedBloodBank(
            OrganizationProfile bank,
            double distanceKm,
            boolean distanceEstimated,
            String capability,
            List<BloodGroupAvailability> availability,
            int unitsOffered) {
    }

    private record Distance(double kilometres, boolean estimated) {
    }
}
