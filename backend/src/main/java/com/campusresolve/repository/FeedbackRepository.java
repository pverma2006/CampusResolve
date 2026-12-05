package com.campusresolve.repository;

import com.campusresolve.entity.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface FeedbackRepository extends JpaRepository<Feedback, Long> {

    Optional<Feedback> findByComplaint_Id(Long complaintId);

    boolean existsByComplaint_Id(Long complaintId);

    @Query("select avg(f.rating) from Feedback f")
    Double averageRating();

    @Query("""
            select avg(f.rating) from Feedback f
            where f.complaint.department.id = :departmentId and f.complaint.confidential = false
            """)
    Double averageRatingForDepartment(@Param("departmentId") Long departmentId);

    @Query("select avg(f.rating) from Feedback f where f.complaint.currentAssignee.id = :userId")
    Double averageRatingForAssignee(@Param("userId") Long userId);
}
