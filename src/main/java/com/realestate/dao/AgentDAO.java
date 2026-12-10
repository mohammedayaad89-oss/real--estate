package com.realestate.dao;

import com.realestate.model.Agent;
import com.realestate.model.Property;
import com.realestate.util.AppException;
import com.realestate.util.DBConnection;
import com.realestate.util.Db;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class AgentDAO {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private final DBConnection dbConnection;

    public AgentDAO(DBConnection dbConnection) {
        this.dbConnection = dbConnection;
    }

    private static final String SUMMARY_SELECT =
            "SELECT a.agent_id, a.name, a.phone, a.email, a.commission_rate, " +
            "  (SELECT COUNT(*) FROM properties p WHERE p.agent_id = a.agent_id) AS assigned_count, " +
            "  COALESCE((SELECT SUM(pay.amount) " +
            "            FROM payments pay " +
            "            JOIN properties p2 ON pay.property_id = p2.property_id " +
            "            WHERE p2.agent_id = a.agent_id), 0) AS total_received " +
            "FROM agents a ";

    public List<Agent> findAll() {
        String sql = SUMMARY_SELECT + "ORDER BY a.agent_id ASC";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, AgentDAO::mapAgent);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Agent findById(int agentId) {
        String sql = SUMMARY_SELECT + "WHERE a.agent_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryOne(conn, sql, AgentDAO::mapAgent, agentId)
                    .orElseThrow(() -> AppException.notFound("Agent not found with ID: " + agentId));
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public List<Property> findAssignedProperties(int agentId) {
        findById(agentId);
        String sql = "SELECT p.*, a.name AS agent_name FROM properties p " +
                "JOIN agents a ON p.agent_id = a.agent_id " +
                "WHERE p.agent_id = ? ORDER BY p.property_id DESC";
        try (Connection conn = dbConnection.getConnection()) {
            return Db.queryList(conn, sql, PropertyDAO::mapProperty, agentId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Agent create(Agent agent) {
        validate(agent);
        String sql = "INSERT INTO agents (name, phone, email, commission_rate) VALUES (?, ?, ?, ?)";
        try (Connection conn = dbConnection.getConnection()) {
            int id = Db.executeInsert(conn, sql,
                    agent.getName().trim(),
                    agent.getPhone().trim(),
                    agent.getEmail().trim(),
                    agent.getCommissionRate());
            return findById(id);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public Agent update(int agentId, Agent agent) {
        validate(agent);
        findById(agentId);
        String sql = "UPDATE agents SET name = ?, phone = ?, email = ?, commission_rate = ? WHERE agent_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            Db.executeUpdate(conn, sql,
                    agent.getName().trim(),
                    agent.getPhone().trim(),
                    agent.getEmail().trim(),
                    agent.getCommissionRate(),
                    agentId);
            return findById(agentId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    public void delete(int agentId) {
        findById(agentId);
        String sql = "DELETE FROM agents WHERE agent_id = ?";
        try (Connection conn = dbConnection.getConnection()) {
            Db.executeUpdate(conn, sql, agentId);
        } catch (SQLException e) {
            throw Db.translateSqlException(e);
        }
    }

    private void validate(Agent agent) {
        if (agent == null) {
            throw AppException.badRequest("Agent payload is required");
        }
        if (agent.getName() == null || agent.getName().isBlank()) {
            throw AppException.badRequest("Agent name is required");
        }
        if (agent.getPhone() == null || !agent.getPhone().trim().matches("^[0-9+\\-\\s]{7,20}$")) {
            throw AppException.badRequest("Valid agent phone number is required");
        }
        if (agent.getEmail() == null || !agent.getEmail().trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw AppException.badRequest("Valid agent email is required");
        }
        if (agent.getCommissionRate() == null
                || agent.getCommissionRate().compareTo(BigDecimal.ZERO) < 0
                || agent.getCommissionRate().compareTo(HUNDRED) > 0) {
            throw AppException.badRequest("Commission rate must be between 0 and 100");
        }
    }

    static Agent mapAgent(ResultSet rs) throws SQLException {
        Agent a = new Agent();
        a.setAgentId(rs.getInt("agent_id"));
        a.setName(rs.getString("name"));
        a.setPhone(rs.getString("phone"));
        a.setEmail(rs.getString("email"));
        a.setCommissionRate(rs.getBigDecimal("commission_rate"));
        a.setAssignedPropertyCount(rs.getInt("assigned_count"));
        BigDecimal totalReceived = rs.getBigDecimal("total_received");
        if (totalReceived == null) {
            totalReceived = BigDecimal.ZERO;
        }
        a.setTotalPaymentsReceived(totalReceived);
        BigDecimal commission = totalReceived
                .multiply(a.getCommissionRate())
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
        a.setTotalCommission(commission);
        return a;
    }
}
