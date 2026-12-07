package com.societyos.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

@Schema(description = "Society management overview dashboard metrics for Admins")
public record AdminDashboardResponse(
        long pendingComplaints,
        long slaBreachedComplaints,
        String currentBillingMonth,
        BigDecimal currentMonthBilledAmount,
        BigDecimal currentMonthCollectedAmount,
        BigDecimal currentMonthPendingAmount,
        long openVisitors,
        long occupiedFlats,
        long vacantFlats
) {
}
