package com.bloodbank.service;

import com.bloodbank.model.BloodGroup;
import com.bloodbank.model.BloodUnit;
import com.bloodbank.model.Donor;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.PriorityQueue;

public class FileStorageService {
    private static final String DATA_DIR = "data";
    private static final String DONORS_FILE = DATA_DIR + "/donors.csv";
    private static final String INVENTORY_FILE = DATA_DIR + "/inventory.csv";

    public FileStorageService() {
        try {
            Files.createDirectories(Paths.get(DATA_DIR));
        } catch (IOException e) {
            System.err.println("Warning: Could not create data directory: " + e.getMessage());
        }
    }

    public void saveAll(BloodBankService service) {
        saveDonors(service);
        saveInventory(service);
    }

    public void loadAll(BloodBankService service) {
        loadDonors(service);
        loadInventory(service);
    }

    private void saveDonors(BloodBankService service) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(DONORS_FILE))) {
            writer.println("donorId,name,age,bloodGroup,phone,lastDonationDate");
            for (Donor d : service.getAllDonors()) {
                String lastDate = (d.getLastDonationDate() == null) ? "NONE" : d.getLastDonationDate().toString();
                writer.printf("%s,%s,%d,%s,%s,%s%n",
                        d.getDonorId(), d.getName(), d.getAge(),
                        d.getBloodGroup().getLabel(), d.getPhone(), lastDate);
            }
        } catch (IOException e) {
            System.err.println("Error saving donors: " + e.getMessage());
        }
    }

    private void loadDonors(BloodBankService service) {
        Path path = Paths.get(DONORS_FILE);
        if (!Files.exists(path)) return;

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            String line = reader.readLine(); // skip header
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split(",");
                String id = parts[0];
                String name = parts[1];
                int age = Integer.parseInt(parts[2]);
                BloodGroup bg = BloodGroup.fromString(parts[3]);
                String phone = parts[4];
                LocalDate lastDate = parts[5].equals("NONE") ? null : LocalDate.parse(parts[5]);

                service.loadDonor(new Donor(id, name, age, bg, phone, lastDate));
            }
        } catch (Exception e) {
            System.err.println("Error loading donors: " + e.getMessage());
        }
    }

    private void saveInventory(BloodBankService service) {
        try (PrintWriter writer = new PrintWriter(new FileWriter(INVENTORY_FILE))) {
            writer.println("unitId,bloodGroup,donationDate,expiryDate");
            for (PriorityQueue<BloodUnit> queue : service.getInventory().values()) {
                for (BloodUnit unit : queue) {
                    writer.printf("%s,%s,%s,%s%n",
                            unit.getUnitId(), unit.getBloodGroup().getLabel(),
                            unit.getDonationDate(), unit.getExpiryDate());
                }
            }
        } catch (IOException e) {
            System.err.println("Error saving inventory: " + e.getMessage());
        }
    }

    private void loadInventory(BloodBankService service) {
        Path path = Paths.get(INVENTORY_FILE);
        if (!Files.exists(path)) return;

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            String line = reader.readLine(); // skip header
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                String[] parts = line.split(",");
                String unitId = parts[0];
                BloodGroup bg = BloodGroup.fromString(parts[1]);
                LocalDate donationDate = LocalDate.parse(parts[2]);
                LocalDate expiryDate = LocalDate.parse(parts[3]);

                service.loadBloodUnit(new BloodUnit(unitId, bg, donationDate, expiryDate));
            }
        } catch (Exception e) {
            System.err.println("Error loading inventory: " + e.getMessage());
        }
    }
}