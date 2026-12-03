package com.bloodbank.model;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class Donor {
    private final String donorId;
    private String name;
    private int age;
    private final BloodGroup bloodGroup;
    private String phone;
    private LocalDate lastDonationDate; // Null if the donor has never donated yet

    public static final int COOLDOWN_DAYS = 90;

    public Donor(String donorId, String name, int age, BloodGroup bloodGroup, String phone, LocalDate lastDonationDate) {
        if (age < 18 || age > 65) {
            throw new IllegalArgumentException("Donor age must be between 18 and 65.");
        }
        this.donorId = donorId;
        this.name = name;
        this.age = age;
        this.bloodGroup = bloodGroup;
        this.phone = phone;
        this.lastDonationDate = lastDonationDate;
    }

    public boolean isEligibleToDonate(LocalDate today) {
        if (lastDonationDate == null) {
            return true;
        }
        long daysSinceLast = ChronoUnit.DAYS.between(lastDonationDate, today);
        return daysSinceLast >= COOLDOWN_DAYS;
    }

    public long daysUntilEligible(LocalDate today) {
        if (isEligibleToDonate(today)) {
            return 0;
        }
        return COOLDOWN_DAYS - ChronoUnit.DAYS.between(lastDonationDate, today);
    }

    public String getDonorId() {
        return donorId;
    }

    public String getName() {
        return name;
    }

    public int getAge() {
        return age;
    }

    public BloodGroup getBloodGroup() {
        return bloodGroup;
    }

    public String getPhone() {
        return phone;
    }

    public LocalDate getLastDonationDate() {
        return lastDonationDate;
    }

    public void setLastDonationDate(LocalDate lastDonationDate) {
        this.lastDonationDate = lastDonationDate;
    }

    @Override
    public String toString() {
        String lastDonatedStr = (lastDonationDate == null) ? "Never" : lastDonationDate.toString();
        return String.format("ID: %s | Name: %-15s | Age: %d | Group: %-3s | Phone: %s | Last Donation: %s",
                donorId, name, age, bloodGroup, phone, lastDonatedStr);
    }
}