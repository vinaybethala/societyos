package com.societyos.controller;

import com.societyos.dto.request.UpsertMaintenancePlanRequest;
import com.societyos.dto.response.ErrorResponse;
import com.societyos.dto.response.MaintenancePlanResponse;
import com.societyos.service.MaintenancePlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/billing-plans")
@Tag(name = "Maintenance Billing Plans", description = "Endpoints for configuring monthly maintenance tariff per flat type")
public class MaintenancePlanController {

    private final MaintenancePlanService planService;

    public MaintenancePlanController(MaintenancePlanService planService) {
        this.planService = planService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create or update maintenance plan", description = "Admin only. Defines or updates billing tariff, due day, and late fee rules for a flat type.")
    @ApiResponse(responseCode = "200", description = "Plan saved",
            content = @Content(schema = @Schema(implementation = MaintenancePlanResponse.class)))
    @ApiResponse(responseCode = "400", description = "Validation error",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<MaintenancePlanResponse> upsertPlan(@Valid @RequestBody UpsertMaintenancePlanRequest request) {
        return ResponseEntity.ok(planService.upsertPlan(request));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT')")
    @Operation(summary = "List maintenance plans", description = "Returns configured maintenance plans (defaults to active plans only).")
    @ApiResponse(responseCode = "200", description = "Plans returned")
    public ResponseEntity<List<MaintenancePlanResponse>> getAllPlans(
            @RequestParam(defaultValue = "true") boolean activeOnly) {
        return ResponseEntity.ok(planService.getAllPlans(activeOnly));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'RESIDENT')")
    @Operation(summary = "Get maintenance plan by ID", description = "Returns details for a specific billing plan.")
    @ApiResponse(responseCode = "200", description = "Plan found",
            content = @Content(schema = @Schema(implementation = MaintenancePlanResponse.class)))
    @ApiResponse(responseCode = "404", description = "Plan not found",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<MaintenancePlanResponse> getPlanById(@PathVariable Long id) {
        return ResponseEntity.ok(planService.getPlanById(id));
    }
}
