package com.campusresolve.dto.connect;

import com.campusresolve.entity.enums.ThreadStatus;

import java.time.Instant;

/**
 * counterpartName = faculty name for the student, or the random alias (e.g. "Student #7F3A")
 * for the faculty. Never contains a student id, name, roll no or email on the faculty side.
 */
public record ThreadDto(Long id,
                        String subject,
                        ThreadStatus status,
                        String counterpartName,
                        String counterpartDesignation,
                        long unreadCount,
                        Instant createdAt,
                        Instant lastMessageAt) {
}
