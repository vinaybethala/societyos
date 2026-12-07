package com.societyos.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Monthly maintenance collection summary report")
public record MonthlyCollectionReportResponse(
        String billingMonth,
        long totalInvoices,
        long paidInvoices,
        long pendingInvoices,
        long overdueInvoices,
        BigDecimal totalBilledAmount,
        BigDecimal totalCollectedAmount,
        BigDecimal totalPendingAmount,
        BigDecimal totalOverdueAmount
) {
}
