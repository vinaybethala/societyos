package com.societyos.controller;

import com.societyos.dto.request.AssignComplaintRequest;
import com.societyos.dto.request.CreateComplaintRequest;
import com.societyos.dto.request.RateComplaintRequest;
import com.societyos.dto.request.UpdateComplaintStatusRequest;
import com.societyos.dto.response.ComplaintHistoryResponse;
import com.societyos.dto.response.ComplaintResponse;
import com.societyos.dto.response.ErrorResponse;
import com.societyos.entity.enums.ComplaintCategory;
import com.societyos.entity.enums.ComplaintPriority;
import com.societyos.entity.enums.ComplaintStatus;
import com.societyos.service.ComplaintService;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/complaints")
@Tag(name = "Complaint Tickets & SLA", description = "Endpoints for complaint creation, vendor assignment, workflow transitions, SLA escalation, and ratings")
public class ComplaintController {

    private final ComplaintService complaintService;

    public ComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN')")
    @Operation(summary = "Raise a complaint ticket", description = "Creates a new ticket with automatic SLA calculation (EMERGENCY: 2h, HIGH: 4h, MEDIUM: 24h, LOW: 72h).")
    @ApiResponse(responseCode = "201", description = "Complaint created",
            content = @Content(schema = @Schema(implementation = ComplaintResponse.class)))
    @ApiResponse(responseCode = "403", description = "Resident does not occupy the specified flat",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ComplaintResponse> createComplaint(@Valid @RequestBody CreateComplaintRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(complaintService.createComplaint(request));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List all complaints", description = "Admin only. Paginated complaint directory with optional status, priority, category, and flat filters.")
    @ApiResponse(responseCode = "200", description = "Paginated complaints returned")
    public ResponseEntity<Page<ComplaintResponse>> getAllComplaints(
            @RequestParam(required = false) ComplaintStatus status,
            @RequestParam(required = false) ComplaintPriority priority,
            @RequestParam(required = false) ComplaintCategory category,
            @RequestParam(required = false) Long flatId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(complaintService.getAllComplaints(status, priority, category, flatId, pageable));
    }

    @GetMapping("/my-complaints")
    @PreAuthorize("hasRole('RESIDENT')")
    @Operation(summary = "Get current resident's complaints", description = "Returns paginated complaints submitted by the authenticated resident.")
    @ApiResponse(responseCode = "200", description = "Resident complaints returned")
    public ResponseEntity<Page<ComplaintResponse>> getMyComplaints(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(complaintService.getMyComplaints(pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT')")
    @Operation(summary = "Get complaint details", description = "Returns complaint details. Residents can only inspect complaints for their own flats.")
    @ApiResponse(responseCode = "200", description = "Complaint returned",
            content = @Content(schema = @Schema(implementation = ComplaintResponse.class)))
    @ApiResponse(responseCode = "404", description = "Complaint not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ComplaintResponse> getComplaintById(@PathVariable Long id) {
        return ResponseEntity.ok(complaintService.getComplaintById(id));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT')")
    @Operation(summary = "Get complaint status audit history", description = "Returns chronological audit log of every status transition for a ticket.")
    @ApiResponse(responseCode = "200", description = "Audit history returned")
    public ResponseEntity<List<ComplaintHistoryResponse>> getComplaintHistory(@PathVariable Long id) {
        return ResponseEntity.ok(complaintService.getComplaintHistory(id));
    }

    @PatchMapping("/{id}/assign")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Assign vendor to complaint", description = "Admin only. Assigns an active vendor and transitions status to ASSIGNED.")
    @ApiResponse(responseCode = "200", description = "Vendor assigned",
            content = @Content(schema = @Schema(implementation = ComplaintResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid status or inactive vendor",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ComplaintResponse> assignVendor(
            @PathVariable Long id,
            @Valid @RequestBody AssignComplaintRequest request) {
        return ResponseEntity.ok(complaintService.assignVendor(id, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT')")
    @Operation(summary = "Update complaint status", description = "Transitions complaint status following validated workflow rules and records audit entry.")
    @ApiResponse(responseCode = "200", description = "Status updated",
            content = @Content(schema = @Schema(implementation = ComplaintResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid workflow state transition",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ComplaintResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateComplaintStatusRequest request) {
        return ResponseEntity.ok(complaintService.updateStatus(id, request));
    }

    @PostMapping("/{id}/rate")
    @PreAuthorize("hasRole('RESIDENT')")
    @Operation(summary = "Rate complaint resolution", description = "Allows resident to submit a 1-5 rating once complaint is RESOLVED or CLOSED, updating vendor average rating.")
    @ApiResponse(responseCode = "200", description = "Rating recorded",
            content = @Content(schema = @Schema(implementation = ComplaintResponse.class)))
    @ApiResponse(responseCode = "400", description = "Complaint not yet resolved",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Complaint already rated",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<ComplaintResponse> rateResolution(
            @PathVariable Long id,
            @Valid @RequestBody RateComplaintRequest request) {
        return ResponseEntity.ok(complaintService.rateResolution(id, request));
    }

    @PostMapping("/escalate-breached")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Trigger SLA breach escalation", description = "Admin only. Manually triggers SLA breach check, escalating overdue active tickets and alerting admins.")
    @ApiResponse(responseCode = "200", description = "Escalation check completed")
    public ResponseEntity<Map<String, Integer>> triggerSlaEscalation() {
        int escalatedCount = complaintService.escalateBreachedSlas(LocalDateTime.now());
        return ResponseEntity.ok(Map.of("escalatedCount", escalatedCount));
    }
}
