package com.societyos.service;

import com.societyos.entity.*;
import com.societyos.entity.enums.*;
import com.societyos.repository.ResidentRepository;
import com.societyos.repository.UserRepository;
import com.societyos.service.impl.EmailNotificationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailNotificationServiceImplTest {

    @Mock
    private ObjectProvider<JavaMailSender> mailSenderProvider;

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ResidentRepository residentRepository;

    private EmailNotificationServiceImpl notificationService;

    private User adminUser;
    private User residentUser;
    private Resident resident;

    @BeforeEach
    void setUp() {
        notificationService = new EmailNotificationServiceImpl(mailSenderProvider, userRepository, residentRepository);
        ReflectionTestUtils.setField(notificationService, "mailEnabled", true);
        ReflectionTestUtils.setField(notificationService, "fromAddress", "noreply@societyos.com");

        lenient().when(mailSenderProvider.getIfAvailable()).thenReturn(mailSender);

        adminUser = new User();
        adminUser.setId(1L);
        adminUser.setEmail("admin@societyos.com");
        adminUser.setFullName("System Admin");

        residentUser = new User();
        residentUser.setId(10L);
        residentUser.setEmail("resident@societyos.com");
        residentUser.setFullName("Raj Sharma");

        Block block = new Block("Tower A", "Desc", 10);
        Flat flat = new Flat(block, "A-101", 1, FlatType.TWO_BHK, FlatStatus.OCCUPIED);
        flat.setId(5L);

        resident = new Resident(residentUser, flat, ResidentType.OWNER,
                LocalDate.of(2026, 1, 1), null, true, ResidentStatus.ACTIVE);
    }

    @Test
    @DisplayName("Should email admins on SLA breach alert")
    void shouldSendSlaBreachAlert() {
        Complaint c = Complaint.builder()
                .flat(resident.getFlat())
                .priority(ComplaintPriority.HIGH)
                .title("Lift stuck")
                .slaDueAt(LocalDateTime.now().minusHours(1))
                .build();
        c.setId(42L);

        when(userRepository.findByRoles_Name(RoleType.ROLE_ADMIN)).thenReturn(List.of(adminUser));

        notificationService.sendSlaBreachAlert(List.of(c));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        assertThat(captor.getValue().getTo()).containsExactly("admin@societyos.com");
        assertThat(captor.getValue().getSubject()).contains("SLA Breach");
        assertThat(captor.getValue().getText()).contains("Lift stuck");
    }

    @Test
    @DisplayName("Should email active residents on invoice generation")
    void shouldSendInvoiceGeneratedNotification() {
        when(residentRepository.findByFlatIdAndStatus(5L, ResidentStatus.ACTIVE)).thenReturn(List.of(resident));

        notificationService.sendInvoiceGeneratedNotification(
                5L, "Tower A A-101", "INV-202612-00005", "2026-12",
                new BigDecimal("3500.00"), LocalDate.of(2026, 12, 5));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        assertThat(captor.getValue().getTo()).containsExactly("resident@societyos.com");
        assertThat(captor.getValue().getSubject()).contains("INV-202612-00005");
    }

    @Test
    @DisplayName("Should email payer on payment receipt")
    void shouldSendPaymentReceivedNotification() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(residentUser));

        notificationService.sendPaymentReceivedNotification(
                10L, "INV-202612-00005", "PAY-XYZ123", new BigDecimal("3500.00"), "PAID");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        assertThat(captor.getValue().getTo()).containsExactly("resident@societyos.com");
        assertThat(captor.getValue().getText()).contains("PAY-XYZ123");
    }

    @Test
    @DisplayName("Should email complaint creator on status change")
    void shouldSendComplaintStatusChangedNotification() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(residentUser));

        notificationService.sendComplaintStatusChangedNotification(
                10L, 99L, "Water leak", ComplaintStatus.OPEN, ComplaintStatus.ASSIGNED, "Assigned plumber");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        assertThat(captor.getValue().getSubject()).contains("ASSIGNED");
        assertThat(captor.getValue().getText()).contains("Assigned plumber");
    }

    @Test
    @DisplayName("Should email active residents on visitor arrival")
    void shouldSendVisitorArrivalNotification() {
        when(residentRepository.findByFlatIdAndStatus(5L, ResidentStatus.ACTIVE)).thenReturn(List.of(resident));

        notificationService.sendVisitorArrivalNotification(
                5L, "Tower A A-101", "Swiggy Agent", "DELIVERY", VisitorStatus.PENDING_APPROVAL, "WLK-123456");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(1)).send(captor.capture());
        assertThat(captor.getValue().getTo()).containsExactly("resident@societyos.com");
        assertThat(captor.getValue().getText()).contains("Swiggy Agent");
    }
}
