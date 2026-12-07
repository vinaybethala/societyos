package com.societyos.entity;

import com.societyos.entity.enums.ComplaintStatus;
import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "complaint_history")
@EntityListeners(AuditingEntityListener.class)
public class ComplaintHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by_user_id", nullable = false)
    private User changedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", length = 30)
    private ComplaintStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_status", nullable = false, length = 30)
    private ComplaintStatus toStatus;

    @Column(name = "remarks", length = 500)
    private String remarks;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public ComplaintHistory() {
    }

    public ComplaintHistory(Complaint complaint, User changedBy, ComplaintStatus fromStatus,
                            ComplaintStatus toStatus, String remarks) {
        this.complaint = complaint;
        this.changedBy = changedBy;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.remarks = remarks;
    }

    public static ComplaintHistoryBuilder builder() {
        return new ComplaintHistoryBuilder();
    }

    public static class ComplaintHistoryBuilder {
        private Complaint complaint;
        private User changedBy;
        private ComplaintStatus fromStatus;
        private ComplaintStatus toStatus;
        private String remarks;

        public ComplaintHistoryBuilder complaint(Complaint complaint) {
            this.complaint = complaint;
            return this;
        }

        public ComplaintHistoryBuilder changedBy(User changedBy) {
            this.changedBy = changedBy;
            return this;
        }

        public ComplaintHistoryBuilder fromStatus(ComplaintStatus fromStatus) {
            this.fromStatus = fromStatus;
            return this;
        }

        public ComplaintHistoryBuilder toStatus(ComplaintStatus toStatus) {
            this.toStatus = toStatus;
            return this;
        }

        public ComplaintHistoryBuilder remarks(String remarks) {
            this.remarks = remarks;
            return this;
        }

        public ComplaintHistory build() {
            return new ComplaintHistory(complaint, changedBy, fromStatus, toStatus, remarks);
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Complaint getComplaint() {
        return complaint;
    }

    public void setComplaint(Complaint complaint) {
        this.complaint = complaint;
    }

    public User getChangedBy() {
        return changedBy;
    }

    public void setChangedBy(User changedBy) {
        this.changedBy = changedBy;
    }

    public ComplaintStatus getFromStatus() {
        return fromStatus;
    }

    public void setFromStatus(ComplaintStatus fromStatus) {
        this.fromStatus = fromStatus;
    }

    public ComplaintStatus getToStatus() {
        return toStatus;
    }

    public void setToStatus(ComplaintStatus toStatus) {
        this.toStatus = toStatus;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
