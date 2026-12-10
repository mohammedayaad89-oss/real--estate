package com.realestate.controller;

import com.realestate.dao.RentalDAO;
import com.realestate.model.Rental;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rentals")
public class RentalController {

    private final RentalDAO rentalDAO;

    public RentalController(RentalDAO rentalDAO) {
        this.rentalDAO = rentalDAO;
    }

    @GetMapping
    public List<Rental> list() {
        return rentalDAO.findAll();
    }

    @GetMapping("/{id}")
    public Rental getById(@PathVariable int id) {
        return rentalDAO.findById(id);
    }

    @PostMapping
    public ResponseEntity<Rental> startRental(@RequestBody Rental request) {
        Rental created = rentalDAO.startRental(
                request.getPropertyId(),
                request.getTenantId(),
                request.getMonthlyRent(),
                request.getStartDate(),
                request.getEndDate()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}/end")
    public Rental endRental(@PathVariable int id, @RequestBody(required = false) Map<String, String> body) {
        LocalDate endDate = null;
        if (body != null && body.get("endDate") != null && !body.get("endDate").isBlank()) {
            endDate = LocalDate.parse(body.get("endDate"));
        }
        return rentalDAO.endRental(id, endDate);
    }
}
