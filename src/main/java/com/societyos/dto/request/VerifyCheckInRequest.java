package com.societyos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request by gate security to verify a pass code and check in a visitor")
public record VerifyCheckInRequest(
        @Schema(example = "VIS-A7K9M2")
        @NotBlank(message = "Pass code is required")
        @Size(max = 20, message = "Pass code cannot exceed 20 characters")
        String passCode,

        @Schema(example = "1", description = "Destination flat ID claimed by visitor at gate")
        @NotNull(message = "Flat ID is required")
        Long flatId,

        @Schema(example = "Verified ID at Gate 1")
        @Size(max = 255, message = "Remarks cannot exceed 255 characters")
        String remarks
) {
}
