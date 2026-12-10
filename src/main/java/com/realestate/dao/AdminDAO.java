package com.realestate.dao;

import com.realestate.model.Admin;
import com.realestate.util.AppException;
import com.realestate.util.DBConnection;
import com.realestate.util.Db;
import com.realestate.util.PasswordUtil;
import org.springframework.stereotype.Repository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

@Repository
public class AdminDAO {

    private final DBConnection dbConnection;

    public AdminDAO(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    public Admin login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw AppException.badRequest("Username and password are required");
        }
        String sql = "SELECT admin_id, username, password_hash FROM admin WHERE username = ?";
        try (Connection conn = dbConnection.getConnection()) {
            Optional<Admin> found = Db.queryOne(conn, sql, rs -> new Admin(
                    rs.getInt("admin_id"),
                    rs.getString("username"),
                    rs.getString("password_hash")
            ), username.trim());

            Admin admin = found.orElseThrow(() -> AppException.unauthorized("Invalid username or password"));
            if (!PasswordUtil.verifyPassword(password, admin.getPasswordHash())) {
                throw AppException.unauthorized("Invalid username or password");
            }
            return admin;
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Admin register(String username, String password) {
        if (username == null || !username.trim().matches("^[a-zA-Z0-9_]{3,50}$")) {
            throw AppException.badRequest("Username must be 3-50 alphanumeric or underscore characters");
        }
        if (password == null || password.length() < 6) {
            throw AppException.badRequest("Password must be at least 6 characters");
        }
        String cleanUser = username.trim();
        String hash = PasswordUtil.hashPassword(password);

        return Db.inTransaction(dbConnection, conn -> {
            Optional<Integer> existing = Db.queryOne(conn,
                    "SELECT admin_id FROM admin WHERE username = ?",
                    rs -> rs.getInt("admin_id"),
                    cleanUser);
            if (existing.isPresent()) {
                throw AppException.conflict("Username already exists: " + cleanUser);
            }
            int id = Db.executeInsert(conn,
                    "INSERT INTO admin (username, password_hash) VALUES (?, ?)",
                    cleanUser, hash);
            return new Admin(id, cleanUser, hash);
        });
    }

    public void changePassword(String username, String currentPassword, String newPassword) {
        if (username == null || username.isBlank()) {
            throw AppException.unauthorized("Not authenticated");
        }
        if (currentPassword == null || currentPassword.isBlank()) {
            throw AppException.badRequest("Current password is required");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw AppException.badRequest("New password must be at least 6 characters");
        }

        Db.inTransaction(dbConnection, conn -> {
            Admin admin = Db.queryOne(conn,
                            "SELECT admin_id, username, password_hash FROM admin WHERE username = ?",
                            rs -> new Admin(rs.getInt("admin_id"), rs.getString("username"), rs.getString("password_hash")),
                            username)
                    .orElseThrow(() -> AppException.notFound("Admin account not found"));

            if (!PasswordUtil.verifyPassword(currentPassword, admin.getPasswordHash())) {
                throw AppException.unauthorized("Current password is incorrect");
            }

            String newHash = PasswordUtil.hashPassword(newPassword);
            Db.executeUpdate(conn,
                    "UPDATE admin SET password_hash = ? WHERE admin_id = ?",
                    newHash, admin.getAdminId());
            return null;
        });
    }

    public Optional<Admin> findById(int adminId) {
        String sql = "SELECT admin_id, username, password_hash FROM admin WHERE admin_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryOne(conn, sql, rs -> new Admin(
                    rs.getInt("admin_id"),
                    rs.getString("username"),
                    rs.getString("password_hash")
            ), adminId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }
}
