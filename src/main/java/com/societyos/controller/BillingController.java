package com.societyos.controller;

import com.societyos.dto.request.PayInvoiceRequest;
import com.societyos.dto.response.BillingGenerationSummaryResponse;
import com.societyos.dto.response.ErrorResponse;
import com.societyos.dto.response.InvoiceResponse;
import com.societyos.dto.response.PaymentResponse;
import com.societyos.entity.enums.InvoiceStatus;
import com.societyos.exception.BadRequestException;
import com.societyos.service.BillingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;

@RestController
@RequestMapping("/api/v1/invoices")
@Tag(name = "Invoices & Payments", description = "Endpoints for monthly maintenance invoice generation, lookup, and idempotent payments")
public class BillingController {

    private final BillingService billingService;

    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    @PostMapping("/generate-monthly")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Trigger monthly invoice generation", description = "Admin only. Idempotently generates invoices for all flats with an active plan for the specified YYYY-MM month (defaults to current month).")
    @ApiResponse(responseCode = "200", description = "Generation summary returned",
            content = @Content(schema = @Schema(implementation = BillingGenerationSummaryResponse.class)))
    public ResponseEntity<BillingGenerationSummaryResponse> generateMonthlyInvoices(
            @RequestParam(required = false) String billingMonth) {
        YearMonth targetMonth;
        if (billingMonth == null || billingMonth.isBlank()) {
            targetMonth = YearMonth.now();
        } else {
            try {
                targetMonth = YearMonth.parse(billingMonth.trim());
            } catch (DateTimeParseException ex) {
                throw new BadRequestException("Invalid billingMonth format. Expected YYYY-MM, got: " + billingMonth);
            }
        }
        return ResponseEntity.ok(billingService.generateMonthlyInvoices(targetMonth));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all invoices", description = "Admin only. Paginated invoice list with optional billingMonth, status, and flatId filters.")
    @ApiResponse(responseCode = "200", description = "Paginated invoices returned")
    public ResponseEntity<Page<InvoiceResponse>> getAllInvoices(
            @RequestParam(required = false) String billingMonth,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(required = false) Long flatId,
            @PageableDefault(size = 20, sort = "dueDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(billingService.getAllInvoices(billingMonth, status, flatId, pageable));
    }

    @GetMapping("/my-invoices")
    @PreAuthorize("hasRole('RESIDENT')")
    @Operation(summary = "Get current resident's invoices", description = "Returns paginated maintenance invoices for the flats currently occupied by the authenticated user.")
    @ApiResponse(responseCode = "200", description = "Resident invoices returned")
    public ResponseEntity<Page<InvoiceResponse>> getMyInvoices(
            @PageableDefault(size = 20, sort = "dueDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(billingService.getMyInvoices(pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT')")
    @Operation(summary = "Get invoice by ID", description = "Returns invoice details. Residents may only view invoices belonging to their active flats.")
    @ApiResponse(responseCode = "200", description = "Invoice found",
            content = @Content(schema = @Schema(implementation = InvoiceResponse.class)))
    @ApiResponse(responseCode = "403", description = "Access denied",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Invoice not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<InvoiceResponse> getInvoiceById(@PathVariable Long id) {
        return ResponseEntity.ok(billingService.getInvoiceById(id));
    }

    @PostMapping("/{id}/pay")
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN')")
    @Operation(summary = "Pay an invoice", description = "Processes a mock payment inside a transaction. Requires an Idempotency-Key header to prevent duplicate charges.")
    @ApiResponse(responseCode = "200", description = "Payment processed (or replayed idempotently)",
            content = @Content(schema = @Schema(implementation = PaymentResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid amount, missing Idempotency-Key, or invoice already paid",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Optimistic lock conflict or Idempotency-Key conflict",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<PaymentResponse> payInvoice(
            @PathVariable Long id,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PayInvoiceRequest request) {
        return ResponseEntity.ok(billingService.payInvoice(id, idempotencyKey, request));
    }
}
