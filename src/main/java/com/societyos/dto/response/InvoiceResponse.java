package com.societyos.dto.response;

import com.societyos.entity.Invoice;
import com.societyos.entity.enums.InvoiceStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Schema(description = "Monthly maintenance invoice representation")
public record InvoiceResponse(
        Long id,
        String invoiceNumber,
        Long flatId,
        String blockName,
        String flatNumber,
        String billingMonth,
        BigDecimal baseAmount,
        BigDecimal lateFee,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal remainingAmount,
        InvoiceStatus status,
        LocalDate dueDate,
        boolean lateFeeApplied,
        Long version,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static InvoiceResponse fromEntity(Invoice invoice) {
        String blockName = (invoice.getFlat() != null && invoice.getFlat().getBlock() != null)
                ? invoice.getFlat().getBlock().getName() : null;
        String flatNumber = invoice.getFlat() != null ? invoice.getFlat().getFlatNumber() : null;
        Long flatId = invoice.getFlat() != null ? invoice.getFlat().getId() : null;

        return new InvoiceResponse(
                invoice.getId(),
                invoice.getInvoiceNumber(),
                flatId,
                blockName,
                flatNumber,
                invoice.getBillingMonth(),
                invoice.getBaseAmount(),
                invoice.getLateFee(),
                invoice.getTotalAmount(),
                invoice.getPaidAmount(),
                invoice.getRemainingAmount(),
                invoice.getStatus(),
                invoice.getDueDate(),
                invoice.isLateFeeApplied(),
                invoice.getVersion(),
                invoice.getCreatedAt(),
                invoice.getUpdatedAt()
        );
    }
}
