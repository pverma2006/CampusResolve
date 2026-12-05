package com.campusresolve.dto.complaint;

import com.campusresolve.entity.Escalation;
import com.campusresolve.entity.enums.ComplaintStatus;
import com.campusresolve.entity.enums.EscalationTrigger;
import com.campusresolve.entity.enums.RoutingTarget;

import java.time.Instant;

public record EscalationDto(Long id,
                            Long complaintId,
                            String ticketNo,
                            int fromLevel,
                            int toLevel,
                            ComplaintStatus fromStatus,
                            RoutingTarget escalatedToRole,
                            String escalatedToName,
                            String escalatedByName,
                            EscalationTrigger triggerType,
                            String reason,
                            Instant createdAt) {

    /** Call inside a transaction; complaint / users are lazy. */
    public static EscalationDto from(Escalation e) {
        return new EscalationDto(e.getId(), e.getComplaint().getId(), e.getComplaint().getTicketNo(),
                e.getFromLevel(), e.getToLevel(), e.getFromStatus(), e.getEscalatedToRole(),
                e.getEscalatedTo() != null ? e.getEscalatedTo().getFullName() : null,
                e.getEscalatedBy() != null ? e.getEscalatedBy().getFullName() : "System",
                e.getTriggerType(), e.getReason(), e.getCreatedAt());
    }
}
