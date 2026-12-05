package com.campusresolve.dto.complaint;

import com.campusresolve.entity.enums.ComplaintStatus;

import java.time.Instant;

/** actorName is "System", the staff name, or "You" / "Student" for the complainant's own entries. */
public record HistoryDto(Long id,
                         String actorName,
                         String actorRole,
                         ComplaintStatus oldStatus,
                         ComplaintStatus newStatus,
                         String remark,
                         boolean internal,
                         Instant createdAt) {
}
