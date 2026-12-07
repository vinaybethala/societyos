package com.societyos.service;

import com.societyos.dto.response.AdminDashboardResponse;
import com.societyos.dto.response.ResidentDashboardResponse;

public interface DashboardService {
    AdminDashboardResponse getAdminDashboard();
    ResidentDashboardResponse getResidentDashboard();
}
