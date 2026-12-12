package com.realestate.controller;

import com.realestate.dao.PaymentDAO;
import com.realestate.model.Payment;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentDAO paymentDAO;

    public PaymentController(PaymentDAO paymentDAO) {
        this.paymentDAO = paymentDAO;
    }

    @GetMapping
    public List<Payment> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Integer customerId,
            @RequestParam(required = false) Integer propertyId) {
        return paymentDAO.findAll(type, customerId, propertyId);
    }

    @PostMapping
    public ResponseEntity<Payment> recordPayment(@RequestBody Payment payment) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentDAO.recordPayment(payment));
    }

    @GetMapping("/outstanding")
    public Object getOutstanding(
            @RequestParam(required = false) Integer customerId,
            @RequestParam(required = false) Integer propertyId) {
        if (customerId != null && propertyId != null) {
            return paymentDAO.getOutstandingBalance(customerId, propertyId);
        }
        return paymentDAO.getAllOutstandingBalances();
    }
}
