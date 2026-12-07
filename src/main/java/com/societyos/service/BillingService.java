package com.societyos.service;

import com.societyos.dto.request.PayInvoiceRequest;
import com.societyos.dto.response.*;
import com.societyos.entity.enums.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public interface BillingService {
    BillingGenerationSummaryResponse generateMonthlyInvoices(YearMonth billingMonth);
    int markOverdueAndApplyLateFees(LocalDate asOfDate);
    Page<InvoiceResponse> getAllInvoices(String billingMonth, InvoiceStatus status, Long flatId, Pageable pageable);
    Page<InvoiceResponse> getMyInvoices(Pageable pageable);
    InvoiceResponse getInvoiceById(Long id);
    PaymentResponse payInvoice(Long invoiceId, String idempotencyKey, PayInvoiceRequest request);
    MonthlyCollectionReportResponse getMonthlyCollectionReport(String billingMonth);
    List<DefaulterResponse> getDefaultersReport();
}
