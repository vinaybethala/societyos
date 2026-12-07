package com.societyos.service.impl;

import com.societyos.entity.Complaint;
import com.societyos.entity.User;
import com.societyos.entity.enums.RoleType;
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

import java.util.List;

@Service
public class EmailNotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailNotificationServiceImpl.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final UserRepository userRepository;

    @Value("${societyos.mail.enabled:true}")
    private boolean mailEnabled;

    @Value("${societyos.mail.from:noreply@societyos.com}")
    private String fromAddress;

    public EmailNotificationServiceImpl(ObjectProvider<JavaMailSender> mailSenderProvider,
                                        UserRepository userRepository) {
        this.mailSenderProvider = mailSenderProvider;
        this.userRepository = userRepository;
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
