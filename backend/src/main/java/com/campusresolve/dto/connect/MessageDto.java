package com.campusresolve.dto.connect;

import com.campusresolve.entity.FacultyConnectMessage;
import com.campusresolve.entity.enums.SenderSide;

import java.time.Instant;

public record MessageDto(Long id, SenderSide senderSide, boolean mine, String body, Instant createdAt, Instant readAt) {

    public static MessageDto from(FacultyConnectMessage m, SenderSide viewerSide) {
        return new MessageDto(m.getId(), m.getSenderSide(), m.getSenderSide() == viewerSide,
                m.getBody(), m.getCreatedAt(), m.getReadAt());
    }
}
