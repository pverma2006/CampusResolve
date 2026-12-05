package com.campusresolve.entity;

import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.RoutingTarget;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "complaints")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Complaint extends BaseTimestamps {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ticket_no", nullable = false, unique = true, length = 30)
    private String ticketNo;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private ComplaintCategory category;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    /** Real submitter. Always stored; never exposed when anonymous (except CRITICAL -> ADMIN, audited). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @Builder.Default
    @Column(nullable = false)
    private boolean anonymous = false;

    /** TRUE for CRITICAL: bypasses and is hidden from Faculty and HOD. */
    @Builder.Default
    @Column(nullable = false)
    private boolean confidential = false;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Priority priority;

    /** DB-generated (CRITICAL=1 ... LOW=4); used for queue ordering. */
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "priority_rank", insertable = false, updatable = false)
    private Integer priorityRank;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ComplaintStatus status = ComplaintStatus.SUBMITTED;

    @Enumerated(EnumType.STRING)
    @Column(name = "routed_to_role", nullable = false, length = 10)
    private RoutingTarget routedToRole;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_assignee_id")
    private User currentAssignee;

    /** The accused user, if registered. Can never be assigned this complaint. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accused_user_id")
    private User accusedUser;

    @Column(name = "accused_description", length = 500)
    private String accusedDescription;

    @Column(name = "incident_date")
    private LocalDate incidentDate;

    @Column(name = "incident_location", length = 200)
    private String incidentLocation;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Column(name = "resolution_remarks", columnDefinition = "TEXT")
    private String resolutionRemarks;

    /** SLA deadline. */
    @Column(name = "due_date", nullable = false)
    private Instant dueDate;

    @Builder.Default
    @Column(name = "escalation_level", nullable = false)
    private int escalationLevel = 0;

    @Builder.Default
    @Column(name = "reopen_count", nullable = false)
    private int reopenCount = 0;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    public boolean isOverdue() {
        return status != null && !status.isClosed() && dueDate != null && dueDate.isBefore(Instant.now());
    }
}
