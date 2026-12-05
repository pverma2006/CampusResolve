package com.campusresolve.repository;

import com.campusresolve.entity.Assignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

    @EntityGraph(attributePaths = {"assignedTo", "assignedBy"})
    List<Assignment> findByComplaint_IdOrderByAssignedAtDesc(Long complaintId);

    Optional<Assignment> findFirstByComplaint_IdAndActiveTrue(Long complaintId);

    List<Assignment> findByComplaint_IdAndActiveTrue(Long complaintId);
}
