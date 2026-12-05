package com.campusresolve.repository;

import com.campusresolve.entity.Escalation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface EscalationRepository extends JpaRepository<Escalation, Long> {

    @EntityGraph(attributePaths = {"escalatedTo", "escalatedBy"})
    List<Escalation> findByComplaint_IdOrderByCreatedAtDesc(Long complaintId);

    @EntityGraph(attributePaths = {"complaint", "escalatedTo", "escalatedBy"})
    Page<Escalation> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByCreatedAtAfter(Instant since);
}
