package com.bloodbank.service;

import com.bloodbank.exception.DonorIneligibleException;
import com.bloodbank.exception.InsufficientStockException;
import com.bloodbank.model.BloodGroup;
import com.bloodbank.model.BloodUnit;
import com.bloodbank.model.Donor;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

public class BloodBankService {
    // Maps each BloodGroup to a Min-Heap (PriorityQueue) sorted by earliest expiry date
    private final Map<BloodGroup, PriorityQueue<BloodUnit>> inventory;
    private final Map<String, Donor> donors;
    private int unitCounter = 1000;
    private int donorCounter = 100;

    public BloodBankService() {
        this.inventory = new EnumMap<>(BloodGroup.class);
        for (BloodGroup bg : BloodGroup.values()) {
            inventory.put(bg, new PriorityQueue<>());
        }
        this.donors = new LinkedHashMap<>();
    }

    // --- 1. DONOR REGISTRATION ---
    public Donor registerDonor(String name, int age, BloodGroup bloodGroup, String phone, LocalDate lastDonationDate) {
        String donorId = "D-" + (++donorCounter);
        Donor donor = new Donor(donorId, name, age, bloodGroup, phone, lastDonationDate);
        donors.put(donorId, donor);
        return donor;
    }

    // --- 2. RECORD DONATION & ADD TO INVENTORY ---
    public BloodUnit recordDonation(String donorId) throws DonorIneligibleException {
        Donor donor = donors.get(donorId.toUpperCase());
        if (donor == null) {
            throw new IllegalArgumentException("Donor ID not found: " + donorId);
        }

        LocalDate today = LocalDate.now();
        if (!donor.isEligibleToDonate(today)) {
            throw new DonorIneligibleException(
                    String.format("Donor %s (%s) is in cooldown. Eligible again in %d days.",
                            donor.getName(), donor.getDonorId(), donor.daysUntilEligible(today))
            );
        }

        String unitId = "BAG-" + (++unitCounter);
        BloodUnit newUnit = new BloodUnit(unitId, donor.getBloodGroup(), today);
        inventory.get(donor.getBloodGroup()).offer(newUnit);
        donor.setLastDonationDate(today);

        return newUnit;
    }

    // --- 3. PURGE EXPIRED UNITS ---
    public int purgeExpiredUnits() {
        LocalDate today = LocalDate.now();
        int removedCount = 0;

        for (PriorityQueue<BloodUnit> queue : inventory.values()) {
            // Because the queue is sorted by earliest expiry, we only check the head
            while (!queue.isEmpty() && queue.peek().isExpired(today)) {
                queue.poll();
                removedCount++;
            }
        }
        return removedCount;
    }

    // --- 4. EMERGENCY BLOOD REQUEST & 3-TIER MATCHING ---
    public BloodUnit fulfillBloodRequest(BloodGroup requestedGroup) throws InsufficientStockException {
        purgeExpiredUnits();

        // Tier 1: Exact blood group match (pulls unit closest to expiry)
        PriorityQueue<BloodUnit> exactQueue = inventory.get(requestedGroup);
        if (!exactQueue.isEmpty()) {
            return exactQueue.poll();
        }

        // Tier 2: Compatible blood group match in inventory (e.g., O- universal donor)
        for (BloodGroup compatibleGroup : requestedGroup.getCompatibleDonorGroups()) {
            if (compatibleGroup == requestedGroup) continue;
            PriorityQueue<BloodUnit> compQueue = inventory.get(compatibleGroup);
            if (!compQueue.isEmpty()) {
                return compQueue.poll();
            }
        }

        // Tier 3: Out of stock — throw exception so UI can trigger live donor call-out
        throw new InsufficientStockException(
                "No compatible blood units currently available in inventory for " + requestedGroup
        );
    }

    // --- 5. FIND LIVE ELIGIBLE DONORS FOR EMERGENCY CALL-OUT ---
    public List<Donor> findEligibleDonorsFor(BloodGroup requestedGroup) {
        LocalDate today = LocalDate.now();
        Set<BloodGroup> compatibleGroups = requestedGroup.getCompatibleDonorGroups();

        return donors.values().stream()
                .filter(d -> compatibleGroups.contains(d.getBloodGroup()))
                .filter(d -> d.isEligibleToDonate(today))
                .collect(Collectors.toList());
    }

    // --- GETTERS & HELPERS FOR UI / STORAGE ---
    public Map<BloodGroup, PriorityQueue<BloodUnit>> getInventory() {
        purgeExpiredUnits();
        return inventory;
    }

    public Collection<Donor> getAllDonors() {
        return donors.values();
    }

    public void loadDonor(Donor donor) {
        donors.put(donor.getDonorId(), donor);
        int num = Integer.parseInt(donor.getDonorId().replace("D-", ""));
        if (num > donorCounter) donorCounter = num;
    }

    public void loadBloodUnit(BloodUnit unit) {
        if (!unit.isExpired(LocalDate.now())) {
            inventory.get(unit.getBloodGroup()).offer(unit);
        }
        int num = Integer.parseInt(unit.getUnitId().replace("BAG-", ""));
        if (num > unitCounter) unitCounter = num;
    }
}