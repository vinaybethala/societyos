package com.societyos.controller;

import com.societyos.dto.response.DefaulterResponse;
import com.societyos.dto.response.ErrorResponse;
import com.societyos.dto.response.MonthlyCollectionReportResponse;
import com.societyos.service.BillingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
@Tag(name = "Financial Reports (Admin)", description = "Administrative endpoints for monthly collection summaries and defaulter tracking")
public class ReportController {

    private final BillingService billingService;

    public ReportController(BillingService billingService) {
        this.billingService = billingService;
    }

    @GetMapping("/collections")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Monthly collection summary", description = "Admin only. Returns aggregated billed, collected, pending, and overdue amounts for the given YYYY-MM month.")
    @ApiResponse(responseCode = "200", description = "Collection report returned",
            content = @Content(schema = @Schema(implementation = MonthlyCollectionReportResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid month format",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<MonthlyCollectionReportResponse> getMonthlyCollectionReport(
            @RequestParam(required = false) String month) {
        String targetMonth = (month == null || month.isBlank()) ? YearMonth.now().toString() : month;
        return ResponseEntity.ok(billingService.getMonthlyCollectionReport(targetMonth));
    }

    @GetMapping("/defaulters")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Defaulters list", description = "Admin only. Lists all flats with overdue unpaid invoices sorted by oldest due date first.")
    @ApiResponse(responseCode = "200", description = "Defaulters list returned")
    public ResponseEntity<List<DefaulterResponse>> getDefaultersReport() {
        return ResponseEntity.ok(billingService.getDefaultersReport());
    }
}
