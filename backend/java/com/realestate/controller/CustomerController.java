package com.realestate.controller;

import com.realestate.dao.CustomerDAO;
import com.realestate.model.Customer;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerDAO customerDAO;

    public CustomerController(CustomerDAO customerDAO) {
        this.customerDAO = customerDAO;
    }

    @GetMapping
    public List<Customer> list(@RequestParam(required = false) String q) {
        return customerDAO.search(q);
    }

    @GetMapping("/{id}")
    public Customer getById(@PathVariable int id) {
        return customerDAO.findById(id);
    }

    @PostMapping
    public ResponseEntity<Customer> create(@RequestBody Customer customer) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerDAO.create(customer));
    }

    @PutMapping("/{id}")
    public Customer update(@PathVariable int id, @RequestBody Customer customer) {
        return customerDAO.update(id, customer);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable int id) {
        customerDAO.delete(id);
        return Map.of("message", "Customer deleted successfully");
    }
}
