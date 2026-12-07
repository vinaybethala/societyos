package com.societyos.service;

import com.societyos.dto.response.AdminDashboardResponse;
import com.societyos.dto.response.MonthlyCollectionReportResponse;
import com.societyos.dto.response.ResidentDashboardResponse;
import com.societyos.entity.Block;
import com.societyos.entity.Flat;
import com.societyos.entity.Invoice;
import com.societyos.entity.Resident;
import com.societyos.entity.User;
import com.societyos.entity.enums.*;
import com.societyos.repository.*;
import com.societyos.security.UserPrincipal;
import com.societyos.service.impl.DashboardServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private VisitorRepository visitorRepository;

    @Mock
    private FlatRepository flatRepository;

    @Mock
    private ResidentRepository residentRepository;

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private BillingService billingService;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(Long id, String username, String role) {
        UserPrincipal principal = UserPrincipal.builder()
                .id(id)
                .username(username)
                .email(username + "@societyos.com")
                .authorities(Set.of(new SimpleGrantedAuthority(role)))
                .enabled(true)
                .build();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @Test
    @DisplayName("Should aggregate Admin dashboard metrics")
    void shouldReturnAdminDashboardMetrics() {
        String currentMonth = YearMonth.now().toString();
        when(complaintRepository.countByStatusIn(any())).thenReturn(7L);
        when(complaintRepository.countBySlaBreachedTrue()).thenReturn(2L);
        when(billingService.getMonthlyCollectionReport(currentMonth)).thenReturn(
                new MonthlyCollectionReportResponse(
                        currentMonth, 10, 6, 3, 1,
                        new BigDecimal("35000.00"), new BigDecimal("21000.00"),
                        new BigDecimal("10500.00"), new BigDecimal("3750.00")
                )
        );
        when(visitorRepository.countByStatusIn(any())).thenReturn(4L);
        when(flatRepository.countByStatus(FlatStatus.OCCUPIED)).thenReturn(18L);
        when(flatRepository.countByStatus(FlatStatus.VACANT)).thenReturn(2L);

        AdminDashboardResponse response = dashboardService.getAdminDashboard();

        assertThat(response.pendingComplaints()).isEqualTo(7L);
        assertThat(response.slaBreachedComplaints()).isEqualTo(2L);
        assertThat(response.currentMonthBilledAmount()).isEqualByComparingTo("35000.00");
        assertThat(response.currentMonthCollectedAmount()).isEqualByComparingTo("21000.00");
        assertThat(response.currentMonthPendingAmount()).isEqualByComparingTo("14250.00");
        assertThat(response.openVisitors()).isEqualTo(4L);
        assertThat(response.occupiedFlats()).isEqualTo(18L);
        assertThat(response.vacantFlats()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should aggregate Resident dashboard metrics for active flat(s)")
    void shouldReturnResidentDashboardMetrics() {
        authenticateAs(100L, "res_user", "ROLE_RESIDENT");

        Block block = new Block("Tower A", "Desc", 5);
        Flat flat = new Flat(block, "A-101", 1, FlatType.TWO_BHK, FlatStatus.OCCUPIED);
        flat.setId(10L);
        User user = new User();
        user.setId(100L);

        Resident res = new Resident(user, flat, ResidentType.OWNER, LocalDate.now(), null, true, ResidentStatus.ACTIVE);

        Invoice pending = Invoice.builder()
                .flat(flat)
                .totalAmount(new BigDecimal("3500.00"))
                .paidAmount(BigDecimal.ZERO)
                .status(InvoiceStatus.PENDING)
                .build();
        Invoice overdue = Invoice.builder()
                .flat(flat)
                .totalAmount(new BigDecimal("3750.00"))
                .paidAmount(new BigDecimal("1000.00"))
                .status(InvoiceStatus.OVERDUE)
                .build();

        when(residentRepository.findByUserIdAndStatus(100L, ResidentStatus.ACTIVE)).thenReturn(List.of(res));
        when(complaintRepository.countByCreatedByIdAndStatusIn(eq(100L), any())).thenReturn(2L);
        when(invoiceRepository.findByStatusInAndFlatIdIn(any(), eq(List.of(10L))))
                .thenReturn(List.of(pending, overdue));
        when(visitorRepository.countByStatusInAndFlatIdIn(any(), eq(List.of(10L)))).thenReturn(1L);

        ResidentDashboardResponse response = dashboardService.getResidentDashboard();

        assertThat(response.activeFlatsCount()).isEqualTo(1L);
        assertThat(response.totalDueAmount()).isEqualByComparingTo("6250.00");
        assertThat(response.unpaidInvoicesCount()).isEqualTo(2L);
        assertThat(response.overdueInvoicesCount()).isEqualTo(1L);
        assertThat(response.myOpenComplaintsCount()).isEqualTo(2L);
        assertThat(response.pendingVisitorApprovalsCount()).isEqualTo(1L);
    }

    @Test
    @DisplayName("Should return zero dues when resident has no active flat assignments")
    void shouldReturnZeroDuesWhenNoFlatsAssigned() {
        authenticateAs(101L, "no_flat_res", "ROLE_RESIDENT");

        when(residentRepository.findByUserIdAndStatus(101L, ResidentStatus.ACTIVE)).thenReturn(List.of());
        when(complaintRepository.countByCreatedByIdAndStatusIn(eq(101L), any())).thenReturn(0L);

        ResidentDashboardResponse response = dashboardService.getResidentDashboard();

        assertThat(response.activeFlatsCount()).isEqualTo(0L);
        assertThat(response.totalDueAmount()).isEqualByComparingTo("0");
    }
}
