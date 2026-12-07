package com.societyos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Schema(description = "Request to pay an invoice")
public record PayInvoiceRequest(
        @Schema(example = "3500.00", description = "Payment amount (must be > 0 and <= remaining invoice due)")
        @NotNull(message = "Payment amount is required")
        @DecimalMin(value = "0.01", message = "Payment amount must be greater than 0")
        BigDecimal amount,

        @Schema(example = "MOCK_UPI", description = "Payment method (e.g., MOCK_UPI, MOCK_CARD, MOCK_NETBANKING)")
        @Size(max = 30, message = "Payment method cannot exceed 30 characters")
        String paymentMethod
) {
}
