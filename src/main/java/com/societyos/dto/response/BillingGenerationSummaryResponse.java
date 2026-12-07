package com.societyos.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Summary of monthly invoice generation batch job")
public record BillingGenerationSummaryResponse(
        String billingMonth,
        int totalFlatsEvaluated,
        int invoicesCreated,
        int skippedAlreadyBilled,
        int skippedNoActivePlan
) {
}
