package com.societyos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to assign a vendor to a complaint ticket")
public record AssignComplaintRequest(
        @Schema(example = "3")
        @NotNull(message = "Vendor ID is required")
        Long vendorId,

        @Schema(example = "Assigned Ramesh Plumbing for urgent repair")
        @Size(max = 500, message = "Remarks cannot exceed 500 characters")
        String remarks
) {
}
