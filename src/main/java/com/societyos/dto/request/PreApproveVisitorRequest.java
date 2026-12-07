package com.societyos.dto.request;

import com.societyos.entity.enums.VisitorType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Schema(description = "Request by a resident to pre-approve an expected visitor")
public record PreApproveVisitorRequest(
        @Schema(example = "1")
        @NotNull(message = "Flat ID is required")
        Long flatId,

        @Schema(example = "Amit Verma")
        @NotBlank(message = "Visitor name is required")
        @Size(max = 100, message = "Visitor name cannot exceed 100 characters")
        String visitorName,

        @Schema(example = "+919811122233")
        @NotBlank(message = "Visitor phone is required")
        @Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "Phone must be valid with optional + prefix and 7-15 digits")
        String visitorPhone,

        @Schema(example = "GUEST")
        @NotNull(message = "Visitor type is required")
        VisitorType visitorType,

        @Schema(description = "Start of allowed entry window")
        @NotNull(message = "validFrom timestamp is required")
        LocalDateTime validFrom,

        @Schema(description = "End of allowed entry window")
        @NotNull(message = "validTo timestamp is required")
        LocalDateTime validTo,

        @Schema(example = "Family dinner guest")
        @Size(max = 255, message = "Remarks cannot exceed 255 characters")
        String remarks
) {
}
