package com.realestate.dao;

import com.realestate.model.Rental;
import com.realestate.util.AppException;
import com.realestate.util.DBConnection;
import com.realestate.util.Db;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

@Repository
public class RentalDAO {

    private final DBConnection dbConnection;

    public RentalDAO(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    private static final String SELECT_RENTALS =
            "SELECT r.rental_id, r.property_id, r.tenant_id, r.monthly_rent, r.start_date, r.end_date, r.status, " +
            "  p.type AS property_type, p.location AS property_location, " +
            "  c.name AS tenant_name, c.phone AS tenant_phone " +
            "FROM rentals r " +
            "JOIN properties p ON r.property_id = p.property_id " +
            "JOIN customers c ON r.tenant_id = c.customer_id ";

    public List<Rental> findAll() {
        String sql = SELECT_RENTALS + "ORDER BY r.rental_id DESC";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, RentalDAO::mapRental);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Rental findById(int rentalId) {
        String sql = SELECT_RENTALS + "WHERE r.rental_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryOne(conn, sql, RentalDAO::mapRental, rentalId)
                    .orElseThrow(() -> AppException.notFound("Rental not found with ID: " + rentalId));
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    /**
     * Starts an active rental lease and marks the property RENTED in a single transaction.
     */
    public Rental startRental(int propertyId, int tenantId, BigDecimal monthlyRent, LocalDate startDate, LocalDate endDate) {
        if (propertyId <= 0 || tenantId <= 0) {
            throw AppException.badRequest("Valid property ID and tenant ID are required");
        }
        if (monthlyRent == null || monthlyRent.compareTo(BigDecimal.ZERO) <= 0) {
            throw AppException.badRequest("Monthly rent must be greater than zero");
        }
        LocalDate effectiveStart = startDate != null ? startDate : LocalDate.now();
        if (endDate != null && endDate.isBefore(effectiveStart)) {
            throw AppException.badRequest("End date cannot be before start date");
        }

        int newRentalId = Db.inTransaction(dbConnection, conn -> {
            PropertyInfo prop = Db.queryOne(conn,
                            "SELECT property_id, listing_type, status FROM properties WHERE property_id = ? FOR UPDATE",
                            rs -> new PropertyInfo(
                                    rs.getInt("property_id"),
                                    rs.getString("listing_type"),
                                    rs.getString("status")
                            ),
                            propertyId)
                    .orElseThrow(() -> AppException.notFound("Property not found with ID: " + propertyId));

            if (!"AVAILABLE".equalsIgnoreCase(prop.status)) {
                throw AppException.conflict("Property is not available for rent (current status: " + prop.status + ")");
            }
            if (!"RENT".equalsIgnoreCase(prop.listingType)) {
                throw AppException.badRequest("Only RENT properties can be leased via Rentals");
            }

            Integer tenantExists = Db.queryOne(conn,
                    "SELECT customer_id FROM customers WHERE customer_id = ?",
                    rs -> rs.getInt("customer_id"),
                    tenantId).orElse(null);
            if (tenantExists == null) {
                throw AppException.notFound("Tenant (customer) not found with ID: " + tenantId);
            }

            int rentalId = Db.executeInsert(conn,
                    "INSERT INTO rentals (property_id, tenant_id, monthly_rent, start_date, end_date, status) " +
                    "VALUES (?, ?, ?, ?, ?, 'ACTIVE')",
                    propertyId, tenantId, monthlyRent, effectiveStart, endDate);

            Db.executeUpdate(conn,
                    "UPDATE properties SET status = 'RENTED' WHERE property_id = ?",
                    propertyId);

            return rentalId;
        });

        return findById(newRentalId);
    }

    /**
     * Ends an active rental lease and restores the property status to AVAILABLE in a single transaction.
     */
    public Rental endRental(int rentalId, LocalDate endDate) {
        LocalDate effectiveEnd = endDate != null ? endDate : LocalDate.now();

        Db.inTransaction(dbConnection, conn -> {
            RentalLockRow row = Db.queryOne(conn,
                            "SELECT rental_id, property_id, start_date, status FROM rentals WHERE rental_id = ? FOR UPDATE",
                            rs -> new RentalLockRow(
                                    rs.getInt("rental_id"),
                                    rs.getInt("property_id"),
                                    rs.getDate("start_date").toLocalDate(),
                                    rs.getString("status")
                            ),
                            rentalId)
                    .orElseThrow(() -> AppException.notFound("Rental not found with ID: " + rentalId));

            if (!"ACTIVE".equalsIgnoreCase(row.status)) {
                throw AppException.conflict("Rental is already ended");
            }
            if (effectiveEnd.isBefore(row.startDate)) {
                throw AppException.badRequest("End date cannot be before start date (" + row.startDate + ")");
            }

            Db.executeUpdate(conn,
                    "UPDATE rentals SET status = 'ENDED', end_date = ? WHERE rental_id = ?",
                    effectiveEnd, rentalId);
            Db.executeUpdate(conn,
                    "UPDATE properties SET status = 'AVAILABLE' WHERE property_id = ?",
                    row.propertyId);
            return null;
        });

        return findById(rentalId);
    }

    private static Rental mapRental(ResultSet rs) throws SQLException {
        Rental r = new Rental();
        r.setRentalId(rs.getInt("rental_id"));
        r.setPropertyId(rs.getInt("property_id"));
        r.setTenantId(rs.getInt("tenant_id"));
        r.setMonthlyRent(rs.getBigDecimal("monthly_rent"));
        Date sd = rs.getDate("start_date");
        r.setStartDate(sd != null ? sd.toLocalDate() : null);
        Date ed = rs.getDate("end_date");
        r.setEndDate(ed != null ? ed.toLocalDate() : null);
        r.setStatus(rs.getString("status"));
        r.setPropertyType(rs.getString("property_type"));
        r.setPropertyLocation(rs.getString("property_location"));
        r.setTenantName(rs.getString("tenant_name"));
        r.setTenantPhone(rs.getString("tenant_phone"));
        return r;
    }

    private static class PropertyInfo {
        final int propertyId;
        final String listingType;
        final String status;

        PropertyInfo(int propertyId, String listingType, String status) {
            this.propertyId = propertyId;
            this.listingType = listingType;
            this.status = status;
        }
    }

    private static class RentalLockRow {
        final int rentalId;
        final int propertyId;
        final LocalDate startDate;
        final String status;

        RentalLockRow(int rentalId, int propertyId, LocalDate startDate, String status) {
            this.rentalId = rentalId;
            this.propertyId = propertyId;
            this.startDate = startDate;
            this.status = status;
        }
    }
}
