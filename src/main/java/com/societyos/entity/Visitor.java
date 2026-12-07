package com.societyos.entity;

import com.societyos.entity.enums.VisitorStatus;
import com.societyos.entity.enums.VisitorType;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "visitors")
public class Visitor extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flat_id", nullable = false)
    private Flat flat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedBy;

    @Column(name = "visitor_name", nullable = false, length = 100)
    private String visitorName;

    @Column(name = "visitor_phone", nullable = false, length = 20)
    private String visitorPhone;

    @Enumerated(EnumType.STRING)
    @Column(name = "visitor_type", nullable = false, length = 30)
    private VisitorType visitorType;

    @Column(name = "pass_code", nullable = false, unique = true, length = 20)
    private String passCode;

    @Column(name = "valid_from", nullable = false)
    private LocalDateTime validFrom;

    @Column(name = "valid_to", nullable = false)
    private LocalDateTime validTo;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private VisitorStatus status = VisitorStatus.PRE_APPROVED;

    @Column(name = "check_in_time")
    private LocalDateTime checkInTime;

    @Column(name = "check_out_time")
    private LocalDateTime checkOutTime;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "security_guard_id")
    private User securityGuard;

    @Column(name = "remarks", length = 255)
    private String remarks;

    public Visitor() {
    }

    public Visitor(Flat flat, User approvedBy, String visitorName, String visitorPhone,
                   VisitorType visitorType, String passCode, LocalDateTime validFrom,
                   LocalDateTime validTo, VisitorStatus status, LocalDateTime checkInTime,
                   LocalDateTime checkOutTime, User securityGuard, String remarks) {
        this.flat = flat;
        this.approvedBy = approvedBy;
        this.visitorName = visitorName;
        this.visitorPhone = visitorPhone;
        this.visitorType = visitorType;
        this.passCode = passCode;
        this.validFrom = validFrom;
        this.validTo = validTo;
        this.status = status != null ? status : VisitorStatus.PRE_APPROVED;
        this.checkInTime = checkInTime;
        this.checkOutTime = checkOutTime;
        this.securityGuard = securityGuard;
        this.remarks = remarks;
    }

    public static VisitorBuilder builder() {
        return new VisitorBuilder();
    }

    public static class VisitorBuilder {
        private Flat flat;
        private User approvedBy;
        private String visitorName;
        private String visitorPhone;
        private VisitorType visitorType;
        private String passCode;
        private LocalDateTime validFrom;
        private LocalDateTime validTo;
        private VisitorStatus status = VisitorStatus.PRE_APPROVED;
        private LocalDateTime checkInTime;
        private LocalDateTime checkOutTime;
        private User securityGuard;
        private String remarks;

        public VisitorBuilder flat(Flat flat) {
            this.flat = flat;
            return this;
        }

        public VisitorBuilder approvedBy(User approvedBy) {
            this.approvedBy = approvedBy;
            return this;
        }

        public VisitorBuilder visitorName(String visitorName) {
            this.visitorName = visitorName;
            return this;
        }

        public VisitorBuilder visitorPhone(String visitorPhone) {
            this.visitorPhone = visitorPhone;
            return this;
        }

        public VisitorBuilder visitorType(VisitorType visitorType) {
            this.visitorType = visitorType;
            return this;
        }

        public VisitorBuilder passCode(String passCode) {
            this.passCode = passCode;
            return this;
        }

        public VisitorBuilder validFrom(LocalDateTime validFrom) {
            this.validFrom = validFrom;
            return this;
        }

        public VisitorBuilder validTo(LocalDateTime validTo) {
            this.validTo = validTo;
            return this;
        }

        public VisitorBuilder status(VisitorStatus status) {
            this.status = status;
            return this;
        }

        public VisitorBuilder checkInTime(LocalDateTime checkInTime) {
            this.checkInTime = checkInTime;
            return this;
        }

        public VisitorBuilder checkOutTime(LocalDateTime checkOutTime) {
            this.checkOutTime = checkOutTime;
            return this;
        }

        public VisitorBuilder securityGuard(User securityGuard) {
            this.securityGuard = securityGuard;
            return this;
        }

        public VisitorBuilder remarks(String remarks) {
            this.remarks = remarks;
            return this;
        }

        public Visitor build() {
            return new Visitor(flat, approvedBy, visitorName, visitorPhone, visitorType,
                    passCode, validFrom, validTo, status, checkInTime, checkOutTime, securityGuard, remarks);
        }
    }

    public Flat getFlat() {
        return flat;
    }

    public void setFlat(Flat flat) {
        this.flat = flat;
    }

    public User getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(User approvedBy) {
        this.approvedBy = approvedBy;
    }

    public String getVisitorName() {
        return visitorName;
    }

    public void setVisitorName(String visitorName) {
        this.visitorName = visitorName;
    }

    public String getVisitorPhone() {
        return visitorPhone;
    }

    public void setVisitorPhone(String visitorPhone) {
        this.visitorPhone = visitorPhone;
    }

    public VisitorType getVisitorType() {
        return visitorType;
    }

    public void setVisitorType(VisitorType visitorType) {
        this.visitorType = visitorType;
    }

    public String getPassCode() {
        return passCode;
    }

    public void setPassCode(String passCode) {
        this.passCode = passCode;
    }

    public LocalDateTime getValidFrom() {
        return validFrom;
    }

    public void setValidFrom(LocalDateTime validFrom) {
        this.validFrom = validFrom;
    }

    public LocalDateTime getValidTo() {
        return validTo;
    }

    public void setValidTo(LocalDateTime validTo) {
        this.validTo = validTo;
    }

    public VisitorStatus getStatus() {
        return status;
    }

    public void setStatus(VisitorStatus status) {
        this.status = status;
    }

    public LocalDateTime getCheckInTime() {
        return checkInTime;
    }

    public void setCheckInTime(LocalDateTime checkInTime) {
        this.checkInTime = checkInTime;
    }

    public LocalDateTime getCheckOutTime() {
        return checkOutTime;
    }

    public void setCheckOutTime(LocalDateTime checkOutTime) {
        this.checkOutTime = checkOutTime;
    }

    public User getSecurityGuard() {
        return securityGuard;
    }

    public void setSecurityGuard(User securityGuard) {
        this.securityGuard = securityGuard;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }
}
