package com.societyos.service;

import com.societyos.dto.request.PayInvoiceRequest;
import com.societyos.dto.response.*;
import com.societyos.entity.*;
import com.societyos.entity.enums.*;
import com.societyos.exception.BadRequestException;
import com.societyos.exception.ConflictException;
import com.societyos.repository.*;
import com.societyos.security.UserPrincipal;
import com.societyos.service.impl.BillingServiceImpl;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BillingServiceTest {

    @Mock
    private InvoiceRepository invoiceRepository;

    @Mock
    private MaintenancePlanRepository planRepository;

    @Mock
    private FlatRepository flatRepository;

    @Mock
    private ResidentRepository residentRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private BillingServiceImpl billingService;

    private Block blockA;
    private Flat flat101;
    private Flat flat102;
    private MaintenancePlan twoBhkPlan;
    private User residentUser;
    private Resident resident;
    private Invoice pendingInvoice;

    @BeforeEach
    void setUp() {
        blockA = new Block("Tower A", "Main", 10);
        blockA.setId(1L);

        flat101 = new Flat(blockA, "A-101", 1, FlatType.TWO_BHK, FlatStatus.OCCUPIED);
        flat101.setId(10L);

        flat102 = new Flat(blockA, "A-102", 1, FlatType.THREE_BHK, FlatStatus.VACANT);
        flat102.setId(11L);

        twoBhkPlan = MaintenancePlan.builder()
                .flatType(FlatType.TWO_BHK)
                .monthlyAmount(new BigDecimal("3500.00"))
                .dueDayOfMonth(5)
                .lateFeeAmount(new BigDecimal("250.00"))
                .lateFeeGraceDays(5)
                .active(true)
                .build();
        twoBhkPlan.setId(1L);

        residentUser = new User();
        residentUser.setId(100L);
        residentUser.setUsername("john_resident");
        residentUser.setEmail("john@societyos.com");
        residentUser.setFullName("John Resident");

        resident = new Resident(residentUser, flat101, ResidentType.OWNER,
                LocalDate.of(2026, 1, 1), null, true, ResidentStatus.ACTIVE);
        resident.setId(50L);

        pendingInvoice = Invoice.builder()
                .flat(flat101)
                .maintenancePlan(twoBhkPlan)
                .invoiceNumber("INV-202612-00010")
                .billingMonth("2026-12")
                .baseAmount(new BigDecimal("3500.00"))
                .lateFee(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("3500.00"))
                .paidAmount(BigDecimal.ZERO)
                .status(InvoiceStatus.PENDING)
                .dueDate(LocalDate.of(2026, 12, 5))
                .lateFeeApplied(false)
                .build();
        pendingInvoice.setId(200L);

        setAuthenticatedUser(100L, "john_resident", "ROLE_RESIDENT");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void setAuthenticatedUser(Long id, String username, String role) {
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
    @DisplayName("Should generate invoices idempotently: skip already billed flats and flats without active plan")
    void shouldGenerateMonthlyInvoicesIdempotently() {
        when(planRepository.findByActiveTrue()).thenReturn(List.of(twoBhkPlan));
        when(flatRepository.findAll()).thenReturn(List.of(flat101, flat102));

        // First run: flat101 has not been billed yet; flat102 has no THREE_BHK plan
        when(invoiceRepository.existsByFlatIdAndBillingMonth(10L, "2026-12")).thenReturn(false);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        BillingGenerationSummaryResponse firstRun = billingService.generateMonthlyInvoices(YearMonth.of(2026, 12));

        assertThat(firstRun.billingMonth()).isEqualTo("2026-12");
        assertThat(firstRun.totalFlatsEvaluated()).isEqualTo(2);
        assertThat(firstRun.invoicesCreated()).isEqualTo(1);
        assertThat(firstRun.skippedAlreadyBilled()).isEqualTo(0);
        assertThat(firstRun.skippedNoActivePlan()).isEqualTo(1);
        verify(invoiceRepository, times(1)).save(any(Invoice.class));

        // Second run in the same month: flat101 already exists -> must NOT create a duplicate
        when(invoiceRepository.existsByFlatIdAndBillingMonth(10L, "2026-12")).thenReturn(true);

        BillingGenerationSummaryResponse secondRun = billingService.generateMonthlyInvoices(YearMonth.of(2026, 12));

        assertThat(secondRun.invoicesCreated()).isEqualTo(0);
        assertThat(secondRun.skippedAlreadyBilled()).isEqualTo(1);
        assertThat(secondRun.skippedNoActivePlan()).isEqualTo(1);
        verify(invoiceRepository, times(1)).save(any(Invoice.class));
    }

    @Test
    @DisplayName("Should process full payment inside transaction and mark invoice as PAID")
    void shouldPayInvoiceInFull() {
        PayInvoiceRequest request = new PayInvoiceRequest(new BigDecimal("3500.00"), "MOCK_UPI");

        when(paymentRepository.findByIdempotencyKey("idem-key-1")).thenReturn(Optional.empty());
        when(invoiceRepository.findWithDetailsById(200L)).thenReturn(Optional.of(pendingInvoice));
        when(residentRepository.findByFlatIdAndStatus(10L, ResidentStatus.ACTIVE)).thenReturn(List.of(resident));
        when(userRepository.getReferenceById(100L)).thenReturn(residentUser);
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            p.setId(500L);
            return p;
        });

        PaymentResponse response = billingService.payInvoice(200L, "idem-key-1", request);

        assertThat(response).isNotNull();
        assertThat(response.amount()).isEqualByComparingTo("3500.00");
        assertThat(response.invoiceStatus()).isEqualTo(InvoiceStatus.PAID);
        assertThat(response.paymentStatus()).isEqualTo(PaymentStatus.SUCCESS);
        assertThat(pendingInvoice.getPaidAmount()).isEqualByComparingTo("3500.00");
        assertThat(pendingInvoice.getStatus()).isEqualTo(InvoiceStatus.PAID);

        verify(invoiceRepository, times(1)).save(pendingInvoice);
        verify(paymentRepository, times(1)).save(any(Payment.class));
    }

    @Test
    @DisplayName("Should replay cached payment when same Idempotency-Key is sent twice")
    void shouldReplayPaymentOnDuplicateIdempotencyKey() {
        pendingInvoice.setStatus(InvoiceStatus.PAID);
        pendingInvoice.setPaidAmount(new BigDecimal("3500.00"));
        Payment existingPayment = Payment.builder()
                .invoice(pendingInvoice)
                .user(residentUser)
                .paymentReference("PAY-EXISTING123")
                .idempotencyKey("idem-key-dup")
                .amount(new BigDecimal("3500.00"))
                .paymentMethod("MOCK_UPI")
                .paymentStatus(PaymentStatus.SUCCESS)
                .paidAt(LocalDateTime.now())
                .build();
        existingPayment.setId(501L);

        when(paymentRepository.findByIdempotencyKey("idem-key-dup")).thenReturn(Optional.of(existingPayment));

        PaymentResponse response = billingService.payInvoice(
                200L, "idem-key-dup", new PayInvoiceRequest(new BigDecimal("3500.00"), "MOCK_UPI"));

        assertThat(response.id()).isEqualTo(501L);
        assertThat(response.paymentReference()).isEqualTo("PAY-EXISTING123");
        verify(invoiceRepository, never()).save(any());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should reject Idempotency-Key reused for a different invoice")
    void shouldRejectIdempotencyKeyReusedAcrossInvoices() {
        Invoice otherInvoice = Invoice.builder().flat(flat101).maintenancePlan(twoBhkPlan).build();
        otherInvoice.setId(999L);

        Payment existingPayment = Payment.builder()
                .invoice(otherInvoice)
                .user(residentUser)
                .idempotencyKey("idem-key-conflict")
                .build();

        when(paymentRepository.findByIdempotencyKey("idem-key-conflict")).thenReturn(Optional.of(existingPayment));

        assertThatThrownBy(() -> billingService.payInvoice(
                200L, "idem-key-conflict", new PayInvoiceRequest(new BigDecimal("3500.00"), "MOCK_UPI")))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already used for a different transaction");
    }

    @Test
    @DisplayName("Should reject overpayment exceeding remaining balance")
    void shouldRejectOverpayment() {
        when(paymentRepository.findByIdempotencyKey("idem-overpay")).thenReturn(Optional.empty());
        when(invoiceRepository.findWithDetailsById(200L)).thenReturn(Optional.of(pendingInvoice));
        when(residentRepository.findByFlatIdAndStatus(10L, ResidentStatus.ACTIVE)).thenReturn(List.of(resident));

        assertThatThrownBy(() -> billingService.payInvoice(
                200L, "idem-overpay", new PayInvoiceRequest(new BigDecimal("5000.00"), "MOCK_UPI")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("exceeds remaining balance");

        verify(paymentRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should deny resident from paying an invoice belonging to another flat")
    void shouldDenyPayingOtherFlatsInvoice() {
        when(paymentRepository.findByIdempotencyKey("idem-unauth")).thenReturn(Optional.empty());
        when(invoiceRepository.findWithDetailsById(200L)).thenReturn(Optional.of(pendingInvoice));
        when(residentRepository.findByFlatIdAndStatus(10L, ResidentStatus.ACTIVE)).thenReturn(List.of());

        assertThatThrownBy(() -> billingService.payInvoice(
                200L, "idem-unauth", new PayInvoiceRequest(new BigDecimal("3500.00"), "MOCK_UPI")))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    @DisplayName("Should mark overdue invoices past grace period and apply late fee exactly once")
    void shouldMarkOverdueAndApplyLateFeeOnce() {
        // Due date is 2026-12-05, grace days = 5 -> grace deadline is 2026-12-10
        when(invoiceRepository.findByStatus(InvoiceStatus.PENDING)).thenReturn(List.of(pendingInvoice));
        when(invoiceRepository.save(any(Invoice.class))).thenAnswer(inv -> inv.getArgument(0));

        // On 2026-12-10 (grace deadline inclusive) -> NOT overdue yet
        int beforeDeadline = billingService.markOverdueAndApplyLateFees(LocalDate.of(2026, 12, 10));
        assertThat(beforeDeadline).isEqualTo(0);
        assertThat(pendingInvoice.getStatus()).isEqualTo(InvoiceStatus.PENDING);

        // On 2026-12-11 (past grace deadline) -> marked OVERDUE and late fee 250 applied
        int afterDeadline = billingService.markOverdueAndApplyLateFees(LocalDate.of(2026, 12, 11));
        assertThat(afterDeadline).isEqualTo(1);
        assertThat(pendingInvoice.getStatus()).isEqualTo(InvoiceStatus.OVERDUE);
        assertThat(pendingInvoice.isLateFeeApplied()).isTrue();
        assertThat(pendingInvoice.getLateFee()).isEqualByComparingTo("250.00");
        assertThat(pendingInvoice.getTotalAmount()).isEqualByComparingTo("3750.00");

        // Second run: pendingInvoices now returns empty (status is OVERDUE) -> late fee never applied twice
        when(invoiceRepository.findByStatus(InvoiceStatus.PENDING)).thenReturn(List.of());
        int secondRun = billingService.markOverdueAndApplyLateFees(LocalDate.of(2026, 12, 12));
        assertThat(secondRun).isEqualTo(0);
        assertThat(pendingInvoice.getTotalAmount()).isEqualByComparingTo("3750.00");
    }

    @Test
    @DisplayName("Should compute monthly collection report and defaulters accurately")
    void shouldComputeReportsAccurately() {
        Invoice paidInv = Invoice.builder()
                .flat(flat101)
                .maintenancePlan(twoBhkPlan)
                .invoiceNumber("INV-1")
                .billingMonth("2026-12")
                .baseAmount(new BigDecimal("3500.00"))
                .lateFee(BigDecimal.ZERO)
                .totalAmount(new BigDecimal("3500.00"))
                .paidAmount(new BigDecimal("3500.00"))
                .status(InvoiceStatus.PAID)
                .dueDate(LocalDate.of(2026, 12, 5))
                .build();

        Invoice overdueInv = Invoice.builder()
                .flat(flat102)
                .maintenancePlan(twoBhkPlan)
                .invoiceNumber("INV-2")
                .billingMonth("2026-12")
                .baseAmount(new BigDecimal("3500.00"))
                .lateFee(new BigDecimal("250.00"))
                .totalAmount(new BigDecimal("3750.00"))
                .paidAmount(BigDecimal.ZERO)
                .status(InvoiceStatus.OVERDUE)
                .dueDate(LocalDate.of(2026, 12, 5))
                .build();
        overdueInv.setId(201L);

        when(invoiceRepository.findByBillingMonth("2026-12")).thenReturn(List.of(paidInv, overdueInv));

        MonthlyCollectionReportResponse report = billingService.getMonthlyCollectionReport("2026-12");
        assertThat(report.totalInvoices()).isEqualTo(2);
        assertThat(report.paidInvoices()).isEqualTo(1);
        assertThat(report.overdueInvoices()).isEqualTo(1);
        assertThat(report.totalBilledAmount()).isEqualByComparingTo("7250.00");
        assertThat(report.totalCollectedAmount()).isEqualByComparingTo("3500.00");
        assertThat(report.totalOverdueAmount()).isEqualByComparingTo("3750.00");

        when(invoiceRepository.findByStatusOrderByDueDateAsc(InvoiceStatus.OVERDUE)).thenReturn(List.of(overdueInv));
        when(residentRepository.findByFlatIdInAndStatus(Set.of(11L), ResidentStatus.ACTIVE))
                .thenReturn(List.of(resident));

        List<DefaulterResponse> defaulters = billingService.getDefaultersReport();
        assertThat(defaulters).hasSize(1);
        assertThat(defaulters.get(0).flatNumber()).isEqualTo("A-102");
        assertThat(defaulters.get(0).outstandingAmount()).isEqualByComparingTo("3750.00");
    }
}
