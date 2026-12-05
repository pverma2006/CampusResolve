package com.campusresolve.dto.audit;

import com.campusresolve.entity.AuditLog;

import java.time.Instant;

public record AuditLogDto(Long id,
                          Long actorId,
                          String actorEmail,
                          String actorRole,
                          String action,
                          String entityType,
                          Long entityId,
                          String details,
                          String ipAddress,
                          Instant createdAt) {

    public static AuditLogDto from(AuditLog a) {
        return new AuditLogDto(a.getId(), a.getActorId(), a.getActorEmail(), a.getActorRole(), a.getAction(),
                a.getEntityType(), a.getEntityId(), a.getDetails(), a.getIpAddress(), a.getCreatedAt());
    }
}
