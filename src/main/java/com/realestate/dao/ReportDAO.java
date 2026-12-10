package com.realestate.dao;

import com.realestate.model.Agent;
import com.realestate.model.Booking;
import com.realestate.model.Payment;
import com.realestate.model.Property;
import com.realestate.util.DBConnection;
import com.realestate.util.Db;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class ReportDAO {

    private final DBConnection dbConnection;
    private final PropertyDAO propertyDAO;
    private final AgentDAO agentDAO;
    private final BookingDAO bookingDAO;
    private final PaymentDAO paymentDAO;

    public ReportDAO(
            DBConnection dbConnection,
            PropertyDAO propertyDAO,
            AgentDAO agentDAO,
            BookingDAO bookingDAO,
            PaymentDAO paymentDAO) {
        this.dbConnection = dbConnection;
        this.propertyDAO = propertyDAO;
        this.agentDAO = agentDAO;
        this.bookingDAO = bookingDAO;
        this.paymentDAO = paymentDAO;
    }

    public Map<String, Object> getDashboardSummary() {
        try (Connection conn = dbConnection.getConnection()) {
            Map<String, Integer> statusCounts = new LinkedHashMap<>();
            statusCounts.put("AVAILABLE", 0);
            statusCounts.put("BOOKED", 0);
            statusCounts.put("SOLD", 0);
            statusCounts.put("RENTED", 0);
            int totalProperties = 0;

            List<Map<String, Object>> statusRows = Db.queryList(conn,
                    "SELECT status, COUNT(*) AS cnt FROM properties GROUP BY status",
                    rs -> Map.of("status", rs.getString("status"), "cnt", rs.getInt("cnt")));
            for (Map<String, Object> r : statusRows) {
                String st = (String) r.get("status");
                int cnt = (Integer) r.get("cnt");
                statusCounts.put(st, cnt);
                totalProperties += cnt;
            }

            List<Map<String, Object>> typeBreakdown = Db.queryList(conn,
                    "SELECT type, COUNT(*) AS cnt FROM properties GROUP BY type ORDER BY cnt DESC",
                    rs -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("type", rs.getString("type"));
                        m.put("count", rs.getInt("cnt"));
                        return m;
                    });

            BigDecimal totalPayments = Db.queryOne(conn,
                            "SELECT COALESCE(SUM(amount), 0) AS total FROM payments",
                            rs -> rs.getBigDecimal("total"))
                    .orElse(BigDecimal.ZERO);

            List<Map<String, Object>> paymentsByType = Db.queryList(conn,
                    "SELECT type, COALESCE(SUM(amount), 0) AS total, COUNT(*) AS cnt FROM payments GROUP BY type",
                    rs -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("type", rs.getString("type"));
                        m.put("total", rs.getBigDecimal("total"));
                        m.put("count", rs.getInt("cnt"));
                        return m;
                    });

            int totalCustomers = Db.queryOne(conn,
                            "SELECT COUNT(*) AS cnt FROM customers",
                            rs -> rs.getInt("cnt"))
                    .orElse(0);

            int activeRentals = Db.queryOne(conn,
                            "SELECT COUNT(*) AS cnt FROM rentals WHERE status = 'ACTIVE'",
                            rs -> rs.getInt("cnt"))
                    .orElse(0);

            List<Map<String, Object>> outstandingRows = paymentDAO.getAllOutstandingBalances();
            BigDecimal totalOutstanding = BigDecimal.ZERO;
            for (Map<String, Object> row : outstandingRows) {
                totalOutstanding = totalOutstanding.add((BigDecimal) row.get("outstandingBalance"));
            }

            List<Booking> allBookings = bookingDAO.findAll();
            List<Booking> recentBookings = allBookings.size() > 5 ? allBookings.subList(0, 5) : allBookings;

            Map<String, Object> dashboard = new LinkedHashMap<>();
            dashboard.put("totalProperties", totalProperties);
            dashboard.put("statusCounts", statusCounts);
            dashboard.put("typeBreakdown", typeBreakdown);
            dashboard.put("totalPayments", totalPayments);
            dashboard.put("paymentsByType", paymentsByType);
            dashboard.put("totalOutstanding", totalOutstanding);
            dashboard.put("totalCustomers", totalCustomers);
            dashboard.put("activeRentals", activeRentals);
            dashboard.put("recentBookings", recentBookings);
            return dashboard;
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public List<Property> getAvailabilityReport(String status, String listingType) {
        return propertyDAO.search(null, null, null, null, null, status, listingType, null);
    }

    public List<Map<String, Object>> getSalesReport() {
        String sql =
                "SELECT b.booking_id, b.booking_date, b.visit_date, b.advance, b.status AS booking_status, " +
                "  p.property_id, p.type AS property_type, p.location, p.price, p.status AS property_status, " +
                "  c.customer_id, c.name AS customer_name, c.phone AS customer_phone, " +
                "  a.name AS agent_name, " +
                "  COALESCE((SELECT SUM(pay.amount) FROM payments pay " +
                "            WHERE pay.customer_id = b.customer_id AND pay.property_id = b.property_id " +
                "              AND pay.type IN ('ADVANCE', 'SALE')), 0) AS total_paid " +
                "FROM bookings b " +
                "JOIN properties p ON b.property_id = p.property_id " +
                "JOIN customers c ON b.customer_id = c.customer_id " +
                "JOIN agents a ON p.agent_id = a.agent_id " +
                "WHERE b.status <> 'CANCELLED' " +
                "ORDER BY b.booking_date DESC, b.booking_id DESC";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, rs -> {
                BigDecimal price = rs.getBigDecimal("price");
                BigDecimal paid = rs.getBigDecimal("total_paid");
                BigDecimal balance = price.subtract(paid).max(BigDecimal.ZERO);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("bookingId", rs.getInt("booking_id"));
                Date bd = rs.getDate("booking_date");
                m.put("bookingDate", bd != null ? bd.toLocalDate() : null);
                m.put("bookingStatus", rs.getString("booking_status"));
                m.put("propertyId", rs.getInt("property_id"));
                m.put("propertyType", rs.getString("property_type"));
                m.put("location", rs.getString("location"));
                m.put("price", price);
                m.put("propertyStatus", rs.getString("property_status"));
                m.put("customerName", rs.getString("customer_name"));
                m.put("customerPhone", rs.getString("customer_phone"));
                m.put("agentName", rs.getString("agent_name"));
                m.put("advance", rs.getBigDecimal("advance"));
                m.put("totalPaid", paid);
                m.put("outstandingBalance", balance);
                return m;
            });
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public List<Map<String, Object>> getRentalReport() {
        String sql =
                "SELECT r.rental_id, r.property_id, p.type AS property_type, p.location, " +
                "  r.tenant_id, c.name AS tenant_name, c.phone AS tenant_phone, " +
                "  r.monthly_rent, r.start_date, r.end_date, r.status, " +
                "  COALESCE((SELECT SUM(pay.amount) FROM payments pay " +
                "            WHERE pay.customer_id = r.tenant_id AND pay.property_id = r.property_id " +
                "              AND pay.type = 'RENT'), 0) AS total_rent_paid " +
                "FROM rentals r " +
                "JOIN properties p ON r.property_id = p.property_id " +
                "JOIN customers c ON r.tenant_id = c.customer_id " +
                "ORDER BY r.rental_id DESC";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, rs -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("rentalId", rs.getInt("rental_id"));
                m.put("propertyId", rs.getInt("property_id"));
                m.put("propertyType", rs.getString("property_type"));
                m.put("location", rs.getString("location"));
                m.put("tenantId", rs.getInt("tenant_id"));
                m.put("tenantName", rs.getString("tenant_name"));
                m.put("tenantPhone", rs.getString("tenant_phone"));
                m.put("monthlyRent", rs.getBigDecimal("monthly_rent"));
                Date sd = rs.getDate("start_date");
                m.put("startDate", sd != null ? sd.toLocalDate() : null);
                Date ed = rs.getDate("end_date");
                m.put("endDate", ed != null ? ed.toLocalDate() : null);
                m.put("status", rs.getString("status"));
                m.put("totalRentPaid", rs.getBigDecimal("total_rent_paid"));
                return m;
            });
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public List<Map<String, Object>> getCustomerReport() {
        String sql =
                "SELECT c.customer_id, c.name, c.phone, c.email, c.address, c.preferences, " +
                "  (SELECT COUNT(*) FROM bookings b WHERE b.customer_id = c.customer_id) AS booking_count, " +
                "  (SELECT COUNT(*) FROM rentals r WHERE r.tenant_id = c.customer_id) AS rental_count, " +
                "  COALESCE((SELECT SUM(pay.amount) FROM payments pay WHERE pay.customer_id = c.customer_id), 0) AS total_paid " +
                "FROM customers c ORDER BY total_paid DESC, c.customer_id ASC";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, rs -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("customerId", rs.getInt("customer_id"));
                m.put("name", rs.getString("name"));
                m.put("phone", rs.getString("phone"));
                m.put("email", rs.getString("email"));
                m.put("address", rs.getString("address"));
                m.put("preferences", rs.getString("preferences"));
                m.put("bookingCount", rs.getInt("booking_count"));
                m.put("rentalCount", rs.getInt("rental_count"));
                m.put("totalPaid", rs.getBigDecimal("total_paid"));
                return m;
            });
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public List<Payment> getPaymentReport(LocalDate from, LocalDate to, String type) {
        StringBuilder sql = new StringBuilder(
                "SELECT pay.payment_id, pay.customer_id, pay.property_id, pay.type, pay.amount, pay.payment_date, pay.remarks, " +
                "  c.name AS customer_name, p.type AS property_type, p.location AS property_location " +
                "FROM payments pay " +
                "JOIN customers c ON pay.customer_id = c.customer_id " +
                "JOIN properties p ON pay.property_id = p.property_id WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (from != null) {
            sql.append("AND pay.payment_date >= ? ");
            params.add(from);
        }
        if (to != null) {
            sql.append("AND pay.payment_date <= ? ");
            params.add(to);
        }
        if (type != null && !type.isBlank()) {
            sql.append("AND UPPER(pay.type) = ? ");
            params.add(type.trim().toUpperCase());
        }
        sql.append("ORDER BY pay.payment_date DESC, pay.payment_id DESC");

        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql.toString(), rs -> {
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
            }, params.toArray());
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public List<Map<String, Object>> getOutstandingBalanceReport() {
        return paymentDAO.getAllOutstandingBalances();
    }

    public List<Agent> getAgentCommissionReport() {
        return agentDAO.findAll();
    }
}
