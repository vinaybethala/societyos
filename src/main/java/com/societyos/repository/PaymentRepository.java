package com.societyos.repository;

import com.societyos.entity.Payment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    @EntityGraph(attributePaths = {"invoice", "invoice.flat", "user"})
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    @EntityGraph(attributePaths = {"invoice", "invoice.flat", "user"})
    List<Payment> findByInvoiceIdOrderByPaidAtDesc(Long invoiceId);

    @EntityGraph(attributePaths = {"invoice", "invoice.flat", "user"})
    Page<Payment> findByUserId(Long userId, Pageable pageable);
}
