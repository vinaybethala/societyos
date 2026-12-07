package com.societyos.repository;

import com.societyos.entity.Complaint;
import com.societyos.entity.enums.ComplaintCategory;
import com.societyos.entity.enums.ComplaintPriority;
import com.societyos.entity.enums.ComplaintStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    Optional<Complaint> findWithDetailsById(Long id);

    @Override
    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    Page<Complaint> findAll(Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    Page<Complaint> findByStatus(ComplaintStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    Page<Complaint> findByPriority(ComplaintPriority priority, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    Page<Complaint> findByCategory(ComplaintCategory category, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    Page<Complaint> findByStatusAndPriority(ComplaintStatus status, ComplaintPriority priority, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    Page<Complaint> findByFlatId(Long flatId, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    Page<Complaint> findByCreatedById(Long createdByUserId, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "createdBy", "assignedVendor"})
    List<Complaint> findByStatusInAndSlaBreachedFalseAndSlaDueAtBefore(
            Collection<ComplaintStatus> statuses, LocalDateTime now);

    @Query("SELECT AVG(c.residentRating) FROM Complaint c WHERE c.assignedVendor.id = :vendorId AND c.residentRating IS NOT NULL")
    Double calculateAverageRatingForVendor(@Param("vendorId") Long vendorId);

    long countByAssignedVendorIdAndStatusIn(Long vendorId, Collection<ComplaintStatus> statuses);

    long countByStatusIn(Collection<ComplaintStatus> statuses);

    long countBySlaBreachedTrue();

    long countByCreatedByIdAndStatusIn(Long createdByUserId, Collection<ComplaintStatus> statuses);
}
