package com.societyos.service.impl;

import com.societyos.dto.request.UpsertMaintenancePlanRequest;
import com.societyos.dto.response.MaintenancePlanResponse;
import com.societyos.entity.MaintenancePlan;
import com.societyos.exception.ResourceNotFoundException;
import com.societyos.repository.MaintenancePlanRepository;
import com.societyos.service.MaintenancePlanService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MaintenancePlanServiceImpl implements MaintenancePlanService {

    private static final Logger log = LoggerFactory.getLogger(MaintenancePlanServiceImpl.class);

    private final MaintenancePlanRepository planRepository;

    public MaintenancePlanServiceImpl(MaintenancePlanRepository planRepository) {
        this.planRepository = planRepository;
    }

    @Override
    @Transactional
    public MaintenancePlanResponse upsertPlan(UpsertMaintenancePlanRequest request) {
        MaintenancePlan plan = planRepository.findByFlatType(request.flatType())
                .orElseGet(() -> MaintenancePlan.builder()
                        .flatType(request.flatType())
                        .build());

        plan.setMonthlyAmount(request.monthlyAmount());
        plan.setDueDayOfMonth(request.dueDayOfMonth());
        plan.setLateFeeAmount(request.lateFeeAmount());
        plan.setLateFeeGraceDays(request.lateFeeGraceDays());
        plan.setActive(request.active());

        MaintenancePlan savedPlan = planRepository.save(plan);
        log.info("Upserted maintenance plan id={} flatType={} amount={} active={}",
                savedPlan.getId(), savedPlan.getFlatType(), savedPlan.getMonthlyAmount(), savedPlan.isActive());

        return MaintenancePlanResponse.fromEntity(savedPlan);
    }

    @Override
    @Transactional(readOnly = true)
    public MaintenancePlanResponse getPlanById(Long id) {
        MaintenancePlan plan = planRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("MaintenancePlan", "id", id));
        return MaintenancePlanResponse.fromEntity(plan);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaintenancePlanResponse> getAllPlans(boolean activeOnly) {
        List<MaintenancePlan> plans = activeOnly ? planRepository.findByActiveTrue() : planRepository.findAll();
        return plans.stream()
                .map(MaintenancePlanResponse::fromEntity)
                .toList();
    }
}
