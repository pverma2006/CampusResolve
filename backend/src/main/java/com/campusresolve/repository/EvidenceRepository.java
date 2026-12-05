package com.campusresolve.repository;

import com.campusresolve.entity.Evidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface EvidenceRepository extends JpaRepository<Evidence, Long> {

    List<Evidence> findByComplaint_IdOrderByUploadedAtAsc(Long complaintId);

    long countByComplaint_Id(Long complaintId);
}
