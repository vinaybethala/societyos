package com.societyos.entity;

import com.societyos.entity.enums.ComplaintCategory;
import com.societyos.entity.enums.ComplaintPriority;
import com.societyos.entity.enums.ComplaintStatus;
import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "complaints")
public class Complaint extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "flat_id", nullable = false)
    private Flat flat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_vendor_id")
    private Vendor assignedVendor;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 50)
    private ComplaintCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 30)
    private ComplaintPriority priority;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "description", nullable = false, columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private ComplaintStatus status = ComplaintStatus.OPEN;

    @Column(name = "sla_due_at", nullable = false)
    private LocalDateTime slaDueAt;

    @Column(name = "sla_breached", nullable = false)
    private boolean slaBreached = false;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "resolution_notes", columnDefinition = "TEXT")
    private String resolutionNotes;

    @Column(name = "resident_rating")
    private Integer residentRating;

    @Column(name = "resident_feedback", columnDefinition = "TEXT")
    private String residentFeedback;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public Complaint() {
    }

    public Complaint(Flat flat, User createdBy, Vendor assignedVendor, ComplaintCategory category,
                     ComplaintPriority priority, String title, String description, ComplaintStatus status,
                     LocalDateTime slaDueAt, boolean slaBreached) {
        this.flat = flat;
        this.createdBy = createdBy;
        this.assignedVendor = assignedVendor;
        this.category = category;
        this.priority = priority;
        this.title = title;
        this.description = description;
        this.status = status != null ? status : ComplaintStatus.OPEN;
        this.slaDueAt = slaDueAt;
        this.slaBreached = slaBreached;
    }

    public static ComplaintBuilder builder() {
        return new ComplaintBuilder();
    }

    public static class ComplaintBuilder {
        private Flat flat;
        private User createdBy;
        private Vendor assignedVendor;
        private ComplaintCategory category;
        private ComplaintPriority priority;
        private String title;
        private String description;
        private ComplaintStatus status = ComplaintStatus.OPEN;
        private LocalDateTime slaDueAt;
        private boolean slaBreached = false;

        public ComplaintBuilder flat(Flat flat) {
            this.flat = flat;
            return this;
        }

        public ComplaintBuilder createdBy(User createdBy) {
            this.createdBy = createdBy;
            return this;
        }

        public ComplaintBuilder assignedVendor(Vendor assignedVendor) {
            this.assignedVendor = assignedVendor;
            return this;
        }

        public ComplaintBuilder category(ComplaintCategory category) {
            this.category = category;
            return this;
        }

        public ComplaintBuilder priority(ComplaintPriority priority) {
            this.priority = priority;
            return this;
        }

        public ComplaintBuilder title(String title) {
            this.title = title;
            return this;
        }

        public ComplaintBuilder description(String description) {
            this.description = description;
            return this;
        }

        public ComplaintBuilder status(ComplaintStatus status) {
            this.status = status;
            return this;
        }

        public ComplaintBuilder slaDueAt(LocalDateTime slaDueAt) {
            this.slaDueAt = slaDueAt;
            return this;
        }

        public ComplaintBuilder slaBreached(boolean slaBreached) {
            this.slaBreached = slaBreached;
            return this;
        }

        public Complaint build() {
            return new Complaint(flat, createdBy, assignedVendor, category, priority,
                    title, description, status, slaDueAt, slaBreached);
        }
    }

    public Flat getFlat() {
        return flat;
    }

    public void setFlat(Flat flat) {
        this.flat = flat;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public Vendor getAssignedVendor() {
        return assignedVendor;
    }

    public void setAssignedVendor(Vendor assignedVendor) {
        this.assignedVendor = assignedVendor;
    }

    public ComplaintCategory getCategory() {
        return category;
    }

    public void setCategory(ComplaintCategory category) {
        this.category = category;
    }

    public ComplaintPriority getPriority() {
        return priority;
    }

    public void setPriority(ComplaintPriority priority) {
        this.priority = priority;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ComplaintStatus getStatus() {
        return status;
    }

    public void setStatus(ComplaintStatus status) {
        this.status = status;
    }

    public LocalDateTime getSlaDueAt() {
        return slaDueAt;
    }

    public void setSlaDueAt(LocalDateTime slaDueAt) {
        this.slaDueAt = slaDueAt;
    }

    public boolean isSlaBreached() {
        return slaBreached;
    }

    public void setSlaBreached(boolean slaBreached) {
        this.slaBreached = slaBreached;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }

    public String getResolutionNotes() {
        return resolutionNotes;
    }

    public void setResolutionNotes(String resolutionNotes) {
        this.resolutionNotes = resolutionNotes;
    }

    public Integer getResidentRating() {
        return residentRating;
    }

    public void setResidentRating(Integer residentRating) {
        this.residentRating = residentRating;
    }

    public String getResidentFeedback() {
        return residentFeedback;
    }

    public void setResidentFeedback(String residentFeedback) {
        this.residentFeedback = residentFeedback;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }
}
