package com.societyos.service;

import com.societyos.dto.request.UpsertMaintenancePlanRequest;
import com.societyos.dto.response.MaintenancePlanResponse;
import com.societyos.entity.MaintenancePlan;
import com.societyos.entity.enums.FlatType;
import com.societyos.exception.ResourceNotFoundException;
import com.societyos.repository.MaintenancePlanRepository;
import com.societyos.service.impl.MaintenancePlanServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MaintenancePlanServiceTest {

    @Mock
    private MaintenancePlanRepository planRepository;

    @InjectMocks
    private MaintenancePlanServiceImpl planService;

    private MaintenancePlan twoBhkPlan;

    @BeforeEach
    void setUp() {
        twoBhkPlan = MaintenancePlan.builder()
                .flatType(FlatType.TWO_BHK)
                .monthlyAmount(new BigDecimal("3500.00"))
                .dueDayOfMonth(5)
                .lateFeeAmount(new BigDecimal("250.00"))
                .lateFeeGraceDays(5)
                .active(true)
                .build();
        twoBhkPlan.setId(1L);
    }

    @Test
    @DisplayName("Should create a new maintenance plan when none exists for flat type")
    void shouldCreateNewPlan() {
        UpsertMaintenancePlanRequest request = new UpsertMaintenancePlanRequest(
                FlatType.TWO_BHK, new BigDecimal("3500.00"), 5, new BigDecimal("250.00"), 5, true);

        when(planRepository.findByFlatType(FlatType.TWO_BHK)).thenReturn(Optional.empty());
        when(planRepository.save(any(MaintenancePlan.class))).thenReturn(twoBhkPlan);

        MaintenancePlanResponse response = planService.upsertPlan(request);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.flatType()).isEqualTo(FlatType.TWO_BHK);
        assertThat(response.monthlyAmount()).isEqualByComparingTo("3500.00");
        verify(planRepository, times(1)).save(any(MaintenancePlan.class));
    }

    @Test
    @DisplayName("Should update existing maintenance plan when flat type already exists")
    void shouldUpdateExistingPlan() {
        UpsertMaintenancePlanRequest request = new UpsertMaintenancePlanRequest(
                FlatType.TWO_BHK, new BigDecimal("4000.00"), 10, new BigDecimal("300.00"), 3, true);

        when(planRepository.findByFlatType(FlatType.TWO_BHK)).thenReturn(Optional.of(twoBhkPlan));
        when(planRepository.save(any(MaintenancePlan.class))).thenAnswer(inv -> inv.getArgument(0));

        MaintenancePlanResponse response = planService.upsertPlan(request);

        assertThat(response.monthlyAmount()).isEqualByComparingTo("4000.00");
        assertThat(response.dueDayOfMonth()).isEqualTo(10);
        assertThat(response.lateFeeAmount()).isEqualByComparingTo("300.00");
        assertThat(response.lateFeeGraceDays()).isEqualTo(3);
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when plan ID does not exist")
    void shouldThrowWhenPlanNotFound() {
        when(planRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> planService.getPlanById(99L))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Should return active plans when activeOnly=true")
    void shouldReturnActivePlansOnly() {
        when(planRepository.findByActiveTrue()).thenReturn(List.of(twoBhkPlan));

        List<MaintenancePlanResponse> plans = planService.getAllPlans(true);

        assertThat(plans).hasSize(1);
        verify(planRepository, times(1)).findByActiveTrue();
        verify(planRepository, never()).findAll();
    }
}
