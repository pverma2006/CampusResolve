package com.campusresolve.repository;

import com.campusresolve.entity.Complaint;
import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.repository.projection.LabelCount;
import com.campusresolve.repository.projection.PriorityCount;
import com.campusresolve.repository.projection.StatusCount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Queue queries always order by priority_rank (CRITICAL -> LOW), then due_date.
 * Visibility rules: Faculty and HOD queries always filter confidential = false.
 * {@code statuses} parameters must be non-empty (pass all values for "no filter").
 */
public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    String QUEUE_ORDER = " order by c.priorityRank asc, c.dueDate asc";

    @EntityGraph(attributePaths = {"category", "department", "student", "student.department", "currentAssignee"})
    Optional<Complaint> findWithDetailsById(Long id);

    boolean existsByTicketNo(String ticketNo);

    // ---------------------------------------------------------------- student
    @EntityGraph(attributePaths = {"category", "department", "currentAssignee"})
    Page<Complaint> findByStudent_IdOrderByCreatedAtDesc(Long studentId, Pageable pageable);

    // ---------------------------------------------------------------- faculty
    @EntityGraph(attributePaths = {"category", "department", "student", "currentAssignee"})
    @Query("""
            select c from Complaint c
            where c.currentAssignee.id = :facultyId
              and c.confidential = false
              and c.status in :statuses
            """ + QUEUE_ORDER)
    Page<Complaint> facultyQueue(@Param("facultyId") Long facultyId,
                                 @Param("statuses") Collection<ComplaintStatus> statuses,
                                 Pageable pageable);

    // ---------------------------------------------------------------- HOD
    @EntityGraph(attributePaths = {"category", "department", "student", "currentAssignee"})
    @Query("""
            select c from Complaint c
            where c.department.id = :departmentId
              and c.confidential = false
              and c.status in :statuses
            """ + QUEUE_ORDER)
    Page<Complaint> departmentQueue(@Param("departmentId") Long departmentId,
                                    @Param("statuses") Collection<ComplaintStatus> statuses,
                                    Pageable pageable);

    /** HOD queue: own department, non-confidential, and never complaints that name the HOD as accused. */
    @EntityGraph(attributePaths = {"category", "department", "student", "currentAssignee"})
    @Query("""
            select c from Complaint c
            where c.department.id = :departmentId
              and c.confidential = false
              and (c.accusedUser is null or c.accusedUser.id <> :viewerId)
              and c.status in :statuses
            """ + QUEUE_ORDER)
    Page<Complaint> departmentQueueForViewer(@Param("departmentId") Long departmentId,
                                             @Param("viewerId") Long viewerId,
                                             @Param("statuses") Collection<ComplaintStatus> statuses,
                                             Pageable pageable);

    /** Open workload of an assignee - used for least-loaded routing. */
    long countByCurrentAssignee_IdAndStatusNotIn(Long assigneeId, Collection<ComplaintStatus> statuses);

    // ---------------------------------------------------------------- admin
    @EntityGraph(attributePaths = {"category", "department", "student", "currentAssignee"})
    @Query("""
            select c from Complaint c
            where (:confidential is null or c.confidential = :confidential)
              and (:departmentId is null or c.department.id = :departmentId)
              and c.status in :statuses
            """ + QUEUE_ORDER)
    Page<Complaint> adminQueue(@Param("confidential") Boolean confidential,
                               @Param("departmentId") Long departmentId,
                               @Param("statuses") Collection<ComplaintStatus> statuses,
                               Pageable pageable);

    // ---------------------------------------------------------------- scheduler
    /** Unresolved tickets whose SLA deadline has passed and which are not already escalated. */
    @Query("""
            select c from Complaint c
            where c.dueDate < :now
              and c.status not in :excluded
            """)
    List<Complaint> findOverdue(@Param("now") Instant now,
                                @Param("excluded") Collection<ComplaintStatus> excludedStatuses);

    @Query("""
            select c.id from Complaint c
            where c.dueDate < :now
              and c.status not in :excluded
            order by c.priorityRank asc, c.dueDate asc
            """)
    List<Long> findOverdueIds(@Param("now") Instant now,
                              @Param("excluded") Collection<ComplaintStatus> excludedStatuses);

    // ---------------------------------------------------------------- dashboard counts (real data)
    @Query("select c.status as status, count(c) as total from Complaint c group by c.status")
    List<StatusCount> countByStatusAll();

    @Query("select c.priority as priority, count(c) as total from Complaint c group by c.priority")
    List<PriorityCount> countByPriorityAll();

    @Query("""
            select c.status as status, count(c) as total from Complaint c
            where c.department.id = :departmentId and c.confidential = false
            group by c.status
            """)
    List<StatusCount> countByStatusForDepartment(@Param("departmentId") Long departmentId);

    @Query("""
            select c.priority as priority, count(c) as total from Complaint c
            where c.department.id = :departmentId and c.confidential = false
            group by c.priority
            """)
    List<PriorityCount> countByPriorityForDepartment(@Param("departmentId") Long departmentId);

    @Query("""
            select c.status as status, count(c) as total from Complaint c
            where c.currentAssignee.id = :userId and c.confidential = false
            group by c.status
            """)
    List<StatusCount> countByStatusForAssignee(@Param("userId") Long userId);

    @Query("""
            select c.priority as priority, count(c) as total from Complaint c
            where c.currentAssignee.id = :userId and c.confidential = false
            group by c.priority
            """)
    List<PriorityCount> countByPriorityForAssignee(@Param("userId") Long userId);

    @Query("select c.status as status, count(c) as total from Complaint c where c.student.id = :studentId group by c.status")
    List<StatusCount> countByStatusForStudent(@Param("studentId") Long studentId);

    @Query("select c.priority as priority, count(c) as total from Complaint c where c.student.id = :studentId group by c.priority")
    List<PriorityCount> countByPriorityForStudent(@Param("studentId") Long studentId);

    @Query("select c.category.name as label, count(c) as total from Complaint c group by c.category.name order by count(c) desc")
    List<LabelCount> countByCategoryAll();

    @Query("""
            select coalesce(d.code, 'UNASSIGNED') as label, count(c) as total
            from Complaint c left join c.department d
            group by d.code order by count(c) desc
            """)
    List<LabelCount> countByDepartmentAll();

    /** Overdue = past due and not RESOLVED / REJECTED. Null filters = no filter. */
    @Query("""
            select count(c) from Complaint c
            where c.dueDate < :now and c.status not in :closed
              and (:departmentId is null or (c.department.id = :departmentId and c.confidential = false))
              and (:assigneeId is null or (c.currentAssignee.id = :assigneeId and c.confidential = false))
              and (:studentId is null or c.student.id = :studentId)
            """)
    long countOverdue(@Param("now") Instant now,
                      @Param("closed") Collection<ComplaintStatus> closedStatuses,
                      @Param("departmentId") Long departmentId,
                      @Param("assigneeId") Long assigneeId,
                      @Param("studentId") Long studentId);

    long countByConfidentialTrueAndStatusNotIn(Collection<ComplaintStatus> statuses);

    /** Average hours from creation to resolution for resolved complaints (null when none). */
    @Query(value = """
            select avg(timestampdiff(MINUTE, c.created_at, c.resolved_at)) / 60.0
            from complaints c
            where c.resolved_at is not null
              and (:departmentId is null or (c.department_id = :departmentId and c.confidential = false))
            """, nativeQuery = true)
    Double averageResolutionHours(@Param("departmentId") Long departmentId);

    long countByCreatedAtAfter(Instant since);
}
