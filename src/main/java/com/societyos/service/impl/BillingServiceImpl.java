package com.societyos.service.impl;

import com.societyos.dto.request.PayInvoiceRequest;
import com.societyos.dto.response.*;
import com.societyos.entity.*;
import com.societyos.entity.enums.*;
import com.societyos.exception.BadRequestException;
import com.societyos.exception.ConflictException;
import com.societyos.exception.ResourceNotFoundException;
import com.societyos.repository.*;
import com.societyos.security.SecurityUtils;
import com.societyos.service.BillingService;
import com.societyos.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BillingServiceImpl implements BillingService {

    private static final Logger log = LoggerFactory.getLogger(BillingServiceImpl.class);

    private final InvoiceRepository invoiceRepository;
    private final MaintenancePlanRepository planRepository;
    private final FlatRepository flatRepository;
    private final ResidentRepository residentRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public BillingServiceImpl(InvoiceRepository invoiceRepository,
                              MaintenancePlanRepository planRepository,
                              FlatRepository flatRepository,
                              ResidentRepository residentRepository,
                              PaymentRepository paymentRepository,
                              UserRepository userRepository,
                              NotificationService notificationService) {
        this.invoiceRepository = invoiceRepository;
        this.planRepository = planRepository;
        this.flatRepository = flatRepository;
        this.residentRepository = residentRepository;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Override
    @Transactional
    public BillingGenerationSummaryResponse generateMonthlyInvoices(YearMonth billingMonth) {
        String monthStr = billingMonth.toString(); // YYYY-MM

        Map<FlatType, MaintenancePlan> activePlansByType = planRepository.findByActiveTrue().stream()
                .collect(Collectors.toMap(MaintenancePlan::getFlatType, Function.identity()));

        List<Flat> flats = flatRepository.findAll();
        int created = 0;
        int skippedAlreadyBilled = 0;
        int skippedNoPlan = 0;

        for (Flat flat : flats) {
            MaintenancePlan plan = activePlansByType.get(flat.getFlatType());
            if (plan == null) {
                skippedNoPlan++;
                continue;
            }

            // Code-level idempotency check (backed by uk_invoices_flat_billing_month in DB)
            if (invoiceRepository.existsByFlatIdAndBillingMonth(flat.getId(), monthStr)) {
                skippedAlreadyBilled++;
                continue;
            }

            int safeDueDay = Math.min(plan.getDueDayOfMonth(), billingMonth.lengthOfMonth());
            LocalDate dueDate = billingMonth.atDay(safeDueDay);
            String invoiceNumber = String.format("INV-%s-%05d", monthStr.replace("-", ""), flat.getId());

            Invoice invoice = Invoice.builder()
                    .flat(flat)
                    .maintenancePlan(plan)
                    .invoiceNumber(invoiceNumber)
                    .billingMonth(monthStr)
                    .baseAmount(plan.getMonthlyAmount())
                    .lateFee(BigDecimal.ZERO)
                    .totalAmount(plan.getMonthlyAmount())
                    .paidAmount(BigDecimal.ZERO)
                    .status(InvoiceStatus.PENDING)
                    .dueDate(dueDate)
                    .lateFeeApplied(false)
                    .build();

            invoiceRepository.save(invoice);
            created++;

            String flatLabel = (flat.getBlock() != null ? flat.getBlock().getName() + " " : "") + flat.getFlatNumber();
            notificationService.sendInvoiceGeneratedNotification(
                    flat.getId(), flatLabel, invoiceNumber, monthStr, plan.getMonthlyAmount(), dueDate);
        }

        log.info("Monthly billing generation for {}: evaluated={}, created={}, skippedAlreadyBilled={}, skippedNoPlan={}",
                monthStr, flats.size(), created, skippedAlreadyBilled, skippedNoPlan);

        return new BillingGenerationSummaryResponse(monthStr, flats.size(), created, skippedAlreadyBilled, skippedNoPlan);
    }

    @Override
    @Transactional
    public int markOverdueAndApplyLateFees(LocalDate asOfDate) {
        List<Invoice> pendingInvoices = invoiceRepository.findByStatus(InvoiceStatus.PENDING);
        int markedOverdueCount = 0;

        for (Invoice invoice : pendingInvoices) {
            MaintenancePlan plan = invoice.getMaintenancePlan();
            int graceDays = plan != null ? plan.getLateFeeGraceDays() : 0;
            LocalDate graceDeadline = invoice.getDueDate().plusDays(graceDays);

            if (asOfDate.isAfter(graceDeadline)) {
                invoice.setStatus(InvoiceStatus.OVERDUE);

                if (!invoice.isLateFeeApplied() && plan != null
                        && plan.getLateFeeAmount() != null
                        && plan.getLateFeeAmount().compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal lateFee = plan.getLateFeeAmount();
                    invoice.setLateFee(lateFee);
                    invoice.setTotalAmount(invoice.getBaseAmount().add(lateFee));
                    invoice.setLateFeeApplied(true);
                }

                invoiceRepository.save(invoice);
                markedOverdueCount++;
            }
        }

        if (markedOverdueCount > 0) {
            log.info("Overdue job asOf={}: marked {} invoice(s) as OVERDUE", asOfDate, markedOverdueCount);
        }
        return markedOverdueCount;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InvoiceResponse> getAllInvoices(String billingMonth, InvoiceStatus status, Long flatId, Pageable pageable) {
        Page<Invoice> page;
        if (billingMonth != null && !billingMonth.isBlank() && status != null) {
            page = invoiceRepository.findByBillingMonthAndStatus(billingMonth.trim(), status, pageable);
        } else if (billingMonth != null && !billingMonth.isBlank()) {
            page = invoiceRepository.findByBillingMonth(billingMonth.trim(), pageable);
        } else if (status != null) {
            page = invoiceRepository.findByStatus(status, pageable);
        } else if (flatId != null) {
            page = invoiceRepository.findByFlatId(flatId, pageable);
        } else {
            page = invoiceRepository.findAll(pageable);
        }
        return page.map(InvoiceResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<InvoiceResponse> getMyInvoices(Pageable pageable) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        List<Long> myFlatIds = residentRepository.findByUserIdAndStatus(currentUserId, ResidentStatus.ACTIVE)
                .stream()
                .map(r -> r.getFlat().getId())
                .distinct()
                .toList();

        if (myFlatIds.isEmpty()) {
            return Page.empty(pageable);
        }

        return invoiceRepository.findByFlatIdIn(myFlatIds, pageable)
                .map(InvoiceResponse::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public InvoiceResponse getInvoiceById(Long id) {
        Invoice invoice = invoiceRepository.findWithDetailsById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", id));

        verifyInvoiceAccess(invoice);
        return InvoiceResponse.fromEntity(invoice);
    }

    @Override
    @Transactional
    public PaymentResponse payInvoice(Long invoiceId, String idempotencyKey, PayInvoiceRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BadRequestException("Idempotency-Key header is required and cannot be blank");
        }
        String normalizedKey = idempotencyKey.trim();
        Long currentUserId = SecurityUtils.getCurrentUserId();

        // Idempotency check: return previous payment receipt if already processed
        Optional<Payment> existingPaymentOpt = paymentRepository.findByIdempotencyKey(normalizedKey);
        if (existingPaymentOpt.isPresent()) {
            Payment existingPayment = existingPaymentOpt.get();
            if (!existingPayment.getInvoice().getId().equals(invoiceId)
                    || !existingPayment.getUser().getId().equals(currentUserId)) {
                throw new ConflictException("Idempotency-Key '" + normalizedKey + "' was already used for a different transaction");
            }
            log.info("Returning cached idempotent payment id={} for key={}", existingPayment.getId(), normalizedKey);
            return PaymentResponse.fromEntity(existingPayment);
        }

        Invoice invoice = invoiceRepository.findWithDetailsById(invoiceId)
                .orElseThrow(() -> new ResourceNotFoundException("Invoice", "id", invoiceId));

        verifyInvoiceAccess(invoice);

        if (invoice.getStatus() == InvoiceStatus.PAID || invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BadRequestException("Cannot pay an invoice with status " + invoice.getStatus());
        }

        BigDecimal remaining = invoice.getRemainingAmount();
        if (request.amount().compareTo(remaining) > 0) {
            throw new BadRequestException(
                    "Payment amount (" + request.amount() + ") exceeds remaining balance (" + remaining + ")");
        }

        User user = userRepository.getReferenceById(currentUserId);

        BigDecimal newPaidAmount = invoice.getPaidAmount().add(request.amount());
        invoice.setPaidAmount(newPaidAmount);
        if (newPaidAmount.compareTo(invoice.getTotalAmount()) >= 0) {
            invoice.setStatus(InvoiceStatus.PAID);
        }
        invoiceRepository.save(invoice);

        String method = (request.paymentMethod() != null && !request.paymentMethod().isBlank())
                ? request.paymentMethod().trim().toUpperCase()
                : "MOCK_UPI";

        String reference = "PAY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        Payment payment = Payment.builder()
                .invoice(invoice)
                .user(user)
                .paymentReference(reference)
                .idempotencyKey(normalizedKey)
                .amount(request.amount())
                .paymentMethod(method)
                .paymentStatus(PaymentStatus.SUCCESS)
                .paidAt(LocalDateTime.now())
                .build();

        Payment savedPayment = paymentRepository.save(payment);
        log.info("Processed payment id={} ref={} amount={} for invoice id={} (new status={})",
                savedPayment.getId(), reference, request.amount(), invoice.getId(), invoice.getStatus());

        notificationService.sendPaymentReceivedNotification(
                currentUserId, invoice.getInvoiceNumber(), reference, request.amount(), invoice.getStatus().name());

        return PaymentResponse.fromEntity(savedPayment);
    }

    @Override
    @Transactional(readOnly = true)
    public MonthlyCollectionReportResponse getMonthlyCollectionReport(String billingMonth) {
        if (billingMonth == null || billingMonth.isBlank()) {
            throw new BadRequestException("Billing month (YYYY-MM) is required");
        }
        try {
            YearMonth.parse(billingMonth.trim());
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("Invalid billingMonth format. Expected YYYY-MM, got: " + billingMonth);
        }

        List<Invoice> invoices = invoiceRepository.findByBillingMonth(billingMonth.trim());
        long totalInvoices = 0;
        long paidInvoices = 0;
        long pendingInvoices = 0;
        long overdueInvoices = 0;
        BigDecimal totalBilled = BigDecimal.ZERO;
        BigDecimal totalCollected = BigDecimal.ZERO;
        BigDecimal totalPending = BigDecimal.ZERO;
        BigDecimal totalOverdue = BigDecimal.ZERO;

        for (Invoice inv : invoices) {
            if (inv.getStatus() == InvoiceStatus.CANCELLED) {
                continue;
            }
            totalInvoices++;
            totalBilled = totalBilled.add(inv.getTotalAmount());
            totalCollected = totalCollected.add(inv.getPaidAmount());

            switch (inv.getStatus()) {
                case PAID -> paidInvoices++;
                case PENDING -> {
                    pendingInvoices++;
                    totalPending = totalPending.add(inv.getRemainingAmount());
                }
                case OVERDUE -> {
                    overdueInvoices++;
                    totalOverdue = totalOverdue.add(inv.getRemainingAmount());
                }
                case CANCELLED -> { }
            }
        }

        return new MonthlyCollectionReportResponse(
                billingMonth.trim(),
                totalInvoices,
                paidInvoices,
                pendingInvoices,
                overdueInvoices,
                totalBilled,
                totalCollected,
                totalPending,
                totalOverdue
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<DefaulterResponse> getDefaultersReport() {
        List<Invoice> overdueInvoices = invoiceRepository.findByStatusOrderByDueDateAsc(InvoiceStatus.OVERDUE);
        if (overdueInvoices.isEmpty()) {
            return List.of();
        }

        Set<Long> flatIds = overdueInvoices.stream()
                .map(inv -> inv.getFlat().getId())
                .collect(Collectors.toSet());

        Map<Long, List<Resident>> residentsByFlatId = residentRepository
                .findByFlatIdInAndStatus(flatIds, ResidentStatus.ACTIVE)
                .stream()
                .collect(Collectors.groupingBy(r -> r.getFlat().getId()));

        LocalDate today = LocalDate.now();
        List<DefaulterResponse> defaulters = new ArrayList<>();

        for (Invoice inv : overdueInvoices) {
            Flat flat = inv.getFlat();
            List<Resident> activeResidents = residentsByFlatId.getOrDefault(flat.getId(), List.of());

            List<String> names = activeResidents.stream()
                    .map(r -> r.getUser().getFullName())
                    .toList();
            List<String> emails = activeResidents.stream()
                    .map(r -> r.getUser().getEmail())
                    .toList();

            long daysOverdue = Math.max(0L, ChronoUnit.DAYS.between(inv.getDueDate(), today));

            defaulters.add(new DefaulterResponse(
                    inv.getId(),
                    inv.getInvoiceNumber(),
                    flat.getId(),
                    flat.getBlock() != null ? flat.getBlock().getName() : null,
                    flat.getFlatNumber(),
                    inv.getBillingMonth(),
                    inv.getDueDate(),
                    inv.getTotalAmount(),
                    inv.getPaidAmount(),
                    inv.getRemainingAmount(),
                    daysOverdue,
                    names,
                    emails
            ));
        }

        return defaulters;
    }

    private void verifyInvoiceAccess(Invoice invoice) {
        if (SecurityUtils.hasRole("ROLE_ADMIN")) {
            return;
        }
        Long currentUserId = SecurityUtils.getCurrentUserId();
        boolean isResidentOfFlat = residentRepository
                .findByFlatIdAndStatus(invoice.getFlat().getId(), ResidentStatus.ACTIVE)
                .stream()
                .anyMatch(r -> r.getUser().getId().equals(currentUserId));

        if (!isResidentOfFlat) {
            throw new AccessDeniedException("You do not have permission to access invoices for this flat");
        }
    }
}
