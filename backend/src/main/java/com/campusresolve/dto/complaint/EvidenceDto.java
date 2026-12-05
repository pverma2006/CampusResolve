package com.campusresolve.dto.complaint;

import com.campusresolve.entity.Evidence;

import java.time.Instant;

public record EvidenceDto(Long id, String originalName, String contentType, long sizeBytes, Instant uploadedAt) {

    public static EvidenceDto from(Evidence e) {
        return new EvidenceDto(e.getId(), e.getOriginalName(), e.getContentType(), e.getSizeBytes(), e.getUploadedAt());
    }
}
