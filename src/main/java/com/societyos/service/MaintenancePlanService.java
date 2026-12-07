package com.societyos.service;

import com.societyos.dto.request.UpsertMaintenancePlanRequest;
import com.societyos.dto.response.MaintenancePlanResponse;

import java.util.List;

public interface MaintenancePlanService {
    MaintenancePlanResponse upsertPlan(UpsertMaintenancePlanRequest request);
    MaintenancePlanResponse getPlanById(Long id);
    List<MaintenancePlanResponse> getAllPlans(boolean activeOnly);
}
