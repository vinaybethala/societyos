package com.societyos.repository;

import com.societyos.entity.ComplaintHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ComplaintHistoryRepository extends JpaRepository<ComplaintHistory, Long> {

    @EntityGraph(attributePaths = {"changedBy"})
    List<ComplaintHistory> findByComplaintIdOrderByCreatedAtAsc(Long complaintId);
}
