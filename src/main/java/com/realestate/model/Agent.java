package com.realestate.model;

import java.math.BigDecimal;

public class Agent {
    private int agentId;
    private String name;
    private String phone;
    private String email;
    private BigDecimal commissionRate;

    // Computed summary fields for agent & commission views
    private int assignedPropertyCount;
    private BigDecimal totalPaymentsReceived;
    private BigDecimal totalCommission;

    public Agent() {
    }

    public int getAgentId() {
        return agentId;
    }

    public void setAgentId(int agentId) {
        this.agentId = agentId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public BigDecimal getCommissionRate() {
        return commissionRate;
    }

    public void setCommissionRate(BigDecimal commissionRate) {
        this.commissionRate = commissionRate;
    }

    public int getAssignedPropertyCount() {
        return assignedPropertyCount;
    }

    public void setAssignedPropertyCount(int assignedPropertyCount) {
        this.assignedPropertyCount = assignedPropertyCount;
    }

    public BigDecimal getTotalPaymentsReceived() {
        return totalPaymentsReceived;
    }

    public void setTotalPaymentsReceived(BigDecimal totalPaymentsReceived) {
        this.totalPaymentsReceived = totalPaymentsReceived;
    }

    public BigDecimal getTotalCommission() {
        return totalCommission;
    }

    public void setTotalCommission(BigDecimal totalCommission) {
        this.totalCommission = totalCommission;
    }
}
