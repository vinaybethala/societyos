package com.societyos.dto.response;

import com.societyos.entity.MaintenancePlan;
import com.societyos.entity.enums.FlatType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Maintenance billing plan details")
public record MaintenancePlanResponse(
        Long id,
        FlatType flatType,
        BigDecimal monthlyAmount,
        int dueDayOfMonth,
        BigDecimal lateFeeAmount,
        int lateFeeGraceDays,
        boolean active,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static MaintenancePlanResponse fromEntity(MaintenancePlan plan) {
        return new MaintenancePlanResponse(
                plan.getId(),
                plan.getFlatType(),
                plan.getMonthlyAmount(),
                plan.getDueDayOfMonth(),
                plan.getLateFeeAmount(),
                plan.getLateFeeGraceDays(),
                plan.isActive(),
                plan.getCreatedAt(),
                plan.getUpdatedAt()
        );
    }
}
