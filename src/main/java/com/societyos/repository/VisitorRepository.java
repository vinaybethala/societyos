package com.societyos.repository;

import com.societyos.entity.Visitor;
import com.societyos.entity.enums.VisitorStatus;
import com.societyos.entity.enums.VisitorType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;

@Repository
public interface VisitorRepository extends JpaRepository<Visitor, Long> {

    @EntityGraph(attributePaths = {"flat", "flat.block", "approvedBy", "securityGuard"})
    Optional<Visitor> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"flat", "flat.block", "approvedBy", "securityGuard"})
    Optional<Visitor> findByPassCode(String passCode);

    boolean existsByPassCode(String passCode);

    @EntityGraph(attributePaths = {"flat", "flat.block", "approvedBy", "securityGuard"})
    Page<Visitor> findByFlatIdIn(Collection<Long> flatIds, Pageable pageable);

    @EntityGraph(attributePaths = {"flat", "flat.block", "approvedBy", "securityGuard"})
    @Query("SELECT v FROM Visitor v WHERE " +
           "(:flatId IS NULL OR v.flat.id = :flatId) AND " +
           "(:status IS NULL OR v.status = :status) AND " +
           "(:visitorType IS NULL OR v.visitorType = :visitorType) AND " +
           "(:fromTime IS NULL OR v.createdAt >= :fromTime) AND " +
           "(:toTime IS NULL OR v.createdAt <= :toTime)")
    Page<Visitor> searchVisitors(
            @Param("flatId") Long flatId,
            @Param("status") VisitorStatus status,
            @Param("visitorType") VisitorType visitorType,
            @Param("fromTime") LocalDateTime fromTime,
            @Param("toTime") LocalDateTime toTime,
            Pageable pageable);

    long countByStatusIn(Collection<VisitorStatus> statuses);

    long countByStatusInAndFlatIdIn(Collection<VisitorStatus> statuses, Collection<Long> flatIds);
}
