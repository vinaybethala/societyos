package com.societyos.service.impl;

import com.societyos.entity.Complaint;
import com.societyos.entity.Resident;
import com.societyos.entity.User;
import com.societyos.entity.enums.ComplaintStatus;
import com.societyos.entity.enums.ResidentStatus;
import com.societyos.entity.enums.RoleType;
import com.societyos.entity.enums.VisitorStatus;
import com.societyos.repository.ResidentRepository;
import com.societyos.repository.UserRepository;
import com.societyos.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class EmailNotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationServiceImpl.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final UserRepository userRepository;
    private final ResidentRepository residentRepository;

    @Value("${societyos.mail.enabled:true}")
    private boolean mailEnabled;

    @Value("${societyos.mail.from:noreply@societyos.com}")
    private String fromAddress;

    public EmailNotificationServiceImpl(ObjectProvider<JavaMailSender> mailSenderProvider,
                                        UserRepository userRepository,
                                        ResidentRepository residentRepository) {
        this.mailSenderProvider = mailSenderProvider;
        this.userRepository = userRepository;
        this.residentRepository = residentRepository;
    }

    @Override
    @Async
    public void sendSlaBreachAlert(List<Complaint> breachedComplaints) {
        if (breachedComplaints == null || breachedComplaints.isEmpty()) {
            return;
        }

        List<String> adminEmails = userRepository.findByRoles_Name(RoleType.ROLE_ADMIN).stream()
                .map(User::getEmail)
                .filter(email -> email != null && !email.isBlank())
                .distinct()
                .toList();

        if (adminEmails.isEmpty()) {
            log.warn("SLA breach alert skipped: no admin email addresses found.");
            return;
        }

        StringBuilder body = new StringBuilder();
        body.append("ALERT: The following complaint ticket(s) have breached their SLA and were escalated:\n\n");
        for (Complaint c : breachedComplaints) {
            String flatLabel = c.getFlat() != null ? c.getFlat().getFlatNumber() : "N/A";
            body.append(String.format("- Ticket #%d | Flat: %s | Priority: %s | Title: %s | SLA Due: %s%n",
                    c.getId(), flatLabel, c.getPriority(), c.getTitle(), c.getSlaDueAt()));
        }
        body.append("\nPlease assign or resolve these tickets immediately in SocietyOS.");

        String subject = String.format("[SocietyOS Alert] %d Complaint SLA Breach(es) Detected", breachedComplaints.size());
        sendEmail(adminEmails.toArray(new String[0]), subject, body.toString());
    }

    @Override
    @Async
    public void sendInvoiceGeneratedNotification(Long flatId, String flatLabel, String invoiceNumber,
                                                 String billingMonth, BigDecimal totalAmount, LocalDate dueDate) {
        String[] residentEmails = getActiveResidentEmails(flatId);
        if (residentEmails.length == 0) {
            return;
        }

        String subject = String.format("[SocietyOS] Maintenance Invoice %s for %s", invoiceNumber, billingMonth);
        String body = String.format(
                "Dear Resident (%s),\n\n" +
                "Your maintenance invoice for %s has been generated:\n" +
                "- Invoice Number: %s\n" +
                "- Amount Due: INR %s\n" +
                "- Due Date: %s\n\n" +
                "Please complete payment via the SocietyOS portal before the due date to avoid late fees.\n\n" +
                "Regards,\nSocietyOS Management",
                flatLabel, billingMonth, invoiceNumber, totalAmount, dueDate);

        sendEmail(residentEmails, subject, body);
    }

    @Override
    @Async
    public void sendPaymentReceivedNotification(Long userId, String invoiceNumber, String paymentReference,
                                                BigDecimal amount, String invoiceStatus) {
        userRepository.findById(userId).ifPresent(user -> {
            if (user.getEmail() == null || user.getEmail().isBlank()) {
                return;
            }
            String subject = String.format("[SocietyOS] Payment Receipt %s for Invoice %s", paymentReference, invoiceNumber);
            String body = String.format(
                    "Dear %s,\n\n" +
                    "We have received your maintenance payment:\n" +
                    "- Payment Reference: %s\n" +
                    "- Invoice Number: %s\n" +
                    "- Amount Paid: INR %s\n" +
                    "- Updated Invoice Status: %s\n\n" +
                    "Thank you for your timely payment.\n\n" +
                    "Regards,\nSocietyOS Management",
                    user.getFullName(), paymentReference, invoiceNumber, amount, invoiceStatus);

            sendEmail(new String[]{user.getEmail()}, subject, body);
        });
    }

    @Override
    @Async
    public void sendComplaintStatusChangedNotification(Long userId, Long complaintId, String title,
                                                       ComplaintStatus fromStatus, ComplaintStatus toStatus, String remarks) {
        userRepository.findById(userId).ifPresent(user -> {
            if (user.getEmail() == null || user.getEmail().isBlank()) {
                return;
            }
            String subject = String.format("[SocietyOS] Complaint #%d Status Updated: %s", complaintId, toStatus);
            String body = String.format(
                    "Dear %s,\n\n" +
                    "Your complaint ticket #%d (\"%s\") has changed status:\n" +
                    "- Previous Status: %s\n" +
                    "- New Status: %s\n" +
                    "- Remarks: %s\n\n" +
                    "Regards,\nSocietyOS Maintenance Team",
                    user.getFullName(), complaintId, title,
                    fromStatus != null ? fromStatus : "NEW", toStatus,
                    remarks != null ? remarks : "N/A");

            sendEmail(new String[]{user.getEmail()}, subject, body);
        });
    }

    @Override
    @Async
    public void sendVisitorArrivalNotification(Long flatId, String flatLabel, String visitorName,
                                               String visitorType, VisitorStatus status, String passCode) {
        String[] residentEmails = getActiveResidentEmails(flatId);
        if (residentEmails.length == 0) {
            return;
        }

        String actionNote = status == VisitorStatus.PENDING_APPROVAL
                ? "This walk-in visitor is waiting at the gate for your approval via the SocietyOS app."
                : "This pre-approved visitor has checked in at the gate.";

        String subject = String.format("[SocietyOS Gate] Visitor %s (%s) - %s", visitorName, visitorType, status);
        String body = String.format(
                "Dear Resident (%s),\n\n" +
                "Gate Update:\n" +
                "- Visitor: %s (%s)\n" +
                "- Status: %s\n" +
                "- Pass Code: %s\n\n" +
                "%s\n\n" +
                "Regards,\nSocietyOS Gate Security",
                flatLabel, visitorName, visitorType, status, passCode, actionNote);

        sendEmail(residentEmails, subject, body);
    }

    private String[] getActiveResidentEmails(Long flatId) {
        List<Resident> residents = residentRepository.findByFlatIdAndStatus(flatId, ResidentStatus.ACTIVE);
        return residents.stream()
                .map(r -> r.getUser().getEmail())
                .filter(email -> email != null && !email.isBlank())
                .distinct()
                .toArray(String[]::new);
    }

    protected void sendEmail(String[] to, String subject, String text) {
        if (!mailEnabled) {
            log.info("Mail sending disabled. Would send '{}' to {}", subject, String.join(", ", to));
            return;
        }

        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null) {
            log.info("JavaMailSender bean not configured. Skipping email '{}' to {}", subject, String.join(", ", to));
            return;
        }

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(text);
            mailSender.send(message);
            log.info("Sent email '{}' to {}", subject, String.join(", ", to));
        } catch (MailException ex) {
            log.warn("Failed to send email '{}' to {}: {}", subject, String.join(", ", to), ex.getMessage());
        }
    }
}
