package com.realestate.controller;

import com.realestate.dao.PropertyDAO;
import com.realestate.model.Property;
import com.realestate.util.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/properties")
public class PropertyController {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("jpg", "jpeg", "png", "webp");
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Path UPLOAD_DIR = Paths.get("uploads", "properties");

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

    @PostMapping("/upload-image")
    public Map<String, String> uploadImage(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw AppException.badRequest("Please choose an image file to upload");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw AppException.badRequest("Image file must be 5 MB or smaller");
        }
        String original = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase() : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw AppException.badRequest("Only JPG, PNG, and WebP images are supported");
        }

        try {
            Files.createDirectories(UPLOAD_DIR);
            String filename = UUID.randomUUID() + "." + ext;
            Path target = UPLOAD_DIR.resolve(filename);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return Map.of("imageUrl", "/uploads/properties/" + filename);
        } catch (IOException e) {
            throw AppException.internal("Failed to store uploaded image", e);
        }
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
