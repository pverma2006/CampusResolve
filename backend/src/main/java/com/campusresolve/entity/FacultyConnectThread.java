package com.campusresolve.entity;

import com.campusresolve.entity.enums.ThreadStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/** Anonymous student-faculty conversation. The student reference must never reach faculty-facing DTOs. */
@Entity
@Table(name = "faculty_connect_threads")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FacultyConnectThread {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private User student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "faculty_id", nullable = false)
    private User faculty;

    /** Random per-thread alias shown to faculty, e.g. "Student #7F3A". */
    @Column(name = "student_alias", nullable = false, length = 40)
    private String studentAlias;

    @Column(nullable = false, length = 200)
    private String subject;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ThreadStatus status = ThreadStatus.OPEN;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_message_at", nullable = false)
    private Instant lastMessageAt;
}
