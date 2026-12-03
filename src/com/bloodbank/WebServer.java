package com.bloodbank;

import com.bloodbank.exception.DonorIneligibleException;
import com.bloodbank.exception.InsufficientStockException;
import com.bloodbank.model.BloodGroup;
import com.bloodbank.model.BloodUnit;
import com.bloodbank.model.Donor;
import com.bloodbank.service.BloodBankService;
import com.bloodbank.service.FileStorageService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;

public class WebServer {
    private static final BloodBankService bankService = new BloodBankService();
    private static final FileStorageService storageService = new FileStorageService();

    public static void main(String[] args) throws IOException {
        storageService.loadAll(bankService);

        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", WebServer::handleDashboard);
        server.createContext("/register", WebServer::handleRegister);
        server.createContext("/donate", WebServer::handleDonate);
        server.createContext("/request", WebServer::handleRequest);

        server.setExecutor(null);
        server.start();
        System.out.println("====================================================");
        System.out.println(" Web Dashboard running at: http://localhost:" + port);
        System.out.println(" Press Ctrl+C in terminal to stop the server.");
        System.out.println("====================================================");
    }

    private static void handleDashboard(HttpExchange exchange) throws IOException {
        try {
            String query = exchange.getRequestURI().getRawQuery(); // use getRawQuery() so %2B isn't decoded twice!
            Map<String, String> params = parseParams(query);
            String msg = params.getOrDefault("msg", "");
            String type = params.getOrDefault("type", "info");
            String emergencyGroup = params.getOrDefault("emergency", "");

            String html = buildHtmlPage(msg, type, emergencyGroup);
            sendHtml(exchange, html);
        } catch (Exception e) {
            e.printStackTrace();
            sendHtml(exchange, "<h2>Server Error:</h2><pre>" + escapeHtml(e.toString()) + "</pre>");
        }
    }

