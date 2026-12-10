package com.realestate.dao;

import com.realestate.model.Payment;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Repository
public class PaymentDAO {

    private static final Set<String> VALID_TYPES = Set.of("ADVANCE", "SALE", "RENT");
    private final DBConnection dbConnection;

    public PaymentDAO(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    private static final String SELECT_PAYMENTS =
            "SELECT pay.payment_id, pay.customer_id, pay.property_id, pay.type, pay.amount, pay.payment_date, pay.remarks, " +
            "  c.name AS customer_name, p.type AS property_type, p.location AS property_location " +
            "FROM payments pay " +
            "JOIN customers c ON pay.customer_id = c.customer_id " +
            "JOIN properties p ON pay.property_id = p.property_id ";

    public List<Payment> findAll(String type, Integer customerId, Integer propertyId) {
        StringBuilder sql = new StringBuilder(SELECT_PAYMENTS + "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (type != null && !type.isBlank()) {
            sql.append("AND UPPER(pay.type) = ? ");
            params.add(type.trim().toUpperCase());
        }
        if (customerId != null) {
            sql.append("AND pay.customer_id = ? ");
            params.add(customerId);
        }
        if (propertyId != null) {
            sql.append("AND pay.property_id = ? ");
            params.add(propertyId);
        }
        sql.append("ORDER BY pay.payment_date DESC, pay.payment_id DESC");

        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql.toString(), PaymentDAO::mapPayment, params.toArray());
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Payment findById(int paymentId) {
        String sql = SELECT_PAYMENTS + "WHERE pay.payment_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryOne(conn, sql, PaymentDAO::mapPayment, paymentId)
                    .orElseThrow(() -> AppException.notFound("Payment not found with ID: " + paymentId));
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Payment recordPayment(Payment payment) {
        if (payment == null) {
            throw AppException.badRequest("Payment payload is required");
        }
        if (payment.getCustomerId() <= 0 || payment.getPropertyId() <= 0) {
            throw AppException.badRequest("Valid customer ID and property ID are required");
        }
        if (payment.getType() == null || !VALID_TYPES.contains(payment.getType().trim().toUpperCase())) {
            throw AppException.badRequest("Payment type must be ADVANCE, SALE, or RENT");
        }
        if (payment.getAmount() == null || payment.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw AppException.badRequest("Payment amount must be greater than zero");
        }
        String type = payment.getType().trim().toUpperCase();
        LocalDate date = payment.getPaymentDate() != null ? payment.getPaymentDate() : LocalDate.now();
        String remarks = payment.getRemarks() != null ? payment.getRemarks().trim() : "";

        int paymentId = Db.inTransaction(dbConnection, conn -> {
            Integer custExists = Db.queryOne(conn,
                    "SELECT customer_id FROM customers WHERE customer_id = ?",
                    rs -> rs.getInt("customer_id"),
                    payment.getCustomerId()).orElse(null);
            if (custExists == null) {
                throw AppException.notFound("Customer not found with ID: " + payment.getCustomerId());
            }

            PropertyPriceRow prop = Db.queryOne(conn,
                            "SELECT property_id, price, listing_type FROM properties WHERE property_id = ?",
                            rs -> new PropertyPriceRow(
                                    rs.getInt("property_id"),
                                    rs.getBigDecimal("price"),
                                    rs.getString("listing_type")
                            ),
                            payment.getPropertyId())
                    .orElseThrow(() -> AppException.notFound("Property not found with ID: " + payment.getPropertyId()));

            if ("ADVANCE".equals(type) || "SALE".equals(type)) {
                if (!"SALE".equalsIgnoreCase(prop.listingType)) {
                    throw AppException.badRequest("ADVANCE/SALE payments apply to SALE properties only");
                }
                BigDecimal paidSoFar = getPaidForSale(conn, payment.getCustomerId(), payment.getPropertyId());
                BigDecimal outstanding = prop.price.subtract(paidSoFar);
                if (payment.getAmount().compareTo(outstanding) > 0) {
                    throw AppException.badRequest("Payment amount (" + payment.getAmount() +
                            ") exceeds outstanding balance (" + outstanding.max(BigDecimal.ZERO) + ")");
                }
            } else {
                if (!"RENT".equalsIgnoreCase(prop.listingType)) {
                    throw AppException.badRequest("RENT payments apply to RENT properties only");
                }
            }

            return Db.executeInsert(conn,
                    "INSERT INTO payments (customer_id, property_id, type, amount, payment_date, remarks) " +
                    "VALUES (?, ?, ?, ?, ?, ?)",
                    payment.getCustomerId(), payment.getPropertyId(), type, payment.getAmount(), date, remarks);
        });

        return findById(paymentId);
    }

    /**
     * Rule: Outstanding balance = property price - (advance + sale payments by that customer for that property).
     */
    public Map<String, Object> getOutstandingBalance(int customerId, int propertyId) {
        try (Connection conn = dbConnection.getConnection()) {
            String custName = Db.queryOne(conn,
                            "SELECT name FROM customers WHERE customer_id = ?",
                            rs -> rs.getString("name"),
                            customerId)
                    .orElseThrow(() -> AppException.notFound("Customer not found with ID: " + customerId));

            PropertyPriceRow prop = Db.queryOne(conn,
                            "SELECT property_id, price, listing_type FROM properties WHERE property_id = ?",
                            rs -> new PropertyPriceRow(
                                    rs.getInt("property_id"),
                                    rs.getBigDecimal("price"),
                                    rs.getString("listing_type")
                            ),
                            propertyId)
                    .orElseThrow(() -> AppException.notFound("Property not found with ID: " + propertyId));

            BigDecimal paid = getPaidForSale(conn, customerId, propertyId);
            BigDecimal outstanding = prop.price.subtract(paid);
            if (outstanding.compareTo(BigDecimal.ZERO) < 0) {
                outstanding = BigDecimal.ZERO;
            }

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("customerId", customerId);
            res.put("customerName", custName);
            res.put("propertyId", propertyId);
            res.put("propertyPrice", prop.price);
            res.put("totalPaid", paid);
            res.put("outstandingBalance", outstanding);
            return res;
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public List<Map<String, Object>> getAllOutstandingBalances() {
        String sql =
                "SELECT b.booking_id, b.customer_id, c.name AS customer_name, c.phone AS customer_phone, " +
                "  b.property_id, p.type AS property_type, p.location AS property_location, p.price AS property_price, " +
                "  p.status AS property_status, b.status AS booking_status, " +
                "  COALESCE((SELECT SUM(pay.amount) FROM payments pay " +
                "            WHERE pay.customer_id = b.customer_id AND pay.property_id = b.property_id " +
                "              AND pay.type IN ('ADVANCE', 'SALE')), 0) AS total_paid " +
                "FROM bookings b " +
                "JOIN customers c ON b.customer_id = c.customer_id " +
                "JOIN properties p ON b.property_id = p.property_id " +
                "WHERE b.status <> 'CANCELLED' " +
                "ORDER BY b.booking_id DESC";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, rs -> {
                BigDecimal price = rs.getBigDecimal("property_price");
                BigDecimal paid = rs.getBigDecimal("total_paid");
                BigDecimal outstanding = price.subtract(paid);
                if (outstanding.compareTo(BigDecimal.ZERO) < 0) {
                    outstanding = BigDecimal.ZERO;
                }
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("bookingId", rs.getInt("booking_id"));
                row.put("customerId", rs.getInt("customer_id"));
                row.put("customerName", rs.getString("customer_name"));
                row.put("customerPhone", rs.getString("customer_phone"));
                row.put("propertyId", rs.getInt("property_id"));
                row.put("propertyType", rs.getString("property_type"));
                row.put("propertyLocation", rs.getString("property_location"));
                row.put("propertyPrice", price);
                row.put("propertyStatus", rs.getString("property_status"));
                row.put("bookingStatus", rs.getString("booking_status"));
                row.put("totalPaid", paid);
                row.put("outstandingBalance", outstanding);
                return row;
            });
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    private BigDecimal getPaidForSale(Connection conn, int customerId, int propertyId) throws SQLException {
        return Db.queryOne(conn,
                        "SELECT COALESCE(SUM(amount), 0) AS paid FROM payments " +
                        "WHERE customer_id = ? AND property_id = ? AND type IN ('ADVANCE', 'SALE')",
                        rs -> rs.getBigDecimal("paid"),
                        customerId, propertyId)
                .orElse(BigDecimal.ZERO);
    }

    private static Payment mapPayment(ResultSet rs) throws SQLException {
        Payment p = new Payment();
        p.setPaymentId(rs.getInt("payment_id"));
        p.setCustomerId(rs.getInt("customer_id"));
        p.setPropertyId(rs.getInt("property_id"));
        p.setType(rs.getString("type"));
        p.setAmount(rs.getBigDecimal("amount"));
        Date d = rs.getDate("payment_date");
        p.setPaymentDate(d != null ? d.toLocalDate() : null);
        p.setRemarks(rs.getString("remarks"));
        p.setCustomerName(rs.getString("customer_name"));
        p.setPropertyType(rs.getString("property_type"));
        p.setPropertyLocation(rs.getString("property_location"));
        return p;
    }

    private static class PropertyPriceRow {
        final int propertyId;
        final BigDecimal price;
        final String listingType;

        PropertyPriceRow(int propertyId, BigDecimal price, String listingType) {
            this.propertyId = propertyId;
            this.price = price;
            this.listingType = listingType;
        }
    }
}
