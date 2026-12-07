package com.societyos.scheduler;

import com.societyos.service.BillingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.YearMonth;

@Component
public class BillingScheduler {

    private static final Logger log = LoggerFactory.getLogger(BillingScheduler.class);

    private final BillingService billingService;

    public BillingScheduler(BillingService billingService) {
        this.billingService = billingService;
    }

    /**
     * Generates monthly maintenance invoices on the 1st of every month at 01:00 AM.
     */
    @Scheduled(cron = "${societyos.billing.monthly-cron:0 0 1 1 * ?}")
    public void generateCurrentMonthInvoices() {
        YearMonth currentMonth = YearMonth.now();
        log.info("Scheduled monthly billing job triggered for {}", currentMonth);
        billingService.generateMonthlyInvoices(currentMonth);
    }

    /**
     * Checks pending invoices past grace period daily at 00:05 AM, marks OVERDUE, and applies late fee once.
     */
    @Scheduled(cron = "${societyos.billing.overdue-cron:0 5 0 * * ?}")
    public void processOverdueInvoices() {
        LocalDate today = LocalDate.now();
        log.info("Scheduled overdue check job triggered for {}", today);
        billingService.markOverdueAndApplyLateFees(today);
    }
}
