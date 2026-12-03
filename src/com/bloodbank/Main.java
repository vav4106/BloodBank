package com.bloodbank;

import com.bloodbank.exception.DonorIneligibleException;
import com.bloodbank.exception.InsufficientStockException;
import com.bloodbank.model.BloodGroup;
import com.bloodbank.model.BloodUnit;
import com.bloodbank.model.Donor;
import com.bloodbank.service.BloodBankService;
import com.bloodbank.service.FileStorageService;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        BloodBankService bankService = new BloodBankService();
        FileStorageService storageService = new FileStorageService();
        storageService.loadAll(bankService);

        Scanner scanner = new Scanner(System.in);
        boolean running = true;

        System.out.println("====================================================");
        System.out.println("   BLOOD BANK & EMERGENCY DONOR MATCHING SYSTEM     ");
        System.out.println("====================================================");

        while (running) {
            System.out.println("\n--- MAIN MENU ---");
            System.out.println("1. Register New Donor");
            System.out.println("2. Record Blood Donation");
            System.out.println("3. Request Blood (Emergency Smart Match)");
            System.out.println("4. View Current Blood Inventory (FEFO Order)");
            System.out.println("5. View Registered Donors");
            System.out.println("6. Save & Exit");
            System.out.print("Enter choice (1-6): ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    handleRegisterDonor(scanner, bankService, storageService);
                    break;
                case "2":
                    handleRecordDonation(scanner, bankService, storageService);
                    break;
                case "3":
                    handleBloodRequest(scanner, bankService, storageService);
                    break;
                case "4":
                    displayInventory(bankService);
                    break;
                case "5":
                    displayDonors(bankService);
                    break;
                case "6":
                    storageService.saveAll(bankService);
                    System.out.println("Data saved to CSV. Exiting system...");
                    running = false;
                    break;
                default:
                    System.out.println("Invalid option. Please enter a number between 1 and 6.");
            }
        }
        scanner.close();
    }

    private static void handleRegisterDonor(Scanner scanner, BloodBankService service, FileStorageService storage) {
        try {
            System.out.print("Enter Donor Name: ");
            String name = scanner.nextLine().trim();

            System.out.print("Enter Age (18-65): ");
            int age = Integer.parseInt(scanner.nextLine().trim());

            System.out.print("Enter Blood Group (A+, A-, B+, B-, AB+, AB-, O+, O-): ");
            BloodGroup bg = BloodGroup.fromString(scanner.nextLine());

            System.out.print("Enter Phone Number: ");
            String phone = scanner.nextLine().trim();

            System.out.print("Last Donation Date (DD-MM-YYYY) or press Enter if never donated: ");
            String dateInput = scanner.nextLine().trim();
            LocalDate lastDate = dateInput.isEmpty() ? null : LocalDate.parse(dateInput, BloodUnit.DATE_FORMAT);

            Donor donor = service.registerDonor(name, age, bg, phone, lastDate);
            storage.saveAll(service);
            System.out.println("SUCCESS: Registered -> " + donor);
        } catch (DateTimeParseException e) {
            System.out.println("ERROR: Invalid date format. Use DD-MM-YYYY.");
        } catch (IllegalArgumentException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }
    

    private static void handleRecordDonation(Scanner scanner, BloodBankService service, FileStorageService storage) {
        try {
            System.out.print("Enter Donor ID (e.g., D-101): ");
            String donorId = scanner.nextLine().trim();

            BloodUnit unit = service.recordDonation(donorId);
            storage.saveAll(service);
            System.out.println("SUCCESS: Donation recorded! Added to inventory -> " + unit);
        } catch (DonorIneligibleException | IllegalArgumentException e) {
            System.out.println("DENIED: " + e.getMessage());
        }
    }

    private static void handleBloodRequest(Scanner scanner, BloodBankService service, FileStorageService storage) {
        try {
            System.out.print("Enter Required Patient Blood Group (e.g., AB+, O-): ");
            BloodGroup requested = BloodGroup.fromString(scanner.nextLine());

            try {
                BloodUnit allocated = service.fulfillBloodRequest(requested);
                storage.saveAll(service);
                if (allocated.getBloodGroup() == requested) {
                    System.out.println("MATCH FOUND (Exact): Allocated " + allocated);
                } else {
                    System.out.println("MATCH FOUND (Compatible Fallback): Allocated " + allocated + " for " + requested + " patient.");
                }
            } catch (InsufficientStockException e) {
                System.out.println("ALERT: " + e.getMessage());
                System.out.println("Searching registered donors for emergency call-out...");
                List<Donor> eligibleDonors = service.findEligibleDonorsFor(requested);

                if (eligibleDonors.isEmpty()) {
                    System.out.println("CRITICAL: No eligible compatible donors currently available.");
                } else {
                    System.out.println("ELIGIBLE COMPATIBLE DONORS TO CONTACT:");
                    for (Donor d : eligibleDonors) {
                        System.out.println(" -> " + d);
                    }
                }
            }
        } catch (IllegalArgumentException e) {
            System.out.println("ERROR: " + e.getMessage());
        }
    }

    private static void displayInventory(BloodBankService service) {
        System.out.println("\n--- CURRENT INVENTORY (Sorted by Earliest Expiry) ---");
        Map<BloodGroup, PriorityQueue<BloodUnit>> inv = service.getInventory();
        boolean empty = true;

        for (BloodGroup bg : BloodGroup.values()) {
            PriorityQueue<BloodUnit> queue = inv.get(bg);
            if (!queue.isEmpty()) {
                empty = false;
                System.out.printf("%-4s : %d unit(s) | Next expiring: %s%n",
                        bg, queue.size(), queue.peek());
            }
        }
        if (empty) {
            System.out.println("Inventory is currently empty.");
        }
    }

    private static void displayDonors(BloodBankService service) {
        System.out.println("\n--- REGISTERED DONORS ---");
        if (service.getAllDonors().isEmpty()) {
            System.out.println("No donors registered yet.");
            return;
        }
        for (Donor d : service.getAllDonors()) {
            System.out.println(d);
        }
    }
}