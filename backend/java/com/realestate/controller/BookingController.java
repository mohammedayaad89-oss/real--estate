package com.realestate.controller;

import com.realestate.dao.BookingDAO;
import com.realestate.model.Booking;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingDAO bookingDAO;

    public BookingController(BookingDAO bookingDAO) {
        this.bookingDAO = bookingDAO;
    }

    @GetMapping
    public List<Booking> list() {
        return bookingDAO.findAll();
    }

    @GetMapping("/{id}")
    public Booking getById(@PathVariable int id) {
        return bookingDAO.findById(id);
    }

    @PostMapping
    public ResponseEntity<Booking> create(@RequestBody Booking request) {
        Booking created = bookingDAO.createBooking(
                request.getPropertyId(),
                request.getCustomerId(),
                request.getBookingDate(),
                request.getVisitDate(),
                request.getAdvance()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}/schedule-visit")
    public Booking scheduleVisit(@PathVariable int id, @RequestBody Map<String, String> body) {
        String dateStr = body != null ? body.get("visitDate") : null;
        LocalDate visitDate = (dateStr != null && !dateStr.isBlank()) ? LocalDate.parse(dateStr) : null;
        return bookingDAO.scheduleVisit(id, visitDate);
    }

    @PutMapping("/{id}/confirm")
    public Booking confirm(@PathVariable int id) {
        return bookingDAO.confirmBooking(id);
    }

    @PutMapping("/{id}/cancel")
    public Booking cancel(@PathVariable int id) {
        return bookingDAO.cancelBooking(id);
    }

    @PutMapping("/{id}/complete-sale")
    public Booking completeSale(@PathVariable int id, @RequestBody(required = false) Map<String, Object> body) {
        BigDecimal finalPayment = null;
        if (body != null && body.get("finalPaymentAmount") != null) {
            String raw = body.get("finalPaymentAmount").toString().trim();
            if (!raw.isEmpty()) {
                finalPayment = new BigDecimal(raw);
            }
        }
        return bookingDAO.completeSale(id, finalPayment);
    }
}
