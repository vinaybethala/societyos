package com.societyos.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Personal overview dashboard metrics for Residents")
public record ResidentDashboardResponse(
        long activeFlatsCount,
        BigDecimal totalDueAmount,
        long unpaidInvoicesCount,
        long overdueInvoicesCount,
        long myOpenComplaintsCount,
        long pendingVisitorApprovalsCount
) {
}
