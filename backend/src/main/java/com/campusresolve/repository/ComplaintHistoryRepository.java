package com.campusresolve.repository;

import com.campusresolve.entity.ComplaintHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintHistoryRepository extends JpaRepository<ComplaintHistory, Long> {

    @EntityGraph(attributePaths = "actor")
    List<ComplaintHistory> findByComplaint_IdOrderByCreatedAtAsc(Long complaintId);

    @EntityGraph(attributePaths = "actor")
    List<ComplaintHistory> findByComplaint_IdAndInternalFalseOrderByCreatedAtAsc(Long complaintId);
}
