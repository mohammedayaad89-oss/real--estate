package com.realestate.dao;

import com.realestate.model.Customer;
import com.realestate.util.AppException;
import com.realestate.util.DBConnection;
import com.realestate.util.Db;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class CustomerDAO {

    private final DBConnection dbConnection;

    public CustomerDAO(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    public List<Customer> search(String query) {
        String sql;
        Object[] params;
        if (query != null && !query.isBlank()) {
            String like = "%" + query.trim().toLowerCase() + "%";
            sql = "SELECT * FROM customers WHERE LOWER(name) LIKE ? OR LOWER(phone) LIKE ? " +
                  "OR LOWER(email) LIKE ? OR LOWER(COALESCE(address, '')) LIKE ? " +
                  "OR LOWER(COALESCE(preferences, '')) LIKE ? ORDER BY customer_id DESC";
            params = new Object[]{like, like, like, like, like};
        } else {
            sql = "SELECT * FROM customers ORDER BY customer_id DESC";
            params = new Object[0];
        }
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, CustomerDAO::mapCustomer, params);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Customer findById(int customerId) {
        String sql = "SELECT * FROM customers WHERE customer_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryOne(conn, sql, CustomerDAO::mapCustomer, customerId)
                    .orElseThrow(() -> AppException.notFound("Customer not found with ID: " + customerId));
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Customer create(Customer c) {
        validate(c);
        String sql = "INSERT INTO customers (name, phone, email, address, preferences) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = dbConnection.getConnection()) {
            int id = Db.executeInsert(conn, sql,
                    c.getName().trim(),
                    c.getPhone().trim(),
                    c.getEmail().trim(),
                    c.getAddress() != null ? c.getAddress().trim() : "",
                    c.getPreferences() != null ? c.getPreferences().trim() : "");
            return findById(id);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Customer update(int customerId, Customer c) {
        validate(c);
        findById(customerId);
        String sql = "UPDATE customers SET name = ?, phone = ?, email = ?, address = ?, preferences = ? WHERE customer_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            Db.executeUpdate(conn, sql,
                    c.getName().trim(),
                    c.getPhone().trim(),
                    c.getEmail().trim(),
                    c.getAddress() != null ? c.getAddress().trim() : "",
                    c.getPreferences() != null ? c.getPreferences().trim() : "",
                    customerId);
            return findById(customerId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public void delete(int customerId) {
        findById(customerId);
        String sql = "DELETE FROM customers WHERE customer_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            Db.executeUpdate(conn, sql, customerId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    private void validate(Customer c) {
        if (c == null) {
            throw AppException.badRequest("Customer payload is required");
        }
        if (c.getName() == null || c.getName().isBlank()) {
            throw AppException.badRequest("Customer name is required");
        }
        if (c.getPhone() == null || !c.getPhone().trim().matches("^[0-9+\\-\\s]{7,20}$")) {
            throw AppException.badRequest("Valid customer phone number is required");
        }
        if (c.getEmail() == null || !c.getEmail().trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw AppException.badRequest("Valid customer email is required");
        }
    }

    static Customer mapCustomer(ResultSet rs) throws SQLException {
        Customer c = new Customer();
        c.setCustomerId(rs.getInt("customer_id"));
        c.setName(rs.getString("name"));
        c.setPhone(rs.getString("phone"));
        c.setEmail(rs.getString("email"));
        c.setAddress(rs.getString("address"));
        c.setPreferences(rs.getString("preferences"));
        return c;
    }
}
