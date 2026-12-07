package com.societyos.service;

import com.societyos.dto.request.AssignComplaintRequest;
import com.societyos.dto.request.CreateComplaintRequest;
import com.societyos.dto.request.RateComplaintRequest;
import com.societyos.dto.request.UpdateComplaintStatusRequest;
import com.societyos.dto.response.ComplaintResponse;
import com.societyos.entity.*;
import com.societyos.entity.enums.*;
import com.societyos.exception.BadRequestException;
import com.societyos.exception.ConflictException;
import com.societyos.repository.*;
import com.societyos.security.UserPrincipal;
import com.societyos.service.impl.ComplaintServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ComplaintServiceTest {

    @Mock
    private ComplaintRepository complaintRepository;

    @Mock
    private ComplaintHistoryRepository historyRepository;

    @Mock
    private FlatRepository flatRepository;

    @Mock
    private ResidentRepository residentRepository;

    @Mock
    private VendorRepository vendorRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private ComplaintServiceImpl complaintService;

    private Flat flat101;
    private User residentUser;
    private User adminUser;
    private Resident activeResident;
    private Vendor activeVendor;
    private Complaint openComplaint;

    @BeforeEach
    void setUp() {
        Block block = new Block("Tower A", "Main", 10);
        block.setId(1L);

        flat101 = new Flat(block, "A-101", 1, FlatType.TWO_BHK, FlatStatus.OCCUPIED);
        flat101.setId(10L);

        residentUser = new User();
        residentUser.setId(100L);
        residentUser.setUsername("res_user");
        residentUser.setFullName("Resident User");
        residentUser.setEmail("res@societyos.com");

        adminUser = new User();
        adminUser.setId(1L);
        adminUser.setUsername("admin");
        adminUser.setFullName("Admin User");
        adminUser.setEmail("admin@societyos.com");

        activeResident = new Resident(residentUser, flat101, ResidentType.OWNER,
                LocalDate.of(2026, 1, 1), null, true, ResidentStatus.ACTIVE);
        activeResident.setId(50L);

        activeVendor = new Vendor("Ramesh Plumbing", VendorServiceType.PLUMBER,
                "+919999900000", "ramesh@vendor.com", VendorStatus.ACTIVE, BigDecimal.ZERO, 0);
        activeVendor.setId(20L);

        openComplaint = Complaint.builder()
                .flat(flat101)
                .createdBy(residentUser)
                .category(ComplaintCategory.PLUMBING)
                .priority(ComplaintPriority.HIGH)
                .title("Water leak in kitchen")
                .description("Pipe is leaking heavily under the kitchen sink.")
                .status(ComplaintStatus.OPEN)
                .slaDueAt(LocalDateTime.now().plusHours(4))
                .slaBreached(false)
                .build();
        openComplaint.setId(300L);

        authenticateAs(100L, "res_user", "ROLE_RESIDENT");
    }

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
    @DisplayName("Should calculate SLA due time based on priority (HIGH = 4h) and record initial history")
    void shouldCreateComplaintWithCorrectSla() {
        CreateComplaintRequest request = new CreateComplaintRequest(
                10L, ComplaintCategory.PLUMBING, ComplaintPriority.HIGH,
                "Burst pipe in bathroom", "Water is leaking continuously from main pipe.");

        when(flatRepository.findById(10L)).thenReturn(Optional.of(flat101));
        when(residentRepository.findByFlatIdAndStatus(10L, ResidentStatus.ACTIVE))
                .thenReturn(List.of(activeResident));
        when(userRepository.getReferenceById(100L)).thenReturn(residentUser);
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> {
            Complaint c = inv.getArgument(0);
            c.setId(301L);
            return c;
        });

        LocalDateTime before = LocalDateTime.now();
        ComplaintResponse response = complaintService.createComplaint(request);
        LocalDateTime after = LocalDateTime.now();

        assertThat(response.status()).isEqualTo(ComplaintStatus.OPEN);
        assertThat(response.slaBreached()).isFalse();
        long hoursToDue = Duration.between(before, response.slaDueAt()).toMinutes();
        assertThat(hoursToDue).isBetween(239L, Duration.between(before, after.plusHours(4)).toMinutes() + 1);

        ArgumentCaptor<ComplaintHistory> historyCaptor = ArgumentCaptor.forClass(ComplaintHistory.class);
        verify(historyRepository, times(1)).save(historyCaptor.capture());
        assertThat(historyCaptor.getValue().getFromStatus()).isNull();
        assertThat(historyCaptor.getValue().getToStatus()).isEqualTo(ComplaintStatus.OPEN);
    }

    @Test
    @DisplayName("Should reject complaint creation when resident does not occupy the flat")
    void shouldDenyComplaintForNonResidentFlat() {
        CreateComplaintRequest request = new CreateComplaintRequest(
                10L, ComplaintCategory.PLUMBING, ComplaintPriority.LOW,
                "Some issue", "Detailed description of the issue.");

        when(flatRepository.findById(10L)).thenReturn(Optional.of(flat101));
        when(residentRepository.findByFlatIdAndStatus(10L, ResidentStatus.ACTIVE)).thenReturn(List.of());

        assertThatThrownBy(() -> complaintService.createComplaint(request))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Should reject assigning an INACTIVE vendor")
    void shouldRejectInactiveVendorAssignment() {
        authenticateAs(1L, "admin", "ROLE_ADMIN");
        activeVendor.setStatus(VendorStatus.INACTIVE);

        when(complaintRepository.findWithDetailsById(300L)).thenReturn(Optional.of(openComplaint));
        when(vendorRepository.findById(20L)).thenReturn(Optional.of(activeVendor));

        assertThatThrownBy(() -> complaintService.assignVendor(300L, new AssignComplaintRequest(20L, "Assign")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("inactive vendor");
    }

    @Test
    @DisplayName("Should validate complaint state transitions and reject invalid jumps like OPEN -> CLOSED")
    void shouldValidateStateTransitions() {
        authenticateAs(1L, "admin", "ROLE_ADMIN");
        when(complaintRepository.findWithDetailsById(300L)).thenReturn(Optional.of(openComplaint));

        assertThatThrownBy(() -> complaintService.updateStatus(
                300L, new UpdateComplaintStatusRequest(ComplaintStatus.CLOSED, "Skipping steps")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Invalid complaint status transition from OPEN to CLOSED");

        // Valid transition: OPEN -> IN_PROGRESS
        when(userRepository.getReferenceById(1L)).thenReturn(adminUser);
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> inv.getArgument(0));

        ComplaintResponse updated = complaintService.updateStatus(
                300L, new UpdateComplaintStatusRequest(ComplaintStatus.IN_PROGRESS, "Started work"));
        assertThat(updated.status()).isEqualTo(ComplaintStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("Should deny resident from resolving complaint directly while allowing RESOLVED -> CLOSED")
    void shouldEnforceResidentTransitionPermissions() {
        when(complaintRepository.findWithDetailsById(300L)).thenReturn(Optional.of(openComplaint));

        assertThatThrownBy(() -> complaintService.updateStatus(
                300L, new UpdateComplaintStatusRequest(ComplaintStatus.IN_PROGRESS, "Trying admin action")))
                .isInstanceOf(AccessDeniedException.class);

        openComplaint.setStatus(ComplaintStatus.RESOLVED);
        when(userRepository.getReferenceById(100L)).thenReturn(residentUser);
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> inv.getArgument(0));

        ComplaintResponse closed = complaintService.updateStatus(
                300L, new UpdateComplaintStatusRequest(ComplaintStatus.CLOSED, "Satisfied with fix"));
        assertThat(closed.status()).isEqualTo(ComplaintStatus.CLOSED);
        assertThat(closed.closedAt()).isNotNull();
    }

    @Test
    @DisplayName("Should update vendor average rating on resolution rating and reject duplicate rating")
    void shouldRateResolvedComplaintAndUpdateVendorAverage() {
        openComplaint.setStatus(ComplaintStatus.RESOLVED);
        openComplaint.setAssignedVendor(activeVendor);

        when(complaintRepository.findWithDetailsById(300L)).thenReturn(Optional.of(openComplaint));
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> inv.getArgument(0));
        when(complaintRepository.calculateAverageRatingForVendor(20L)).thenReturn(4.5);

        ComplaintResponse rated = complaintService.rateResolution(300L, new RateComplaintRequest(5, "Great service"));

        assertThat(rated.residentRating()).isEqualTo(5);
        assertThat(activeVendor.getAverageRating()).isEqualByComparingTo("4.50");
        verify(vendorRepository, times(1)).save(activeVendor);

        // Second rating attempt must fail with ConflictException
        assertThatThrownBy(() -> complaintService.rateResolution(300L, new RateComplaintRequest(4, "Again")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already been rated");
    }

    @Test
    @DisplayName("Should escalate SLA-breached active complaints, record history, and notify admins")
    void shouldEscalateBreachedSlasAndNotifyAdmins() {
        openComplaint.setSlaDueAt(LocalDateTime.now().minusMinutes(30));

        when(complaintRepository.findByStatusInAndSlaBreachedFalseAndSlaDueAtBefore(any(), any()))
                .thenReturn(List.of(openComplaint));
        when(userRepository.findByRoles_Name(RoleType.ROLE_ADMIN)).thenReturn(List.of(adminUser));
        when(complaintRepository.save(any(Complaint.class))).thenAnswer(inv -> inv.getArgument(0));

        int count = complaintService.escalateBreachedSlas(LocalDateTime.now());

        assertThat(count).isEqualTo(1);
        assertThat(openComplaint.isSlaBreached()).isTrue();
        assertThat(openComplaint.getStatus()).isEqualTo(ComplaintStatus.ESCALATED);

        verify(historyRepository, times(1)).save(any(ComplaintHistory.class));
        verify(notificationService, times(1)).sendSlaBreachAlert(List.of(openComplaint));
    }
}