    private static void handleRegister(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            redirect(exchange, "/", "", "info", "");
            return;
        }
        Map<String, String> form = parseFormBody(exchange);
        try {
            String name = form.get("name").trim();
            int age = Integer.parseInt(form.get("age").trim());
            BloodGroup bg = BloodGroup.fromString(form.get("bloodGroup"));
            String phone = form.get("phone").trim();
            String dateStr = form.getOrDefault("lastDate", "").trim();
            LocalDate lastDate = dateStr.isEmpty() ? null : LocalDate.parse(dateStr, BloodUnit.DATE_FORMAT);

            Donor donor = bankService.registerDonor(name, age, bg, phone, lastDate);
            storageService.saveAll(bankService);
            redirect(exchange, "/", "Registered donor " + donor.getName() + " (" + donor.getDonorId() + ")", "success", "");
        } catch (Exception e) {
            redirect(exchange, "/", "Registration Error: " + e.getMessage(), "error", "");
        }
    }

    private static void handleDonate(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            redirect(exchange, "/", "", "info", "");
            return;
        }
        Map<String, String> form = parseFormBody(exchange);
        try {
            String donorId = form.get("donorId").trim();
            BloodUnit unit = bankService.recordDonation(donorId);
            storageService.saveAll(bankService);
            redirect(exchange, "/", "Donation recorded! Added " + unit.getUnitId() + " (" + unit.getBloodGroup() + ", Expires: " + unit.getExpiryDate().format(BloodUnit.DATE_FORMAT) + ")", "success", "");
        } catch (DonorIneligibleException | IllegalArgumentException e) {
            redirect(exchange, "/", "Donation Denied: " + e.getMessage(), "error", "");
        }
    }

    private static void handleRequest(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            redirect(exchange, "/", "", "info", "");
            return;
        }
        Map<String, String> form = parseFormBody(exchange);
        try {
            BloodGroup requested = BloodGroup.fromString(form.get("bloodGroup"));
            try {
                BloodUnit allocated = bankService.fulfillBloodRequest(requested);
                storageService.saveAll(bankService);
                String matchType = (allocated.getBloodGroup() == requested) ? "Exact Match" : "Compatible Fallback";
                redirect(exchange, "/", matchType + ": Allocated " + allocated.getUnitId() + " (" + allocated.getBloodGroup() + ") for " + requested + " patient.", "success", "");
            } catch (InsufficientStockException e) {
                redirect(exchange, "/", "ALERT: " + e.getMessage() + " — Showing eligible donors below.", "error", requested.getLabel());
            }
        } catch (Exception e) {
            redirect(exchange, "/", "Request Error: " + e.getMessage(), "error", "");
        }
    }

    private static String buildHtmlPage(String msg, String type, String emergencyGroup) {
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>")
          .append("<meta name='viewport' content='width=device-width, initial-scale=1.0'>")
          .append("<title>Blood Bank & Donor Matching System</title>")
          .append("<style>")
          .append("body{font-family:system-ui,-apple-system,sans-serif;background:#f4f6f9;color:#1f2937;margin:0;padding:24px;}")
          .append(".container{max-width:1100px;margin:0 auto;}")
          .append("header{background:#b91c1c;color:#fff;padding:20px 28px;border-radius:12px;margin-bottom:24px;box-shadow:0 4px 12px rgba(185,28,28,0.2);}")
          .append("header h1{margin:0;font-size:1.6rem;} header p{margin:4px 0 0;opacity:0.9;font-size:0.95rem;}")
          .append(".alert{padding:14px 18px;border-radius:8px;margin-bottom:20px;font-weight:500;}")
          .append(".success{background:#dcfce7;color:#166534;border:1px solid #86efac;}")
          .append(".error{background:#fee2e2;color:#991b1b;border:1px solid #fca5a5;}")
          .append(".grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(310px,1fr));gap:20px;margin-bottom:24px;}")
          .append(".card{background:#fff;padding:20px;border-radius:12px;box-shadow:0 2px 8px rgba(0,0,0,0.06);}")
          .append(".card h2{margin-top:0;font-size:1.15rem;color:#b91c1c;border-bottom:2px solid #fee2e2;padding-bottom:8px;}")
          .append("label{display:block;font-size:0.85rem;font-weight:600;margin:10px 0 4px;color:#374151;}")
          .append("input,select{width:100%;padding:9px 10px;border:1px solid #d1d5db;border-radius:6px;box-sizing:border-box;font-size:0.95rem;}")
          .append("button{margin-top:14px;width:100%;padding:10px;background:#b91c1c;color:#fff;border:none;border-radius:6px;font-weight:600;cursor:pointer;font-size:0.95rem;}")
          .append("button:hover{background:#991b1b;}")
          .append(".stock-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:12px;}")
          .append(".stock-box{background:#fef2f2;border:1px solid #fecaca;border-radius:8px;padding:12px;text-align:center;}")
          .append(".stock-box .bg{font-size:1.3rem;font-weight:800;color:#b91c1c;}")
          .append(".stock-box .cnt{font-size:0.95rem;font-weight:600;margin-top:4px;}")
          .append(".stock-box .exp{font-size:0.75rem;color:#6b7280;margin-top:4px;}")
          .append("table{width:100%;border-collapse:collapse;margin-top:10px;font-size:0.9rem;}")
          .append("th,td{padding:10px 12px;text-align:left;border-bottom:1px solid #e5e7eb;}")
          .append("th{background:#f9fafb;font-weight:600;color:#374151;}")
          .append(".badge{padding:3px 8px;border-radius:12px;font-size:0.78rem;font-weight:600;}")
          .append(".elig{background:#dcfce7;color:#166534;} .wait{background:#fef3c7;color:#92400e;}")
          .append("</style></head><body><div class='container'>");

        sb.append("<header><h1>Blood Bank & Emergency Donor Matching System</h1>")
          .append("<p>FEFO Priority Inventory • 90-Day Cooldown Enforcement • Live Donor Fallback</p></header>");

        if (!msg.isEmpty()) {
            sb.append("<div class='alert ").append(escapeHtml(type)).append("'>")
              .append(escapeHtml(msg)).append("</div>");
        }

        // Emergency Call-out Panel if triggered
        if (!emergencyGroup.isEmpty()) {
            BloodGroup reqBg = BloodGroup.fromString(emergencyGroup);
            List<Donor> matches = bankService.findEligibleDonorsFor(reqBg);
            sb.append("<div class='card' style='border:2px solid #dc2626;margin-bottom:24px;'>")
              .append("<h2>Emergency Call-Out: Eligible Donors for ").append(reqBg).append("</h2>");
            if (matches.isEmpty()) {
                sb.append("<p>No eligible compatible donors currently available.</p>");
            } else {
                sb.append("<table><tr><th>ID</th><th>Name</th><th>Blood Group</th><th>Phone</th></tr>");
                for (Donor d : matches) {
                    sb.append("<tr><td>").append(d.getDonorId()).append("</td><td>")
                      .append(escapeHtml(d.getName())).append("</td><td><strong>")
                      .append(d.getBloodGroup()).append("</strong></td><td>")
                      .append(escapeHtml(d.getPhone())).append("</td></tr>");
                }
                sb.append("</table>");
            }
            sb.append("</div>");
        }

        // 3 Action Cards
        sb.append("<div class='grid'>");

        // Card 1: Register Donor
        sb.append("<div class='card'><h2>1. Register New Donor</h2><form method='POST' action='/register'>")
          .append("<label>Full Name</label><input name='name' required placeholder='e.g., Vaibhav Ranjan'>")
          .append("<label>Age (18-65)</label><input name='age' type='number' min='18' max='65' required>")
          .append("<label>Blood Group</label><select name='bloodGroup'>").append(bloodOptions()).append("</select>")
          .append("<label>Phone Number</label><input name='phone' required placeholder='e.g., 9931294872'>")
          .append("<label>Last Donation Date (DD-MM-YYYY, optional)</label><input name='lastDate' placeholder='Leave blank if never donated'>")
          .append("<button type='submit'>Register Donor</button></form></div>");

        // Card 2: Record Donation
        sb.append("<div class='card'><h2>2. Record Blood Donation</h2><form method='POST' action='/donate'>")
          .append("<label>Registered Donor ID</label><input name='donorId' required placeholder='e.g., D-101'>")
          .append("<p style='font-size:0.85rem;color:#6b7280;margin-top:12px;'>Automatically checks the 90-day recovery cooldown and assigns a 42-day expiry date.</p>")
          .append("<button type='submit'>Log Donation & Add Bag</button></form></div>");

        // Card 3: Emergency Request
        sb.append("<div class='card'><h2>3. Emergency Blood Request</h2><form method='POST' action='/request'>")
          .append("<label>Required Patient Blood Group</label><select name='bloodGroup'>").append(bloodOptions()).append("</select>")
          .append("<p style='font-size:0.85rem;color:#6b7280;margin-top:12px;'>1. Exact match (earliest expiry first)<br>2. Compatible stock fallback<br>3. Live eligible donor list</p>")
          .append("<button type='submit'>Allocate Blood Unit</button></form></div>");

        sb.append("</div>");

        // Inventory Overview
        Map<BloodGroup, PriorityQueue<BloodUnit>> inv = bankService.getInventory();
        sb.append("<div class='card' style='margin-bottom:24px;'><h2>Live Blood Inventory (FEFO Priority)</h2><div class='stock-grid'>");
        for (BloodGroup bg : BloodGroup.values()) {
            PriorityQueue<BloodUnit> q = inv.get(bg);
            String expText = q.isEmpty() ? "No stock" : "Next exp: " + q.peek().getExpiryDate().format(BloodUnit.DATE_FORMAT);
            sb.append("<div class='stock-box'><div class='bg'>").append(bg).append("</div>")
              .append("<div class='cnt'>").append(q.size()).append(" Unit(s)</div>")
              .append("<div class='exp'>").append(expText).append("</div></div>");
        }
        sb.append("</div></div>");

        // Registered Donors Table
        LocalDate today = LocalDate.now();
        sb.append("<div class='card'><h2>Registered Donors</h2>");
        if (bankService.getAllDonors().isEmpty()) {
            sb.append("<p>No donors registered yet.</p>");
        } else {
            sb.append("<table><tr><th>ID</th><th>Name</th><th>Age</th><th>Group</th><th>Phone</th><th>Last Donation</th><th>Status</th></tr>");
            for (Donor d : bankService.getAllDonors()) {
                String lastStr = (d.getLastDonationDate() == null) ? "Never" : d.getLastDonationDate().format(BloodUnit.DATE_FORMAT);
                String statusBadge = d.isEligibleToDonate(today)
                        ? "<span class='badge elig'>Eligible</span>"
                        : "<span class='badge wait'>Wait " + d.daysUntilEligible(today) + "d</span>";
                sb.append("<tr><td><strong>").append(d.getDonorId()).append("</strong></td><td>")
                  .append(escapeHtml(d.getName())).append("</td><td>")
                  .append(d.getAge()).append("</td><td><strong>")
                  .append(d.getBloodGroup()).append("</strong></td><td>")
                  .append(escapeHtml(d.getPhone())).append("</td><td>")
                  .append(lastStr).append("</td><td>").append(statusBadge).append("</td></tr>");
            }
            sb.append("</table>");
        }
        sb.append("</div></div></body></html>");
        return sb.toString();
    }

    private static String bloodOptions() {
        StringBuilder sb = new StringBuilder();
        for (BloodGroup bg : BloodGroup.values()) {
            sb.append("<option value='").append(bg.getLabel()).append("'>").append(bg.getLabel()).append("</option>");
        }
        return sb.toString();
    }

    private static void sendHtml(HttpExchange exchange, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void redirect(HttpExchange exchange, String path, String msg, String type, String emergency) throws IOException {
        String location = path + "?msg=" + urlEncode(msg) + "&type=" + urlEncode(type) + "&emergency=" + urlEncode(emergency);
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(303, -1);
        exchange.close();
    }

    private static Map<String, String> parseFormBody(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return parseParams(body);
    }

    private static Map<String, String> parseParams(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null || query.isEmpty()) return map;
        for (String pair : query.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String val = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(key, val);
        }
        return map;
    }

    private static String urlEncode(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}