package com.societyos.scheduler;

import com.societyos.service.ComplaintService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class ComplaintSlaScheduler {

    private static final Logger log = LoggerFactory.getLogger(ComplaintSlaScheduler.class);

    private final ComplaintService complaintService;

    public ComplaintSlaScheduler(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    /**
     * Checks for active complaints whose SLA deadline has passed every 15 minutes.
     */
    @Scheduled(cron = "${societyos.complaints.sla-check-cron:0 */15 * * * ?}")
    public void escalateBreachedComplaints() {
        LocalDateTime now = LocalDateTime.now();
        int escalated = complaintService.escalateBreachedSlas(now);
        if (escalated > 0) {
            log.info("SLA escalation scheduler completed: {} ticket(s) escalated", escalated);
        }
    }
}
