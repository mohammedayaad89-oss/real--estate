package com.realestate.controller;

import com.realestate.dao.ReportDAO;
import com.realestate.model.Agent;
import com.realestate.model.Payment;
import com.realestate.model.Property;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportDAO reportDAO;

    public ReportController(ReportDAO reportDAO) {
        this.reportDAO = reportDAO;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        return reportDAO.getDashboardSummary();
    }

    @GetMapping("/availability")
    public List<Property> availability(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String listingType) {
        return reportDAO.getAvailabilityReport(status, listingType);
    }

    @GetMapping("/sales")
    public List<Map<String, Object>> sales() {
        return reportDAO.getSalesReport();
    }

    @GetMapping("/rentals")
    public List<Map<String, Object>> rentals() {
        return reportDAO.getRentalReport();
    }

    @GetMapping("/customers")
    public List<Map<String, Object>> customers() {
        return reportDAO.getCustomerReport();
    }

    @GetMapping("/payments")
    public List<Payment> payments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String type) {
        return reportDAO.getPaymentReport(from, to, type);
    }

    @GetMapping("/outstanding")
    public List<Map<String, Object>> outstanding() {
        return reportDAO.getOutstandingBalanceReport();
    }

    @GetMapping("/commissions")
    public List<Agent> commissions() {
        return reportDAO.getAgentCommissionReport();
    }
}
