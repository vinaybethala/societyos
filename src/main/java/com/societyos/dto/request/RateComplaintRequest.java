package com.societyos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to rate complaint resolution (1 to 5 stars)")
public record RateComplaintRequest(
        @Schema(example = "5")
        @NotNull(message = "Rating is required")
        @Min(value = 1, message = "Rating must be at least 1")
        @Max(value = 5, message = "Rating cannot exceed 5")
        Integer rating,

        @Schema(example = "Quick and clean repair by vendor.")
        @Size(max = 1000, message = "Feedback cannot exceed 1000 characters")
        String feedback
) {
}
