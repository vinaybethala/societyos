package com.societyos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@Schema(description = "Resident decision to approve or reject a walk-in visitor")
public record VisitorDecisionRequest(
        @Schema(example = "true")
        boolean approved,

        @Schema(example = "4", description = "Validity hours from approval if approved (default 4h)")
        @Min(value = 1, message = "Valid hours must be at least 1")
        @Max(value = 72, message = "Valid hours cannot exceed 72")
        Integer validHours,

        @Schema(example = "Please let them enter")
        @Size(max = 255, message = "Remarks cannot exceed 255 characters")
        String remarks
) {
}
