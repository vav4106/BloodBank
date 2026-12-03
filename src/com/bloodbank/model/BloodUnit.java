package com.bloodbank.model;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public class BloodUnit implements Comparable<BloodUnit> {
    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    public static final int SHELF_LIFE_DAYS = 42;

    private final String unitId;
    private final BloodGroup bloodGroup;
    private final LocalDate donationDate;
    private final LocalDate expiryDate;

    public BloodUnit(String unitId, BloodGroup bloodGroup, LocalDate donationDate) {
        this.unitId = unitId;
        this.bloodGroup = bloodGroup;
        this.donationDate = donationDate;
        this.expiryDate = donationDate.plusDays(SHELF_LIFE_DAYS);
    }

    public BloodUnit(String unitId, BloodGroup bloodGroup, LocalDate donationDate, LocalDate expiryDate) {
        this.unitId = unitId;
        this.bloodGroup = bloodGroup;
        this.donationDate = donationDate;
        this.expiryDate = expiryDate;
    }

    public boolean isExpired(LocalDate currentDate) {
        return expiryDate.isBefore(currentDate);
    }

    public String getUnitId() {
        return unitId;
    }

    public BloodGroup getBloodGroup() {
        return bloodGroup;
    }

    public LocalDate getDonationDate() {
        return donationDate;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    @Override
    public int compareTo(BloodUnit other) {
        return this.expiryDate.compareTo(other.expiryDate);
    }

    @Override
    public String toString() {
        return String.format("[%s | Type: %s | Donated: %s | Expires: %s]",
                unitId, bloodGroup, donationDate.format(DATE_FORMAT), expiryDate.format(DATE_FORMAT));
    }
}