package com.societyos.dto.request;

import com.societyos.entity.enums.FlatType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

@Schema(description = "Request to create or update a maintenance billing plan for a flat type")
public record UpsertMaintenancePlanRequest(
        @Schema(example = "TWO_BHK")
        @NotNull(message = "Flat type is required")
        FlatType flatType,

        @Schema(example = "3500.00")
        @NotNull(message = "Monthly amount is required")
        @DecimalMin(value = "0.01", message = "Monthly amount must be greater than 0")
        BigDecimal monthlyAmount,

        @Schema(example = "5", description = "Day of month when invoice is due (1-28)")
        @Min(value = 1, message = "Due day of month must be between 1 and 28")
        @Max(value = 28, message = "Due day of month must be between 1 and 28")
        int dueDayOfMonth,

        @Schema(example = "250.00")
        @NotNull(message = "Late fee amount is required")
        @DecimalMin(value = "0.00", message = "Late fee amount cannot be negative")
        BigDecimal lateFeeAmount,

        @Schema(example = "5", description = "Grace days after due date before marking overdue and applying late fee")
        @Min(value = 0, message = "Late fee grace days cannot be negative")
        @Max(value = 30, message = "Late fee grace days cannot exceed 30")
        int lateFeeGraceDays,

        @Schema(example = "true")
        boolean active
) {
}
