package com.societyos.dto.response;

import com.societyos.entity.Payment;
import com.societyos.entity.enums.InvoiceStatus;
import com.societyos.entity.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Schema(description = "Payment receipt representation")
public record PaymentResponse(
        Long id,
        Long invoiceId,
        String invoiceNumber,
        InvoiceStatus invoiceStatus,
        Long userId,
        String paidByUsername,
        String paymentReference,
        String idempotencyKey,
        BigDecimal amount,
        String paymentMethod,
        PaymentStatus paymentStatus,
        LocalDateTime paidAt
) {
    public static PaymentResponse fromEntity(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getInvoice() != null ? payment.getInvoice().getId() : null,
                payment.getInvoice() != null ? payment.getInvoice().getInvoiceNumber() : null,
                payment.getInvoice() != null ? payment.getInvoice().getStatus() : null,
                payment.getUser() != null ? payment.getUser().getId() : null,
                payment.getUser() != null ? payment.getUser().getUsername() : null,
                payment.getPaymentReference(),
                payment.getIdempotencyKey(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getPaymentStatus(),
                payment.getPaidAt()
        );
    }
}
