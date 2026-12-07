package com.societyos.dto.request;

import com.societyos.entity.enums.VisitorType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "Request by gate security to log a walk-in visitor awaiting resident approval")
public record WalkInVisitorRequest(
        @Schema(example = "1")
        @NotNull(message = "Flat ID is required")
        Long flatId,

        @Schema(example = "Courier Delivery Agent")
        @NotBlank(message = "Visitor name is required")
        @Size(max = 100, message = "Visitor name cannot exceed 100 characters")
        String visitorName,

        @Schema(example = "+919800011122")
        @NotBlank(message = "Visitor phone is required")
        @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "Phone must be valid with optional + prefix and 7-15 digits")
        String visitorPhone,

        @Schema(example = "DELIVERY")
        @NotNull(message = "Visitor type is required")
        VisitorType visitorType,

        @Schema(example = "Amazon parcel at main gate")
        @Size(max = 255, message = "Remarks cannot exceed 255 characters")
        String remarks
) {
}
