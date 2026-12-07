package com.societyos.dto.response;

import com.societyos.entity.Visitor;
import com.societyos.entity.enums.VisitorStatus;
import com.societyos.entity.enums.VisitorType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Visitor entry / pass details")
public record VisitorResponse(
        Long id,
        Long flatId,
        String blockName,
        String flatNumber,
        Long approvedByUserId,
        String approvedByName,
        String visitorName,
        String visitorPhone,
        VisitorType visitorType,
        String passCode,
        LocalDateTime validFrom,
        LocalDateTime validTo,
        VisitorStatus status,
        LocalDateTime checkInTime,
        LocalDateTime checkOutTime,
        Long securityGuardId,
        String securityGuardName,
        String remarks,
        LocalDateTime createdAt
) {
    public static VisitorResponse fromEntity(Visitor visitor) {
        return new VisitorResponse(
                visitor.getId(),
                visitor.getFlat() != null ? visitor.getFlat().getId() : null,
                visitor.getFlat() != null && visitor.getFlat().getBlock() != null
                        ? visitor.getFlat().getBlock().getName() : null,
                visitor.getFlat() != null ? visitor.getFlat().getFlatNumber() : null,
                visitor.getApprovedBy() != null ? visitor.getApprovedBy().getId() : null,
                visitor.getApprovedBy() != null ? visitor.getApprovedBy().getFullName() : null,
                visitor.getVisitorName(),
                visitor.getVisitorPhone(),
                visitor.getVisitorType(),
                visitor.getPassCode(),
                visitor.getValidFrom(),
                visitor.getValidTo(),
                visitor.getStatus(),
                visitor.getCheckInTime(),
                visitor.getCheckOutTime(),
                visitor.getSecurityGuard() != null ? visitor.getSecurityGuard().getId() : null,
                visitor.getSecurityGuard() != null ? visitor.getSecurityGuard().getFullName() : null,
                visitor.getRemarks(),
                visitor.getCreatedAt()
        );
    }
}
