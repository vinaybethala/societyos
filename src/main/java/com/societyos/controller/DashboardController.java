package com.societyos.controller;

import com.societyos.dto.response.AdminDashboardResponse;
import com.societyos.dto.response.ErrorResponse;
import com.societyos.dto.response.ResidentDashboardResponse;
import com.societyos.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboards", description = "Role-specific read-only dashboard summary endpoints")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Get Admin dashboard metrics", description = "Admin only. Returns pending complaints, SLA breaches, monthly collection summary, open visitors, and occupancy.")
    @ApiResponse(responseCode = "200", description = "Admin dashboard metrics returned",
            content = @Content(schema = @Schema(implementation = AdminDashboardResponse.class)))
    @ApiResponse(responseCode = "403", description = "Forbidden for non-admin users",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public ResponseEntity<AdminDashboardResponse> getAdminDashboard() {
        return ResponseEntity.ok(dashboardService.getAdminDashboard());
    }

    @GetMapping("/resident")
    @PreAuthorize("hasRole('RESIDENT')")
    @Operation(summary = "Get Resident dashboard metrics", description = "Resident only. Returns my dues, unpaid/overdue invoice counts, open complaints, and pending visitor approvals.")
    @ApiResponse(responseCode = "200", description = "Resident dashboard metrics returned",
            content = @Content(schema = @Schema(implementation = ResidentDashboardResponse.class)))
    public ResponseEntity<ResidentDashboardResponse> getResidentDashboard() {
        return ResponseEntity.ok(dashboardService.getResidentDashboard());
    }
}
