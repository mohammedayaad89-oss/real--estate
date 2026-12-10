package com.realestate.controller;

import com.realestate.dao.PropertyDAO;
import com.realestate.model.Property;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/properties")
public class PropertyController {

    private final PropertyDAO propertyDAO;

    public PropertyController(PropertyDAO propertyDAO) {
        this.propertyDAO = propertyDAO;
    }

    @GetMapping
    public List<Property> list(
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Integer minBedrooms,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String listingType,
            @RequestParam(required = false) Integer agentId) {
        return propertyDAO.search(location, type, minPrice, maxPrice, minBedrooms, status, listingType, agentId);
    }

    @GetMapping("/{id}")
    public Property getById(@PathVariable int id) {
        return propertyDAO.findById(id);
    }

    @PostMapping
    public ResponseEntity<Property> create(@RequestBody Property property) {
        return ResponseEntity.status(HttpStatus.CREATED).body(propertyDAO.create(property));
    }

    @PutMapping("/{id}")
    public Property update(@PathVariable int id, @RequestBody Property property) {
        return propertyDAO.update(id, property);
    }

    @PatchMapping("/{id}/status")
    public Property updateStatus(@PathVariable int id, @RequestBody Map<String, String> body) {
        return propertyDAO.updateStatus(id, body.get("status"));
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable int id) {
        propertyDAO.delete(id);
        return Map.of("message", "Property deleted successfully");
    }
}
