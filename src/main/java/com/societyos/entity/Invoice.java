package com.societyos.entity;

import com.societyos.entity.enums.InvoiceStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "invoices", uniqueConstraints = {
        @UniqueConstraint(name = "uk_invoices_flat_billing_month", columnNames = {"flat_id", "billing_month"})
})
public class Invoice extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flat_id", nullable = false)
    private Flat flat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maintenance_plan_id", nullable = false)
    private MaintenancePlan maintenancePlan;

    @Column(name = "invoice_number", nullable = false, unique = true, length = 50)
    private String invoiceNumber;

    @Column(name = "billing_month", nullable = false, length = 7)
    private String billingMonth;

    @Column(name = "base_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal baseAmount;

    @Column(name = "late_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal lateFee = BigDecimal.ZERO;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "paid_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal paidAmount = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private InvoiceStatus status = InvoiceStatus.PENDING;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "late_fee_applied", nullable = false)
    private boolean lateFeeApplied = false;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public Invoice() {
    }

    public Invoice(Flat flat, MaintenancePlan maintenancePlan, String invoiceNumber, String billingMonth,
                   BigDecimal baseAmount, BigDecimal lateFee, BigDecimal totalAmount, BigDecimal paidAmount,
                   InvoiceStatus status, LocalDate dueDate, boolean lateFeeApplied) {
        this.flat = flat;
        this.maintenancePlan = maintenancePlan;
        this.invoiceNumber = invoiceNumber;
        this.billingMonth = billingMonth;
        this.baseAmount = baseAmount;
        this.lateFee = lateFee != null ? lateFee : BigDecimal.ZERO;
        this.totalAmount = totalAmount;
        this.paidAmount = paidAmount != null ? paidAmount : BigDecimal.ZERO;
        this.status = status != null ? status : InvoiceStatus.PENDING;
        this.dueDate = dueDate;
        this.lateFeeApplied = lateFeeApplied;
    }

    public static InvoiceBuilder builder() {
        return new InvoiceBuilder();
    }

    public static class InvoiceBuilder {
        private Flat flat;
        private MaintenancePlan maintenancePlan;
        private String invoiceNumber;
        private String billingMonth;
        private BigDecimal baseAmount;
        private BigDecimal lateFee = BigDecimal.ZERO;
        private BigDecimal totalAmount;
        private BigDecimal paidAmount = BigDecimal.ZERO;
        private InvoiceStatus status = InvoiceStatus.PENDING;
        private LocalDate dueDate;
        private boolean lateFeeApplied = false;

        public InvoiceBuilder flat(Flat flat) {
            this.flat = flat;
            return this;
        }

        public InvoiceBuilder maintenancePlan(MaintenancePlan maintenancePlan) {
            this.maintenancePlan = maintenancePlan;
            return this;
        }

        public InvoiceBuilder invoiceNumber(String invoiceNumber) {
            this.invoiceNumber = invoiceNumber;
            return this;
        }

        public InvoiceBuilder billingMonth(String billingMonth) {
            this.billingMonth = billingMonth;
            return this;
        }

        public InvoiceBuilder baseAmount(BigDecimal baseAmount) {
            this.baseAmount = baseAmount;
            return this;
        }

        public InvoiceBuilder lateFee(BigDecimal lateFee) {
            this.lateFee = lateFee;
            return this;
        }

        public InvoiceBuilder totalAmount(BigDecimal totalAmount) {
            this.totalAmount = totalAmount;
            return this;
        }

        public InvoiceBuilder paidAmount(BigDecimal paidAmount) {
            this.paidAmount = paidAmount;
            return this;
        }

        public InvoiceBuilder status(InvoiceStatus status) {
            this.status = status;
            return this;
        }

        public InvoiceBuilder dueDate(LocalDate dueDate) {
            this.dueDate = dueDate;
            return this;
        }

        public InvoiceBuilder lateFeeApplied(boolean lateFeeApplied) {
            this.lateFeeApplied = lateFeeApplied;
            return this;
        }

        public Invoice build() {
            return new Invoice(flat, maintenancePlan, invoiceNumber, billingMonth, baseAmount,
                    lateFee, totalAmount, paidAmount, status, dueDate, lateFeeApplied);
        }
    }

    public BigDecimal getRemainingAmount() {
        return totalAmount.subtract(paidAmount);
    }

    public Flat getFlat() {
        return flat;
    }

    public void setFlat(Flat flat) {
        this.flat = flat;
    }

    public MaintenancePlan getMaintenancePlan() {
        return maintenancePlan;
    }

    public void setMaintenancePlan(MaintenancePlan maintenancePlan) {
        this.maintenancePlan = maintenancePlan;
    }

    public String getInvoiceNumber() {
        return invoiceNumber;
    }

    public void setInvoiceNumber(String invoiceNumber) {
        this.invoiceNumber = invoiceNumber;
    }

    public String getBillingMonth() {
        return billingMonth;
    }

    public void setBillingMonth(String billingMonth) {
        this.billingMonth = billingMonth;
    }

    public BigDecimal getBaseAmount() {
        return baseAmount;
    }

    public void setBaseAmount(BigDecimal baseAmount) {
        this.baseAmount = baseAmount;
    }

    public BigDecimal getLateFee() {
        return lateFee;
    }

    public void setLateFee(BigDecimal lateFee) {
        this.lateFee = lateFee;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(BigDecimal paidAmount) {
        this.paidAmount = paidAmount;
    }

    public InvoiceStatus getStatus() {
        return status;
    }

    public void setStatus(InvoiceStatus status) {
        this.status = status;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public boolean isLateFeeApplied() {
        return lateFeeApplied;
    }

    public void setLateFeeApplied(boolean lateFeeApplied) {
        this.lateFeeApplied = lateFeeApplied;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
