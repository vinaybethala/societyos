package com.societyos.dto.request;

import com.societyos.entity.enums.ComplaintCategory;
import com.societyos.entity.enums.ComplaintPriority;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "Request to raise a new maintenance complaint ticket")
public record CreateComplaintRequest(
        @Schema(example = "1")
        @NotNull(message = "Flat ID is required")
        Long flatId,

        @Schema(example = "PLUMBING")
        @NotNull(message = "Category is required")
        ComplaintCategory category,

        @Schema(example = "HIGH")
        @NotNull(message = "Priority is required")
        ComplaintPriority priority,

        @Schema(example = "Water leakage in master bathroom")
        @NotBlank(message = "Title is required")
        @Size(min = 5, max = 150, message = "Title must be between 5 and 150 characters")
        String title,

        @Schema(example = "Continuous pipe leakage under the sink causing floor flooding.")
        @NotBlank(message = "Description is required")
        @Size(min = 10, max = 2000, message = "Description must be between 10 and 2000 characters")
        String description
) {
}
