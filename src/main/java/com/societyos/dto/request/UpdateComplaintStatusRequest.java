package com.societyos.dto.request;

import com.societyos.entity.enums.ComplaintStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to transition complaint ticket status")
public record UpdateComplaintStatusRequest(
        @Schema(example = "IN_PROGRESS")
        @NotNull(message = "Target status is required")
        ComplaintStatus status,

        @Schema(example = "Technician inspected valve and started replacement")
        @Size(max = 500, message = "Remarks cannot exceed 500 characters")
        String remarks
) {
}
