package com.campusresolve.dto.notification;

import com.campusresolve.entity.Notification;
import com.campusresolve.entity.enums.NotificationType;

import java.time.Instant;

public record NotificationDto(Long id,
                              NotificationType type,
                              String title,
                              String message,
                              Long complaintId,
                              boolean read,
                              Instant createdAt) {

    /** complaint is lazy; getId() on a Hibernate proxy does not initialise it. */
    public static NotificationDto from(Notification n) {
        return new NotificationDto(n.getId(), n.getType(), n.getTitle(), n.getMessage(),
                n.getComplaint() != null ? n.getComplaint().getId() : null, n.isRead(), n.getCreatedAt());
    }
}
