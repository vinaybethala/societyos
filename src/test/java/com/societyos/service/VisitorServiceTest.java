package com.societyos.service;

import com.societyos.dto.request.PreApproveVisitorRequest;
import com.societyos.dto.request.VerifyCheckInRequest;
import com.societyos.dto.request.VisitorDecisionRequest;
import com.societyos.dto.request.WalkInVisitorRequest;
import com.societyos.dto.response.VisitorResponse;
import com.societyos.entity.*;
import com.societyos.entity.enums.*;
import com.societyos.exception.BadRequestException;
import com.societyos.repository.FlatRepository;
import com.societyos.repository.ResidentRepository;
import com.societyos.repository.UserRepository;
import com.societyos.repository.VisitorRepository;
import com.societyos.security.UserPrincipal;
import com.societyos.service.impl.VisitorServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VisitorServiceTest {

    @Mock
    private VisitorRepository visitorRepository;

    @Mock
    private FlatRepository flatRepository;

    @Mock
    private ResidentRepository residentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private VisitorServiceImpl visitorService;

    private Flat flat101;
    private User residentUser;
    private User securityUser;
    private Resident activeResident;
    private Visitor preApprovedVisitor;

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

        securityUser = new User();
        securityUser.setId(200L);
        securityUser.setUsername("sec_guard");
        securityUser.setFullName("Gate Guard");

        activeResident = new Resident(residentUser, flat101, ResidentType.OWNER,
                LocalDate.of(2026, 1, 1), null, true, ResidentStatus.ACTIVE);
        activeResident.setId(50L);

        preApprovedVisitor = Visitor.builder()
                .flat(flat101)
                .approvedBy(residentUser)
                .visitorName("Amit Guest")
                .visitorPhone("+919811122233")
                .visitorType(VisitorType.GUEST)
                .passCode("VIS-ABC123")
                .validFrom(LocalDateTime.now().minusMinutes(10))
                .validTo(LocalDateTime.now().plusHours(4))
                .status(VisitorStatus.PRE_APPROVED)
                .build();
        preApprovedVisitor.setId(300L);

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
    @DisplayName("Should pre-approve visitor with unique passCode and PRE_APPROVED status")
    void shouldPreApproveVisitor() {
        PreApproveVisitorRequest request = new PreApproveVisitorRequest(
                10L, "Amit Guest", "+919811122233", VisitorType.GUEST,
                LocalDateTime.now(), LocalDateTime.now().plusHours(4), "Dinner");

        when(flatRepository.findById(10L)).thenReturn(Optional.of(flat101));
        when(residentRepository.findByFlatIdAndStatus(10L, ResidentStatus.ACTIVE))
                .thenReturn(List.of(activeResident));
        when(userRepository.getReferenceById(100L)).thenReturn(residentUser);
        when(visitorRepository.existsByPassCode(anyString())).thenReturn(false);
        when(visitorRepository.save(any(Visitor.class))).thenAnswer(inv -> {
            Visitor v = inv.getArgument(0);
            v.setId(301L);
            return v;
        });

        VisitorResponse response = visitorService.preApproveVisitor(request);

        assertThat(response.status()).isEqualTo(VisitorStatus.PRE_APPROVED);
        assertThat(response.passCode()).startsWith("VIS-");
        assertThat(response.flatId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("Should deny pre-approval when resident does not occupy the flat")
    void shouldDenyPreApprovalForNonResidentFlat() {
        PreApproveVisitorRequest request = new PreApproveVisitorRequest(
                10L, "Amit Guest", "+919811122233", VisitorType.GUEST,
                LocalDateTime.now(), LocalDateTime.now().plusHours(4), null);

        when(flatRepository.findById(10L)).thenReturn(Optional.of(flat101));
        when(residentRepository.findByFlatIdAndStatus(10L, ResidentStatus.ACTIVE)).thenReturn(List.of());

        assertThatThrownBy(() -> visitorService.preApproveVisitor(request))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Should verify valid pass and check in visitor")
    void shouldVerifyAndCheckInSuccessfully() {
        authenticateAs(200L, "sec_guard", "ROLE_SECURITY");
        when(visitorRepository.findByPassCode("VIS-ABC123")).thenReturn(Optional.of(preApprovedVisitor));
        when(userRepository.getReferenceById(200L)).thenReturn(securityUser);
        when(visitorRepository.save(any(Visitor.class))).thenAnswer(inv -> inv.getArgument(0));

        VisitorResponse response = visitorService.verifyAndCheckIn(
                new VerifyCheckInRequest("vis-abc123", 10L, "Checked ID"));

        assertThat(response.status()).isEqualTo(VisitorStatus.CHECKED_IN);
        assertThat(response.checkInTime()).isNotNull();
        assertThat(response.securityGuardId()).isEqualTo(200L);
    }

    @Test
    @DisplayName("Should reject wrong-flat pass code")
    void shouldRejectWrongFlatPass() {
        authenticateAs(200L, "sec_guard", "ROLE_SECURITY");
        when(visitorRepository.findByPassCode("VIS-ABC123")).thenReturn(Optional.of(preApprovedVisitor));

        assertThatThrownBy(() -> visitorService.verifyAndCheckIn(
                new VerifyCheckInRequest("VIS-ABC123", 999L, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not valid for the specified flat");
    }

    @Test
    @DisplayName("Should reject expired pass code")
    void shouldRejectExpiredPass() {
        authenticateAs(200L, "sec_guard", "ROLE_SECURITY");
        preApprovedVisitor.setValidFrom(LocalDateTime.now().minusHours(5));
        preApprovedVisitor.setValidTo(LocalDateTime.now().minusHours(1));

        when(visitorRepository.findByPassCode("VIS-ABC123")).thenReturn(Optional.of(preApprovedVisitor));

        assertThatThrownBy(() -> visitorService.verifyAndCheckIn(
                new VerifyCheckInRequest("VIS-ABC123", 10L, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("expired");
    }

    @Test
    @DisplayName("Should reject already-used pass code")
    void shouldRejectUsedPass() {
        authenticateAs(200L, "sec_guard", "ROLE_SECURITY");
        preApprovedVisitor.setStatus(VisitorStatus.CHECKED_IN);

        when(visitorRepository.findByPassCode("VIS-ABC123")).thenReturn(Optional.of(preApprovedVisitor));

        assertThatThrownBy(() -> visitorService.verifyAndCheckIn(
                new VerifyCheckInRequest("VIS-ABC123", 10L, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    @DisplayName("Should reject check-out for visitor not in CHECKED_IN state")
    void shouldRejectCheckOutIfNotCheckedIn() {
        authenticateAs(200L, "sec_guard", "ROLE_SECURITY");
        when(visitorRepository.findWithDetailsById(300L)).thenReturn(Optional.of(preApprovedVisitor));

        assertThatThrownBy(() -> visitorService.checkOutVisitor(300L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only CHECKED_IN");
    }

    @Test
    @DisplayName("Should process walk-in visitor request and resident approval/rejection")
    void shouldHandleWalkInRequestAndDecision() {
        authenticateAs(200L, "sec_guard", "ROLE_SECURITY");
        when(flatRepository.findById(10L)).thenReturn(Optional.of(flat101));
        when(residentRepository.existsByFlatIdAndStatus(10L, ResidentStatus.ACTIVE)).thenReturn(true);
        when(userRepository.getReferenceById(200L)).thenReturn(securityUser);
        when(visitorRepository.existsByPassCode(anyString())).thenReturn(false);
        when(visitorRepository.save(any(Visitor.class))).thenAnswer(inv -> {
            Visitor v = inv.getArgument(0);
            v.setId(400L);
            return v;
        });

        VisitorResponse walkIn = visitorService.requestWalkInApproval(new WalkInVisitorRequest(
                10L, "Delivery Boy", "+919800011122", VisitorType.DELIVERY, "Parcel"));

        assertThat(walkIn.status()).isEqualTo(VisitorStatus.PENDING_APPROVAL);
        assertThat(walkIn.passCode()).startsWith("WLK-");

        // Now resident approves the walk-in
        authenticateAs(100L, "res_user", "ROLE_RESIDENT");
        Visitor pendingWalkIn = Visitor.builder()
                .flat(flat101)
                .visitorName("Delivery Boy")
                .visitorPhone("+919800011122")
                .visitorType(VisitorType.DELIVERY)
                .passCode(walkIn.passCode())
                .validFrom(LocalDateTime.now())
                .validTo(LocalDateTime.now().plusHours(4))
                .status(VisitorStatus.PENDING_APPROVAL)
                .securityGuard(securityUser)
                .build();
        pendingWalkIn.setId(400L);

        when(visitorRepository.findWithDetailsById(400L)).thenReturn(Optional.of(pendingWalkIn));
        when(residentRepository.findByFlatIdAndStatus(10L, ResidentStatus.ACTIVE))
                .thenReturn(List.of(activeResident));
        when(userRepository.getReferenceById(100L)).thenReturn(residentUser);

        VisitorResponse approved = visitorService.decideWalkInVisitor(
                400L, new VisitorDecisionRequest(true, 2, "Leave at door"));

        assertThat(approved.status()).isEqualTo(VisitorStatus.PRE_APPROVED);
        assertThat(approved.approvedByUserId()).isEqualTo(100L);
    }
}
