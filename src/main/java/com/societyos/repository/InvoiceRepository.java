package com.societyos.repository;

import com.societyos.entity.Invoice;
import com.societyos.entity.enums.InvoiceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    boolean existsByFlatIdAndBillingMonth(Long flatId, String billingMonth);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    Optional<Invoice> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    Optional<Invoice> findByFlatIdAndBillingMonth(Long flatId, String billingMonth);

    @Override
    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    Page<Invoice> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    Page<Invoice> findByBillingMonth(String billingMonth, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    Page<Invoice> findByStatus(InvoiceStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    Page<Invoice> findByFlatId(Long flatId, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    Page<Invoice> findByBillingMonthAndStatus(String billingMonth, InvoiceStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    Page<Invoice> findByFlatIdIn(Collection<Long> flatIds, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    List<Invoice> findByStatus(InvoiceStatus status);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    List<Invoice> findByStatusOrderByDueDateAsc(InvoiceStatus status);

    @EntityGraph(attributePaths = {"flat", "flat.block", "maintenancePlan"})
    List<Invoice> findByBillingMonth(String billingMonth);

    List<Invoice> findByStatusInAndFlatIdIn(Collection<InvoiceStatus> statuses, Collection<Long> flatIds);

    long countByStatusInAndFlatIdIn(Collection<InvoiceStatus> statuses, Collection<Long> flatIds);
}
