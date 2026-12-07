package com.societyos.entity;

import com.societyos.entity.enums.FlatType;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "maintenance_plans")
public class MaintenancePlan extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "flat_type", nullable = false, unique = true, length = 30)
    private FlatType flatType;

    @Column(name = "monthly_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal monthlyAmount;

    @Column(name = "due_day_of_month", nullable = false)
    private int dueDayOfMonth = 5;

    @Column(name = "late_fee_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal lateFeeAmount = BigDecimal.ZERO;

    @Column(name = "late_fee_grace_days", nullable = false)
    private int lateFeeGraceDays = 5;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    public MaintenancePlan() {
    }

    public MaintenancePlan(FlatType flatType, BigDecimal monthlyAmount, int dueDayOfMonth,
                           BigDecimal lateFeeAmount, int lateFeeGraceDays, boolean active) {
        this.flatType = flatType;
        this.monthlyAmount = monthlyAmount;
        this.dueDayOfMonth = dueDayOfMonth;
        this.lateFeeAmount = lateFeeAmount != null ? lateFeeAmount : BigDecimal.ZERO;
        this.lateFeeGraceDays = lateFeeGraceDays;
        this.active = active;
    }

    public static MaintenancePlanBuilder builder() {
        return new MaintenancePlanBuilder();
    }

    public static class MaintenancePlanBuilder {
        private FlatType flatType;
        private BigDecimal monthlyAmount;
        private int dueDayOfMonth = 5;
        private BigDecimal lateFeeAmount = BigDecimal.ZERO;
        private int lateFeeGraceDays = 5;
        private boolean active = true;

        public MaintenancePlanBuilder flatType(FlatType flatType) {
            this.flatType = flatType;
            return this;
        }

        public MaintenancePlanBuilder monthlyAmount(BigDecimal monthlyAmount) {
            this.monthlyAmount = monthlyAmount;
            return this;
        }

        public MaintenancePlanBuilder dueDayOfMonth(int dueDayOfMonth) {
            this.dueDayOfMonth = dueDayOfMonth;
            return this;
        }

        public MaintenancePlanBuilder lateFeeAmount(BigDecimal lateFeeAmount) {
            this.lateFeeAmount = lateFeeAmount;
            return this;
        }

        public MaintenancePlanBuilder lateFeeGraceDays(int lateFeeGraceDays) {
            this.lateFeeGraceDays = lateFeeGraceDays;
            return this;
        }

        public MaintenancePlanBuilder active(boolean active) {
            this.active = active;
            return this;
        }

        public MaintenancePlan build() {
            return new MaintenancePlan(flatType, monthlyAmount, dueDayOfMonth, lateFeeAmount, lateFeeGraceDays, active);
        }
    }

    public FlatType getFlatType() {
        return flatType;
    }

    public void setFlatType(FlatType flatType) {
        this.flatType = flatType;
    }

    public BigDecimal getMonthlyAmount() {
        return monthlyAmount;
    }

    public void setMonthlyAmount(BigDecimal monthlyAmount) {
        this.monthlyAmount = monthlyAmount;
    }

    public int getDueDayOfMonth() {
        return dueDayOfMonth;
    }

    public void setDueDayOfMonth(int dueDayOfMonth) {
        this.dueDayOfMonth = dueDayOfMonth;
    }

    public BigDecimal getLateFeeAmount() {
        return lateFeeAmount;
    }

    public void setLateFeeAmount(BigDecimal lateFeeAmount) {
        this.lateFeeAmount = lateFeeAmount;
    }

    public int getLateFeeGraceDays() {
        return lateFeeGraceDays;
    }

    public void setLateFeeGraceDays(int lateFeeGraceDays) {
        this.lateFeeGraceDays = lateFeeGraceDays;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
