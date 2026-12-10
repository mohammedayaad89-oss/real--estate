package com.realestate.util;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Reusable plain-JDBC query and transaction helper using PreparedStatement and try-with-resources.
 */
public final class Db {

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    @FunctionalInterface
    public interface SqlWork<T> {
        T execute(Connection conn) throws SQLException;
    }

    private Db() {
    }

    public static <T> List<T> queryList(Connection conn, String sql, RowMapper<T> mapper, Object... params)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapper.map(rs));
                }
                return list;
            }
        }
    }

    public static <T> Optional<T> queryOne(Connection conn, String sql, RowMapper<T> mapper, Object... params)
            throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.ofNullable(mapper.map(rs));
                }
                return Optional.empty();
            }
        }
    }

    public static int executeUpdate(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bindParams(ps, params);
            return ps.executeUpdate();
        }
    }

    public static int executeInsert(Connection conn, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bindParams(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
                throw new SQLException("Insert did not return a generated primary key");
            }
        }
    }

    public static <T> T inTransaction(DBConnection dbConnection, SqlWork<T> work) {
        try (Connection conn = dbConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                T result = work.execute(conn);
                conn.commit();
                return result;
            } catch (AppException e) {
                rollbackQuietly(conn);
                throw e;
            } catch (Exception e) {
                rollbackQuietly(conn);
                throw translateSqlException(e);
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                }
            }
        } catch (AppException e) {
            throw e;
        } catch (SQLException e) {
            throw translateSqlException(e);
        }
    }

    public static AppException translateSqlException(Exception e) {
        if (e instanceof AppException ae) {
            return ae;
        }
        if (e instanceof SQLException sqle) {
            String state = sqle.getSQLState();
            String msg = sqle.getMessage() != null ? sqle.getMessage() : "Database error";
            if ("23505".equals(state) || "23000".equals(state)) {
                if (msg.toLowerCase().contains("foreign key") || msg.toLowerCase().contains("referential")
                        || msg.toLowerCase().contains("cannot delete or update a parent row")) {
                    return AppException.conflict("Cannot delete or update record because it is referenced by existing bookings, rentals, properties, or payments");
                }
                return AppException.conflict("Duplicate value violates a unique constraint");
            }
            if (state != null && state.startsWith("23")) {
                return AppException.badRequest("Data constraint violation: " + msg);
            }
            return AppException.internal("Database operation failed: " + msg, sqle);
        }
        return AppException.internal("Unexpected error: " + e.getMessage(), e);
    }

    private static void rollbackQuietly(Connection conn) {
        try {
            conn.rollback();
        } catch (SQLException ignored) {
        }
    }

    private static void bindParams(PreparedStatement ps, Object... params) throws SQLException {
        if (params == null) {
            return;
        }
        for (int i = 0; i < params.length; i++) {
            int idx = i + 1;
            Object val = params[i];
            if (val == null) {
                ps.setNull(idx, Types.NULL);
            } else if (val instanceof Integer v) {
                ps.setInt(idx, v);
            } else if (val instanceof Long v) {
                ps.setLong(idx, v);
            } else if (val instanceof Double v) {
                ps.setDouble(idx, v);
            } else if (val instanceof BigDecimal v) {
                ps.setBigDecimal(idx, v);
            } else if (val instanceof LocalDate v) {
                ps.setDate(idx, Date.valueOf(v));
            } else if (val instanceof Date v) {
                ps.setDate(idx, v);
            } else if (val instanceof Boolean v) {
                ps.setBoolean(idx, v);
            } else {
                ps.setString(idx, val.toString());
            }
        }
    }
}
