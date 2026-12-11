package com.realestate.dao;

import com.realestate.model.Property;
import com.realestate.util.AppException;
import com.realestate.util.DBConnection;
import com.realestate.util.Db;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Repository
public class PropertyDAO {

    private static final Set<String> VALID_LISTING_TYPES = Set.of("SALE", "RENT");
    private static final Set<String> VALID_STATUSES = Set.of("AVAILABLE", "BOOKED", "SOLD", "RENTED");

    private final DBConnection dbConnection;

    public PropertyDAO(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    public List<Property> search(
            String location,
            String type,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            Integer minBedrooms,
            String status,
            String listingType,
            Integer agentId) {

        StringBuilder sql = new StringBuilder(
                "SELECT p.*, a.name AS agent_name FROM properties p " +
                "JOIN agents a ON p.agent_id = a.agent_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();

        if (location != null && !location.isBlank()) {
            sql.append("AND LOWER(p.location) LIKE ? ");
            params.add("%" + location.trim().toLowerCase() + "%");
        }
        if (type != null && !type.isBlank()) {
            sql.append("AND LOWER(p.type) = ? ");
            params.add(type.trim().toLowerCase());
        }
        if (minPrice != null) {
            sql.append("AND p.price >= ? ");
            params.add(minPrice);
        }
        if (maxPrice != null) {
            sql.append("AND p.price <= ? ");
            params.add(maxPrice);
        }
        if (minBedrooms != null) {
            sql.append("AND p.bedrooms >= ? ");
            params.add(minBedrooms);
        }
        if (status != null && !status.isBlank()) {
            sql.append("AND UPPER(p.status) = ? ");
            params.add(status.trim().toUpperCase());
        }
        if (listingType != null && !listingType.isBlank()) {
            sql.append("AND UPPER(p.listing_type) = ? ");
            params.add(listingType.trim().toUpperCase());
        }
        if (agentId != null) {
            sql.append("AND p.agent_id = ? ");
            params.add(agentId);
        }
        sql.append("ORDER BY p.property_id DESC");

        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql.toString(), PropertyDAO::mapProperty, params.toArray());
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Property findById(int propertyId) {
        String sql = "SELECT p.*, a.name AS agent_name FROM properties p " +
                "JOIN agents a ON p.agent_id = a.agent_id WHERE p.property_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryOne(conn, sql, PropertyDAO::mapProperty, propertyId)
                    .orElseThrow(() -> AppException.notFound("Property not found with ID: " + propertyId));
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Property create(Property property) {
        validate(property, true);
        String status = (property.getStatus() == null || property.getStatus().isBlank())
                ? "AVAILABLE"
                : property.getStatus().trim().toUpperCase();
        String listingType = property.getListingType().trim().toUpperCase();

        try (Connection conn = dbConnection.getConnection()) {
            ensureAgentExists(conn, property.getAgentId());
            String sql = "INSERT INTO properties (type, location, price, area, bedrooms, description, image_url, listing_type, status, agent_id) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
            int id = Db.executeInsert(conn, sql,
                    property.getType().trim(),
                    property.getLocation().trim(),
                    property.getPrice(),
                    property.getArea(),
                    property.getBedrooms(),
                    property.getDescription() != null ? property.getDescription().trim() : "",
                    resolveImageUrl(property.getImageUrl(), property.getType()),
                    listingType,
                    status,
                    property.getAgentId());
            return findById(id);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Property update(int propertyId, Property property) {
        validate(property, false);
        Property existing = findById(propertyId);
        String listingType = property.getListingType().trim().toUpperCase();
        String status = (property.getStatus() == null || property.getStatus().isBlank())
                ? existing.getStatus()
                : property.getStatus().trim().toUpperCase();
        if (!VALID_STATUSES.contains(status)) {
            throw AppException.badRequest("Invalid property status: " + status);
        }

        try (Connection conn = dbConnection.getConnection()) {
            ensureAgentExists(conn, property.getAgentId());
            String sql = "UPDATE properties SET type = ?, location = ?, price = ?, area = ?, bedrooms = ?, " +
                    "description = ?, image_url = ?, listing_type = ?, status = ?, agent_id = ? WHERE property_id = ?";
            Db.executeUpdate(conn, sql,
                    property.getType().trim(),
                    property.getLocation().trim(),
                    property.getPrice(),
                    property.getArea(),
                    property.getBedrooms(),
                    property.getDescription() != null ? property.getDescription().trim() : "",
                    resolveImageUrl(property.getImageUrl(), property.getType()),
                    listingType,
                    status,
                    property.getAgentId(),
                    propertyId);
            return findById(propertyId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Property updateStatus(int propertyId, String status) {
        if (status == null || !VALID_STATUSES.contains(status.trim().toUpperCase())) {
            throw AppException.badRequest("Status must be one of: AVAILABLE, BOOKED, SOLD, RENTED");
        }
        findById(propertyId);
        String sql = "UPDATE properties SET status = ? WHERE property_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            Db.executeUpdate(conn, sql, status.trim().toUpperCase(), propertyId);
            return findById(propertyId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public void delete(int propertyId) {
        findById(propertyId);
        String sql = "DELETE FROM properties WHERE property_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            Db.executeUpdate(conn, sql, propertyId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    private void ensureAgentExists(Connection conn, int agentId) throws SQLException {
        Integer found = Db.queryOne(conn,
                "SELECT agent_id FROM agents WHERE agent_id = ?",
                rs -> rs.getInt("agent_id"),
                agentId).orElse(null);
        if (found == null) {
            throw AppException.notFound("Assigned agent not found with ID: " + agentId);
        }
    }

    private void validate(Property p, boolean isCreate) {
        if (p == null) {
            throw AppException.badRequest("Property payload is required");
        }
        if (p.getType() == null || p.getType().isBlank()) {
            throw AppException.badRequest("Property type is required");
        }
        if (p.getLocation() == null || p.getLocation().isBlank()) {
            throw AppException.badRequest("Property location is required");
        }
        if (p.getPrice() == null || p.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw AppException.badRequest("Property price must be greater than zero");
        }
        if (p.getArea() == null || p.getArea().compareTo(BigDecimal.ZERO) <= 0) {
            throw AppException.badRequest("Property area must be greater than zero");
        }
        if (p.getBedrooms() < 0) {
            throw AppException.badRequest("Bedrooms cannot be negative");
        }
        if (p.getListingType() == null || !VALID_LISTING_TYPES.contains(p.getListingType().trim().toUpperCase())) {
            throw AppException.badRequest("Listing type must be SALE or RENT");
        }
        if (p.getAgentId() <= 0) {
            throw AppException.badRequest("Valid agent ID is required");
        }
        if (isCreate && p.getStatus() != null && !p.getStatus().isBlank()
                && !VALID_STATUSES.contains(p.getStatus().trim().toUpperCase())) {
            throw AppException.badRequest("Invalid property status");
        }
        if (p.getImageUrl() != null && !p.getImageUrl().isBlank()) {
            String url = p.getImageUrl().trim();
            if (url.length() > 500) {
                throw AppException.badRequest("Image URL must be 500 characters or fewer");
            }
            if (!(url.startsWith("/") || url.startsWith("http://") || url.startsWith("https://"))) {
                throw AppException.badRequest("Image URL must start with /, http://, or https://");
            }
        }
    }

    private static String resolveImageUrl(String imageUrl, String type) {
        if (imageUrl != null && !imageUrl.isBlank()) {
            return imageUrl.trim();
        }
        String t = type == null ? "" : type.trim().toLowerCase();
        return switch (t) {
            case "villa" -> "/images/properties/villa.jpg";
            case "plot" -> "/images/properties/plot.jpg";
            case "shop", "commercial" -> "/images/properties/shop.jpg";
            default -> "/images/properties/flat.jpg";
        };
    }

    static Property mapProperty(ResultSet rs) throws SQLException {
        Property p = new Property();
        p.setPropertyId(rs.getInt("property_id"));
        p.setType(rs.getString("type"));
        p.setLocation(rs.getString("location"));
        p.setPrice(rs.getBigDecimal("price"));
        p.setArea(rs.getBigDecimal("area"));
        p.setBedrooms(rs.getInt("bedrooms"));
        p.setDescription(rs.getString("description"));
        p.setImageUrl(resolveImageUrl(rs.getString("image_url"), p.getType()));
        p.setListingType(rs.getString("listing_type"));
        p.setStatus(rs.getString("status"));
        p.setAgentId(rs.getInt("agent_id"));
        p.setAgentName(rs.getString("agent_name"));
        return p;
    }
}
