package com.societyos.service.impl;

import com.societyos.dto.response.AdminDashboardResponse;
import com.societyos.dto.response.MonthlyCollectionReportResponse;
import com.societyos.dto.response.ResidentDashboardResponse;
import com.societyos.entity.Invoice;
import com.societyos.entity.enums.*;
import com.societyos.repository.*;
import com.societyos.security.SecurityUtils;
import com.societyos.service.BillingService;
import com.societyos.service.DashboardService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

@Service
public class DashboardServiceImpl implements DashboardService {

    private static final Set<ComplaintStatus> OPEN_COMPLAINT_STATUSES = Set.of(
            ComplaintStatus.OPEN,
            ComplaintStatus.ASSIGNED,
            ComplaintStatus.IN_PROGRESS,
            ComplaintStatus.ESCALATED
    );

    private static final Set<VisitorStatus> OPEN_VISITOR_STATUSES = Set.of(
            VisitorStatus.PENDING_APPROVAL,
            VisitorStatus.CHECKED_IN
    );

    private static final Set<InvoiceStatus> UNPAID_INVOICE_STATUSES = Set.of(
            InvoiceStatus.PENDING,
            InvoiceStatus.OVERDUE
    );

    private final ComplaintRepository complaintRepository;
    private final VisitorRepository visitorRepository;
    private final FlatRepository flatRepository;
    private final ResidentRepository residentRepository;
    private final InvoiceRepository invoiceRepository;
    private final BillingService billingService;

    public DashboardServiceImpl(ComplaintRepository complaintRepository,
                                VisitorRepository visitorRepository,
                                FlatRepository flatRepository,
                                ResidentRepository residentRepository,
                                InvoiceRepository invoiceRepository,
                                BillingService billingService) {
        this.complaintRepository = complaintRepository;
        this.visitorRepository = visitorRepository;
        this.flatRepository = flatRepository;
        this.residentRepository = residentRepository;
        this.invoiceRepository = invoiceRepository;
        this.billingService = billingService;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminDashboardResponse getAdminDashboard() {
        long pendingComplaints = complaintRepository.countByStatusIn(OPEN_COMPLAINT_STATUSES);
        long slaBreachedComplaints = complaintRepository.countBySlaBreachedTrue();

        String currentMonth = YearMonth.now().toString();
        MonthlyCollectionReportResponse collection = billingService.getMonthlyCollectionReport(currentMonth);

        long openVisitors = visitorRepository.countByStatusIn(OPEN_VISITOR_STATUSES);
        long occupiedFlats = flatRepository.countByStatus(FlatStatus.OCCUPIED);
        long vacantFlats = flatRepository.countByStatus(FlatStatus.VACANT);

        BigDecimal outstandingThisMonth = collection.totalPendingAmount().add(collection.totalOverdueAmount());

        return new AdminDashboardResponse(
                pendingComplaints,
                slaBreachedComplaints,
                currentMonth,
                collection.totalBilledAmount(),
                collection.totalCollectedAmount(),
                outstandingThisMonth,
                openVisitors,
                occupiedFlats,
                vacantFlats
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ResidentDashboardResponse getResidentDashboard() {
        Long currentUserId = SecurityUtils.getCurrentUserId();

        List<Long> myFlatIds = residentRepository.findByUserIdAndStatus(currentUserId, ResidentStatus.ACTIVE)
                .stream()
                .map(r -> r.getFlat().getId())
                .distinct()
                .toList();

        long myOpenComplaints = complaintRepository.countByCreatedByIdAndStatusIn(currentUserId, OPEN_COMPLAINT_STATUSES);

        if (myFlatIds.isEmpty()) {
            return new ResidentDashboardResponse(0, BigDecimal.ZERO, 0, 0, myOpenComplaints, 0);
        }

        List<Invoice> unpaidInvoices = invoiceRepository.findByStatusInAndFlatIdIn(UNPAID_INVOICE_STATUSES, myFlatIds);
        BigDecimal totalDue = BigDecimal.ZERO;
        long overdueCount = 0;

        for (Invoice inv : unpaidInvoices) {
            totalDue = totalDue.add(inv.getRemainingAmount());
            if (inv.getStatus() == InvoiceStatus.OVERDUE) {
                overdueCount++;
            }
        }

        long pendingVisitorApprovals = visitorRepository.countByStatusInAndFlatIdIn(
                Set.of(VisitorStatus.PENDING_APPROVAL), myFlatIds);

        return new ResidentDashboardResponse(
                myFlatIds.size(),
                totalDue,
                unpaidInvoices.size(),
                overdueCount,
                myOpenComplaints,
                pendingVisitorApprovals
        );
    }
}
