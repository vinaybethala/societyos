package com.societyos.dto.response;

import com.societyos.entity.Complaint;
import com.societyos.entity.enums.ComplaintCategory;
import com.societyos.entity.enums.ComplaintPriority;
import com.societyos.entity.enums.ComplaintStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Complaint ticket representation")
public record ComplaintResponse(
        Long id,
        Long flatId,
        String blockName,
        String flatNumber,
        Long createdByUserId,
        String createdByName,
        Long assignedVendorId,
        String assignedVendorName,
        ComplaintCategory category,
        ComplaintPriority priority,
        String title,
        String description,
        ComplaintStatus status,
        LocalDateTime slaDueAt,
        boolean slaBreached,
        LocalDateTime resolvedAt,
        LocalDateTime closedAt,
        String resolutionNotes,
        Integer residentRating,
        String residentFeedback,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static ComplaintResponse fromEntity(Complaint complaint) {
        return new ComplaintResponse(
                complaint.getId(),
                complaint.getFlat() != null ? complaint.getFlat().getId() : null,
                complaint.getFlat() != null && complaint.getFlat().getBlock() != null
                        ? complaint.getFlat().getBlock().getName() : null,
                complaint.getFlat() != null ? complaint.getFlat().getFlatNumber() : null,
                complaint.getCreatedBy() != null ? complaint.getCreatedBy().getId() : null,
                complaint.getCreatedBy() != null ? complaint.getCreatedBy().getFullName() : null,
                complaint.getAssignedVendor() != null ? complaint.getAssignedVendor().getId() : null,
                complaint.getAssignedVendor() != null ? complaint.getAssignedVendor().getName() : null,
                complaint.getCategory(),
                complaint.getPriority(),
                complaint.getTitle(),
                complaint.getDescription(),
                complaint.getStatus(),
                complaint.getSlaDueAt(),
                complaint.isSlaBreached(),
                complaint.getResolvedAt(),
                complaint.getClosedAt(),
                complaint.getResolutionNotes(),
                complaint.getResidentRating(),
                complaint.getResidentFeedback(),
                complaint.getVersion(),
                complaint.getCreatedAt(),
                complaint.getUpdatedAt()
        );
    }
}
