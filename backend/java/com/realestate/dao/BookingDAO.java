package com.realestate.dao;

import com.realestate.model.Booking;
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
public class BookingDAO {

    private final DBConnection dbConnection;

    public BookingDAO(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    private static final String SELECT_BOOKINGS =
            "SELECT b.booking_id, b.property_id, b.customer_id, b.booking_date, b.visit_date, b.advance, b.status, " +
            "  p.type AS property_type, p.location AS property_location, p.price AS property_price, p.status AS property_status, " +
            "  c.name AS customer_name, c.phone AS customer_phone, " +
            "  COALESCE((SELECT SUM(pay.amount) FROM payments pay " +
            "            WHERE pay.customer_id = b.customer_id AND pay.property_id = b.property_id " +
            "              AND pay.type IN ('ADVANCE', 'SALE')), 0) AS total_paid " +
            "FROM bookings b " +
            "JOIN properties p ON b.property_id = p.property_id " +
            "JOIN customers c ON b.customer_id = c.customer_id ";

    public List<Booking> findAll() {
        String sql = SELECT_BOOKINGS + "ORDER BY b.booking_id DESC";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, BookingDAO::mapBooking);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Booking findById(int bookingId) {
        String sql = SELECT_BOOKINGS + "WHERE b.booking_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryOne(conn, sql, BookingDAO::mapBooking, bookingId)
                    .orElseThrow(() -> AppException.notFound("Booking not found with ID: " + bookingId));
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    /**
     * Creates a booking, marks the property BOOKED, and records any advance payment
     * inside the same database transaction. Rejects non-AVAILABLE properties (prevents double booking).
     */
    public Booking createBooking(int propertyId, int customerId, LocalDate bookingDate, LocalDate visitDate, BigDecimal advance) {
        if (propertyId <= 0 || customerId <= 0) {
            throw AppException.badRequest("Valid property ID and customer ID are required");
        }
        LocalDate effectiveBookingDate = bookingDate != null ? bookingDate : LocalDate.now();
        BigDecimal effectiveAdvance = advance != null ? advance : BigDecimal.ZERO;
        if (effectiveAdvance.compareTo(BigDecimal.ZERO) < 0) {
            throw AppException.badRequest("Advance amount cannot be negative");
        }

        int newBookingId = Db.inTransaction(dbConnection, conn -> {
            PropertyLockRow prop = Db.queryOne(conn,
                            "SELECT property_id, price, listing_type, status FROM properties WHERE property_id = ? FOR UPDATE",
                            rs -> new PropertyLockRow(
                                    rs.getInt("property_id"),
                                    rs.getBigDecimal("price"),
                                    rs.getString("listing_type"),
                                    rs.getString("status")
                            ),
                            propertyId)
                    .orElseThrow(() -> AppException.notFound("Property not found with ID: " + propertyId));

            if (!"AVAILABLE".equalsIgnoreCase(prop.status)) {
                throw AppException.conflict("Property is not available (current status: " + prop.status + ")");
            }
            if (!"SALE".equalsIgnoreCase(prop.listingType)) {
                throw AppException.badRequest("Only SALE properties can be booked. Use Rentals for RENT properties.");
            }

            Integer custExists = Db.queryOne(conn,
                    "SELECT customer_id FROM customers WHERE customer_id = ?",
                    rs -> rs.getInt("customer_id"),
                    customerId).orElse(null);
            if (custExists == null) {
                throw AppException.notFound("Customer not found with ID: " + customerId);
            }

            if (effectiveAdvance.compareTo(prop.price) > 0) {
                throw AppException.badRequest("Advance amount cannot exceed property price (" + prop.price + ")");
            }

            String initialStatus = (visitDate != null) ? "VISIT_SCHEDULED" : "ENQUIRY";
            int bookingId = Db.executeInsert(conn,
                    "INSERT INTO bookings (property_id, customer_id, booking_date, visit_date, advance, status) " +
                    "VALUES (?, ?, ?, ?, ?, ?)",
                    propertyId, customerId, effectiveBookingDate, visitDate, effectiveAdvance, initialStatus);

            Db.executeUpdate(conn,
                    "UPDATE properties SET status = 'BOOKED' WHERE property_id = ?",
                    propertyId);

            if (effectiveAdvance.compareTo(BigDecimal.ZERO) > 0) {
                Db.executeInsert(conn,
                        "INSERT INTO payments (customer_id, property_id, type, amount, payment_date, remarks) " +
                        "VALUES (?, ?, 'ADVANCE', ?, ?, ?)",
                        customerId, propertyId, effectiveAdvance, effectiveBookingDate,
                        "Booking advance (Booking #" + bookingId + ")");
            }
            return bookingId;
        });

        return findById(newBookingId);
    }

    public Booking scheduleVisit(int bookingId, LocalDate visitDate) {
        if (visitDate == null) {
            throw AppException.badRequest("Visit date is required");
        }
        Db.inTransaction(dbConnection, conn -> {
            BookingRow row = lockBooking(conn, bookingId);
            if ("CANCELLED".equalsIgnoreCase(row.status) || "COMPLETED".equalsIgnoreCase(row.status)) {
                throw AppException.conflict("Cannot schedule visit for a " + row.status + " booking");
            }
            String nextStatus = "CONFIRMED".equalsIgnoreCase(row.status) ? "CONFIRMED" : "VISIT_SCHEDULED";
            Db.executeUpdate(conn,
                    "UPDATE bookings SET visit_date = ?, status = ? WHERE booking_id = ?",
                    visitDate, nextStatus, bookingId);
            return null;
        });
        return findById(bookingId);
    }

    public Booking confirmBooking(int bookingId) {
        Db.inTransaction(dbConnection, conn -> {
            BookingRow row = lockBooking(conn, bookingId);
            if ("CANCELLED".equalsIgnoreCase(row.status) || "COMPLETED".equalsIgnoreCase(row.status)) {
                throw AppException.conflict("Cannot confirm a " + row.status + " booking");
            }
            Db.executeUpdate(conn,
                    "UPDATE bookings SET status = 'CONFIRMED' WHERE booking_id = ?",
                    bookingId);
            Db.executeUpdate(conn,
                    "UPDATE properties SET status = 'BOOKED' WHERE property_id = ?",
                    row.propertyId);
            return null;
        });
        return findById(bookingId);
    }

    public Booking cancelBooking(int bookingId) {
        Db.inTransaction(dbConnection, conn -> {
            BookingRow row = lockBooking(conn, bookingId);
            if ("CANCELLED".equalsIgnoreCase(row.status) || "COMPLETED".equalsIgnoreCase(row.status)) {
                throw AppException.conflict("Cannot cancel a " + row.status + " booking");
            }
            Db.executeUpdate(conn,
                    "UPDATE bookings SET status = 'CANCELLED' WHERE booking_id = ?",
                    bookingId);
            Db.executeUpdate(conn,
                    "UPDATE properties SET status = 'AVAILABLE' WHERE property_id = ?",
                    row.propertyId);
            return null;
        });
        return findById(bookingId);
    }

    public Booking completeSale(int bookingId, BigDecimal finalPaymentAmount) {
        if (finalPaymentAmount != null && finalPaymentAmount.compareTo(BigDecimal.ZERO) < 0) {
            throw AppException.badRequest("Final payment amount cannot be negative");
        }

        Db.inTransaction(dbConnection, conn -> {
            BookingRow row = lockBooking(conn, bookingId);
            if (!"CONFIRMED".equalsIgnoreCase(row.status)) {
                throw AppException.conflict("Booking must be CONFIRMED before completing sale (current: " + row.status + ")");
            }

            if (finalPaymentAmount != null && finalPaymentAmount.compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal propPrice = Db.queryOne(conn,
                                "SELECT price FROM properties WHERE property_id = ? FOR UPDATE",
                                rs -> rs.getBigDecimal("price"),
                                row.propertyId)
                        .orElseThrow(() -> AppException.notFound("Property not found"));

                BigDecimal alreadyPaid = Db.queryOne(conn,
                                "SELECT COALESCE(SUM(amount), 0) AS paid FROM payments " +
                                "WHERE customer_id = ? AND property_id = ? AND type IN ('ADVANCE', 'SALE')",
                                rs -> rs.getBigDecimal("paid"),
                                row.customerId, row.propertyId)
                        .orElse(BigDecimal.ZERO);

                BigDecimal outstanding = propPrice.subtract(alreadyPaid);
                if (finalPaymentAmount.compareTo(outstanding) > 0) {
                    throw AppException.badRequest("Final payment (" + finalPaymentAmount +
                            ") exceeds outstanding balance (" + outstanding + ")");
                }

                Db.executeInsert(conn,
                        "INSERT INTO payments (customer_id, property_id, type, amount, payment_date, remarks) " +
                        "VALUES (?, ?, 'SALE', ?, ?, ?)",
                        row.customerId, row.propertyId, finalPaymentAmount, LocalDate.now(),
                        "Sale completion payment (Booking #" + bookingId + ")");
            }

            Db.executeUpdate(conn,
                    "UPDATE bookings SET status = 'COMPLETED' WHERE booking_id = ?",
                    bookingId);
            Db.executeUpdate(conn,
                    "UPDATE properties SET status = 'SOLD' WHERE property_id = ?",
                    row.propertyId);
            return null;
        });

        return findById(bookingId);
    }

    private BookingRow lockBooking(Connection conn, int bookingId) throws SQLException {
        return Db.queryOne(conn,
                        "SELECT booking_id, property_id, customer_id, status FROM bookings WHERE booking_id = ? FOR UPDATE",
                        rs -> new BookingRow(
                                rs.getInt("booking_id"),
                                rs.getInt("property_id"),
                                rs.getInt("customer_id"),
                                rs.getString("status")
                        ),
                        bookingId)
                .orElseThrow(() -> AppException.notFound("Booking not found with ID: " + bookingId));
    }

    private static Booking mapBooking(ResultSet rs) throws SQLException {
        Booking b = new Booking();
        b.setBookingId(rs.getInt("booking_id"));
        b.setPropertyId(rs.getInt("property_id"));
        b.setCustomerId(rs.getInt("customer_id"));
        Date bd = rs.getDate("booking_date");
        b.setBookingDate(bd != null ? bd.toLocalDate() : null);
        Date vd = rs.getDate("visit_date");
        b.setVisitDate(vd != null ? vd.toLocalDate() : null);
        b.setAdvance(rs.getBigDecimal("advance"));
        b.setStatus(rs.getString("status"));
        b.setPropertyType(rs.getString("property_type"));
        b.setPropertyLocation(rs.getString("property_location"));
        BigDecimal price = rs.getBigDecimal("property_price");
        b.setPropertyPrice(price);
        b.setPropertyStatus(rs.getString("property_status"));
        b.setCustomerName(rs.getString("customer_name"));
        b.setCustomerPhone(rs.getString("customer_phone"));
        BigDecimal paid = rs.getBigDecimal("total_paid");
        if (paid == null) {
            paid = BigDecimal.ZERO;
        }
        b.setTotalPaid(paid);
        if (price != null) {
            BigDecimal balance = price.subtract(paid);
            b.setOutstandingBalance(balance.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : balance);
        }
        return b;
    }

    private static class PropertyLockRow {
        final int propertyId;
        final BigDecimal price;
        final String listingType;
        final String status;

        PropertyLockRow(int propertyId, BigDecimal price, String listingType, String status) {
            this.propertyId = propertyId;
            this.price = price;
            this.listingType = listingType;
            this.status = status;
        }
    }

    private static class BookingRow {
        final int bookingId;
        final int propertyId;
        final int customerId;
        final String status;

        BookingRow(int bookingId, int propertyId, int customerId, String status) {
            this.bookingId = bookingId;
            this.propertyId = propertyId;
            this.customerId = customerId;
            this.status = status;
        }
    }
}
