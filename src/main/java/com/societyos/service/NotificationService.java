package com.societyos.service;

import com.societyos.entity.Complaint;
import com.societyos.entity.enums.ComplaintStatus;
import com.societyos.entity.enums.VisitorStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface NotificationService {

    void sendSlaBreachAlert(List<Complaint> breachedComplaints);

    void sendInvoiceGeneratedNotification(Long flatId, String flatLabel, String invoiceNumber,
                                          String billingMonth, BigDecimal totalAmount, LocalDate dueDate);

    void sendPaymentReceivedNotification(Long userId, String invoiceNumber, String paymentReference,
                                         BigDecimal amount, String invoiceStatus);

    void sendComplaintStatusChangedNotification(Long userId, Long complaintId, String title,
                                                ComplaintStatus fromStatus, ComplaintStatus toStatus, String remarks);

    void sendVisitorArrivalNotification(Long flatId, String flatLabel, String visitorName,
                                        String visitorType, VisitorStatus status, String passCode);
}
