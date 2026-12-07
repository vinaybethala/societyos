package com.societyos.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Flat with overdue invoice in defaulters report")
public record DefaulterResponse(
        Long invoiceId,
        String invoiceNumber,
        Long flatId,
        String blockName,
        String flatNumber,
        String billingMonth,
        LocalDate dueDate,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        long daysOverdue,
        List<String> residentNames,
        List<String> residentEmails
) {
}
