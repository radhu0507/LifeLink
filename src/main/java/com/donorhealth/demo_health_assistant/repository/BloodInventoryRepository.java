package com.donorhealth.demo_health_assistant.repository;

import com.donorhealth.demo_health_assistant.model.BloodInventory;
import com.donorhealth.demo_health_assistant.model.OrganizationProfile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BloodInventoryRepository extends JpaRepository<BloodInventory, Long> {

    List<BloodInventory> findByOrganization(OrganizationProfile organization);

    List<BloodInventory> findByOrganizationId(Long organizationId);

    Optional<BloodInventory> findByOrganizationIdAndBloodGroup(
            Long organizationId,
            String bloodGroup);

    /**
     * Rows that can actually contribute to one of the requested groups.
     * Comparison happens in the database so reserved stock is never offered.
     */
    @EntityGraph(attributePaths = {"organization", "organization.user"})
    @Query("""
            select i
              from BloodInventory i
             where i.bloodGroup in :bloodGroups
               and i.units > i.reservedUnits
               and i.organization.active = true
               and i.organization.user.role = 'BLOOD_BANK'
            """)
    List<BloodInventory> findAvailableInventory(
            @Param("bloodGroups") Collection<String> bloodGroups);

    @Query("""
            select coalesce(sum(i.units - i.reservedUnits), 0)
              from BloodInventory i
             where i.organization.id = :organizationId
               and i.bloodGroup = :bloodGroup
            """)
    long countAvailableUnits(
            @Param("organizationId") Long organizationId,
            @Param("bloodGroup") String bloodGroup);

    /**
     * Atomic reservation. The condition and the increment run in one UPDATE,
     * so two hospitals can never reserve the same last unit.
     *
     * @return 1 when the reservation succeeded, 0 when stock was insufficient
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update BloodInventory i
               set i.reservedUnits = i.reservedUnits + :units
             where i.id = :inventoryId
               and :units > 0
               and i.units - i.reservedUnits >= :units
            """)
    int reserveIfAvailable(
            @Param("inventoryId") Long inventoryId,
            @Param("units") int units);

    @Modifying(flushAutomatically = true)
    @Query("""
            update BloodInventory i
               set i.reservedUnits =
                   case when i.reservedUnits >= :units
                        then i.reservedUnits - :units
                        else 0 end
             where i.id = :inventoryId
            """)
    int releaseReservation(
            @Param("inventoryId") Long inventoryId,
            @Param("units") int units);

    /**
     * Converts a reservation into a completed issue when blood is handed over.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update BloodInventory i
               set i.units = i.units - :units,
                   i.reservedUnits =
                       case when i.reservedUnits >= :units
                            then i.reservedUnits - :units
                            else 0 end
             where i.id = :inventoryId
               and i.units >= :units
            """)
    int consumeReserved(
            @Param("inventoryId") Long inventoryId,
            @Param("units") int units);
}
