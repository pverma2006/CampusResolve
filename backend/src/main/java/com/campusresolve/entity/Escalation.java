package com.campusresolve.entity;

import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.entity.enums.EscalationTrigger;
import com.campusresolve.entity.enums.RoutingTarget;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "escalations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Escalation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @Column(name = "from_level", nullable = false)
    private int fromLevel;

    @Column(name = "to_level", nullable = false)
    private int toLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_status", nullable = false, length = 20)
    private ComplaintStatus fromStatus;

    /** Only HOD or ADMIN are valid targets (DB CHECK). */
    @Enumerated(EnumType.STRING)
    @Column(name = "escalated_to_role", nullable = false, length = 10)
    private RoutingTarget escalatedToRole;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "escalated_to_id")
    private User escalatedTo;

    /** NULL => SYSTEM (scheduler). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "escalated_by_id")
    private User escalatedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, length = 10)
    private EscalationTrigger triggerType;

    @Column(nullable = false, length = 1000)
    private String reason;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
