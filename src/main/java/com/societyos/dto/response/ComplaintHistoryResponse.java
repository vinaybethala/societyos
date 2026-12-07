package com.societyos.dto.response;

import com.societyos.entity.ComplaintHistory;
import com.societyos.entity.enums.ComplaintStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Complaint status change audit entry")
public record ComplaintHistoryResponse(
        Long id,
        Long complaintId,
        Long changedByUserId,
        String changedByName,
        ComplaintStatus fromStatus,
        ComplaintStatus toStatus,
        String remarks,
        LocalDateTime createdAt
) {
    public static ComplaintHistoryResponse fromEntity(ComplaintHistory history) {
        return new ComplaintHistoryResponse(
                history.getId(),
                history.getComplaint() != null ? history.getComplaint().getId() : null,
                history.getChangedBy() != null ? history.getChangedBy().getId() : null,
                history.getChangedBy() != null ? history.getChangedBy().getFullName() : null,
                history.getFromStatus(),
                history.getToStatus(),
                history.getRemarks(),
                history.getCreatedAt()
        );
    }
}
