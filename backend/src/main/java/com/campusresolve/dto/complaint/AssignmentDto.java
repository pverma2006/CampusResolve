package com.campusresolve.dto.complaint;

import com.campusresolve.entity.Assignment;

import java.time.Instant;

public record AssignmentDto(Long id,
                            Long assignedToId,
                            String assignedToName,
                            String assignedByName,
                            String note,
                            boolean active,
                            Instant assignedAt,
                            Instant releasedAt) {

    public static AssignmentDto from(Assignment a) {
        return new AssignmentDto(a.getId(), a.getAssignedTo().getId(), a.getAssignedTo().getFullName(),
                a.getAssignedBy() != null ? a.getAssignedBy().getFullName() : "System",
                a.getNote(), a.isActive(), a.getAssignedAt(), a.getReleasedAt());
    }
}
