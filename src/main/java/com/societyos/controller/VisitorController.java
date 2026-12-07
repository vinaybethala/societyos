package com.societyos.controller;

import com.societyos.dto.request.PreApproveVisitorRequest;
import com.societyos.dto.request.VerifyCheckInRequest;
import com.societyos.dto.request.VisitorDecisionRequest;
import com.societyos.dto.request.WalkInVisitorRequest;
import com.societyos.dto.response.ErrorResponse;
import com.societyos.dto.response.VisitorResponse;
import com.societyos.entity.enums.VisitorStatus;
import com.societyos.entity.enums.VisitorType;
import com.societyos.service.VisitorService;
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
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/visitors")
@Tag(name = "Visitor Gate Management", description = "Endpoints for visitor pre-approval passes, gate check-in/out, walk-in approvals, and visitor logs")
public class VisitorController {

    private final VisitorService visitorService;

    public VisitorController(VisitorService visitorService) {
        this.visitorService = visitorService;
    }

    @PostMapping("/pre-approve")
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN')")
    @Operation(summary = "Pre-approve a visitor", description = "Generates a one-time pass code valid for the requested time window.")
    @ApiResponse(responseCode = "201", description = "Visitor pre-approved",
            content = @Content(schema = @Schema(implementation = VisitorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Invalid time window",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<VisitorResponse> preApproveVisitor(@Valid @RequestBody PreApproveVisitorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(visitorService.preApproveVisitor(request));
    }

    @PostMapping("/verify-and-checkin")
    @PreAuthorize("hasAnyRole('SECURITY', 'ADMIN')")
    @Operation(summary = "Verify pass code and check in visitor", description = "Security/Admin only. Verifies pass code, flat match, single-use status, and validity window, then marks CHECKED_IN.")
    @ApiResponse(responseCode = "200", description = "Visitor checked in",
            content = @Content(schema = @Schema(implementation = VisitorResponse.class)))
    @ApiResponse(responseCode = "400", description = "Expired, already used, unapproved, or wrong-flat pass",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<VisitorResponse> verifyAndCheckIn(@Valid @RequestBody VerifyCheckInRequest request) {
        return ResponseEntity.ok(visitorService.verifyAndCheckIn(request));
    }

    @PatchMapping("/{id}/check-out")
    @PreAuthorize("hasAnyRole('SECURITY', 'ADMIN')")
    @Operation(summary = "Check out visitor", description = "Security/Admin only. Marks a CHECKED_IN visitor as CHECKED_OUT with timestamp.")
    @ApiResponse(responseCode = "200", description = "Visitor checked out",
            content = @Content(schema = @Schema(implementation = VisitorResponse.class)))
    public ResponseEntity<VisitorResponse> checkOutVisitor(@PathVariable Long id) {
        return ResponseEntity.ok(visitorService.checkOutVisitor(id));
    }

    @PostMapping("/walk-in")
    @PreAuthorize("hasAnyRole('SECURITY', 'ADMIN')")
    @Operation(summary = "Log walk-in visitor for approval", description = "Security/Admin only. Creates a PENDING_APPROVAL visitor request for a flat.")
    @ApiResponse(responseCode = "201", description = "Walk-in approval requested",
            content = @Content(schema = @Schema(implementation = VisitorResponse.class)))
    public ResponseEntity<VisitorResponse> requestWalkInApproval(@Valid @RequestBody WalkInVisitorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(visitorService.requestWalkInApproval(request));
    }

    @PatchMapping("/{id}/decision")
    @PreAuthorize("hasAnyRole('RESIDENT', 'ADMIN')")
    @Operation(summary = "Approve or reject walk-in visitor", description = "Resident approves (PRE_APPROVED) or rejects (REJECTED) a pending walk-in visitor for their flat.")
    @ApiResponse(responseCode = "200", description = "Decision recorded",
            content = @Content(schema = @Schema(implementation = VisitorResponse.class)))
    public ResponseEntity<VisitorResponse> decideWalkInVisitor(
            @PathVariable Long id,
            @Valid @RequestBody VisitorDecisionRequest request) {
        return ResponseEntity.ok(visitorService.decideWalkInVisitor(id, request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'SECURITY')")
    @Operation(summary = "Search visitor log", description = "Admin/Security only. Paginated visitor log with filters for flat, status, type, and date range.")
    @ApiResponse(responseCode = "200", description = "Paginated visitor log returned")
    public ResponseEntity<Page<VisitorResponse>> getVisitorLog(
            @RequestParam(required = false) Long flatId,
            @RequestParam(required = false) VisitorStatus status,
            @RequestParam(required = false) VisitorType visitorType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toTime,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(visitorService.getVisitorLog(flatId, status, visitorType, fromTime, toTime, pageable));
    }

    @GetMapping("/my-visitors")
    @PreAuthorize("hasRole('RESIDENT')")
    @Operation(summary = "Get current resident's visitors", description = "Returns paginated visitor passes and walk-in requests for the authenticated resident's flats.")
    @ApiResponse(responseCode = "200", description = "Resident visitors returned")
    public ResponseEntity<Page<VisitorResponse>> getMyVisitors(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(visitorService.getMyVisitors(pageable));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SECURITY', 'RESIDENT')")
    @Operation(summary = "Get visitor entry by ID", description = "Returns visitor entry details. Residents can only inspect visitors for their own flats.")
    @ApiResponse(responseCode = "200", description = "Visitor entry returned",
            content = @Content(schema = @Schema(implementation = VisitorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Visitor entry not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<VisitorResponse> getVisitorById(@PathVariable Long id) {
        return ResponseEntity.ok(visitorService.getVisitorById(id));
    }
}
