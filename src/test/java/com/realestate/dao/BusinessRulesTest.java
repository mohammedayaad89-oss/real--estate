package com.realestate.dao;

import com.realestate.model.Agent;
import com.realestate.model.Booking;
import com.realestate.model.Payment;
import com.realestate.model.Property;
import com.realestate.model.Rental;
import com.realestate.util.AppException;
import com.realestate.util.DBConnection;
import com.realestate.util.Db;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BusinessRulesTest {

    private DBConnection dbConnection;
    private PropertyDAO propertyDAO;
    private AgentDAO agentDAO;
    private BookingDAO bookingDAO;
    private RentalDAO rentalDAO;
    private PaymentDAO paymentDAO;

    @BeforeEach
    void setUp() throws Exception {
        String url = "jdbc:h2:mem:test_re_" + System.nanoTime()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1";
        dbConnection = new DBConnection(url, "sa", "", "org.h2.Driver", true);
        dbConnection.initDemoDatabaseIfEnabled();

        propertyDAO = new PropertyDAO(dbConnection);
        agentDAO = new AgentDAO(dbConnection);
        bookingDAO = new BookingDAO(dbConnection);
        rentalDAO = new RentalDAO(dbConnection);
        paymentDAO = new PaymentDAO(dbConnection);
    }

    @Test
    void bookingPreventsDoubleBookingAndRecordsAdvanceAtomically() {
        // Property #1 in seed is AVAILABLE SALE flat at Nawayath Colony, Bhatkal (3850000)
        Property before = propertyDAO.findById(1);
        assertEquals("AVAILABLE", before.getStatus());

        Booking booking = bookingDAO.createBooking(
                1, 7, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12), new BigDecimal("250000.00"));

        assertNotNull(booking);
        assertEquals("VISIT_SCHEDULED", booking.getStatus());
        assertEquals("BOOKED", propertyDAO.findById(1).getStatus());

        // Advance payment must exist in payments table
        var payments = paymentDAO.findAll("ADVANCE", 7, 1);
        assertEquals(1, payments.size());
        assertEquals(0, new BigDecimal("250000.00").compareTo(payments.get(0).getAmount()));

        // Second booking on the same property must be rejected
        AppException ex = assertThrows(AppException.class, () ->
                bookingDAO.createBooking(1, 8, LocalDate.now(), null, new BigDecimal("100000.00")));
        assertEquals(409, ex.getStatusCode());
        assertTrue(ex.getMessage().toLowerCase().contains("not available"));
    }

    @Test
    void bookingCancelReleasesPropertyAndCompleteSaleMarksSold() {
        Booking b = bookingDAO.createBooking(
                2, 8, LocalDate.now(), null, new BigDecimal("500000.00"));
        assertEquals("BOOKED", propertyDAO.findById(2).getStatus());

        bookingDAO.cancelBooking(b.getBookingId());
        assertEquals("AVAILABLE", propertyDAO.findById(2).getStatus());

        // Re-book with a different customer after cancellation, confirm, and complete sale
        Booking b2 = bookingDAO.createBooking(
                2, 9, LocalDate.now(), null, new BigDecimal("500000.00"));
        bookingDAO.confirmBooking(b2.getBookingId());
        Booking completed = bookingDAO.completeSale(b2.getBookingId(), new BigDecimal("8700000.00"));

        assertEquals("COMPLETED", completed.getStatus());
        assertEquals("SOLD", propertyDAO.findById(2).getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(completed.getOutstandingBalance()));
    }

    @Test
    void rentalLifecyclePreventsDoubleRentAndRestoresAvailability() {
        // Property #9 in seed is AVAILABLE RENT flat (22000)
        Rental r = rentalDAO.startRental(9, 6, new BigDecimal("22000.00"), LocalDate.of(2026, 12, 1), null);
        assertEquals("ACTIVE", r.getStatus());
        assertEquals("RENTED", propertyDAO.findById(9).getStatus());

        AppException ex = assertThrows(AppException.class, () ->
                rentalDAO.startRental(9, 7, new BigDecimal("22000.00"), LocalDate.now(), null));
        assertEquals(409, ex.getStatusCode());

        Rental ended = rentalDAO.endRental(r.getRentalId(), LocalDate.of(2027, 5, 31));
        assertEquals("ENDED", ended.getStatus());
        assertEquals("AVAILABLE", propertyDAO.findById(9).getStatus());
    }

    @Test
    void calculatesOutstandingBalanceCorrectlyAndBlocksOverpayment() {
        // Property #11 (price 5800000) booked by customer #1; seed has 500000 ADVANCE + 1000000 SALE = 1500000 paid
        Map<String, Object> bal = paymentDAO.getOutstandingBalance(1, 11);
        assertEquals(0, new BigDecimal("5800000.00").compareTo((BigDecimal) bal.get("propertyPrice")));
        assertEquals(0, new BigDecimal("1500000.00").compareTo((BigDecimal) bal.get("totalPaid")));
        assertEquals(0, new BigDecimal("4300000.00").compareTo((BigDecimal) bal.get("outstandingBalance")));

        Payment p = new Payment();
        p.setCustomerId(1);
        p.setPropertyId(11);
        p.setType("SALE");
        p.setAmount(new BigDecimal("300000.00"));
        p.setPaymentDate(LocalDate.now());
        paymentDAO.recordPayment(p);

        Map<String, Object> after = paymentDAO.getOutstandingBalance(1, 11);
        assertEquals(0, new BigDecimal("4000000.00").compareTo((BigDecimal) after.get("outstandingBalance")));

        // Overpayment > 4000000 must fail
        Payment over = new Payment();
        over.setCustomerId(1);
        over.setPropertyId(11);
        over.setType("SALE");
        over.setAmount(new BigDecimal("4000001.00"));
        over.setPaymentDate(LocalDate.now());
        assertThrows(AppException.class, () -> paymentDAO.recordPayment(over));
    }

    @Test
    void calculatesAgentCommissionFromPaymentsOnAssignedProperties() {
        // Agent #1 (Imran Siddiqui, 2.50%) has Property #12 (payments 1000000 + 7500000 = 8500000)
        // Expected commission = 8500000 * 2.50% = 212500.00
        Agent agent1 = agentDAO.findById(1);
        assertEquals(0, new BigDecimal("8500000.00").compareTo(agent1.getTotalPaymentsReceived()));
        assertEquals(0, new BigDecimal("212500.00").compareTo(agent1.getTotalCommission()));
    }

    @Test
    void transactionRollsBackBookingAndPropertyStatusWhenPaymentFails() throws Exception {
        // Drop payments table to force an SQL failure inside BookingDAO.createBooking after booking & property update
        try (Connection conn = dbConnection.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute("DROP TABLE payments");
        }

        assertThrows(AppException.class, () ->
                bookingDAO.createBooking(3, 8, LocalDate.now(), null, new BigDecimal("100000.00")));

        // Property #3 MUST remain AVAILABLE and no booking row must have been committed
        assertEquals("AVAILABLE", propertyDAO.findById(3).getStatus());
        try (Connection conn = dbConnection.getConnection()) {
            int count = Db.queryOne(conn,
                    "SELECT COUNT(*) AS cnt FROM bookings WHERE property_id = 3",
                    rs -> rs.getInt("cnt")).orElse(0);
            assertEquals(0, count);
        }
    }

    @Test
    void propertyDefaultsAndValidatesImageUrl() {
        Property villa = new Property();
        villa.setType("Villa");
        villa.setLocation("Bhatkal Coast");
        villa.setPrice(new BigDecimal("6500000.00"));
        villa.setArea(new BigDecimal("2100.00"));
        villa.setBedrooms(3);
        villa.setListingType("SALE");
        villa.setAgentId(1);
        Property created = propertyDAO.create(villa);
        assertEquals("/images/properties/villa.jpg", created.getImageUrl());

        villa.setImageUrl("javascript:alert(1)");
        assertThrows(AppException.class, () -> propertyDAO.create(villa));
    }
}
