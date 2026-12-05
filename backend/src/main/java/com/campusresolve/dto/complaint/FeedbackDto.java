package com.campusresolve.dto.complaint;

import com.campusresolve.entity.Feedback;

import java.time.Instant;

public record FeedbackDto(Long id, int rating, String comments, Instant createdAt) {

    public static FeedbackDto from(Feedback f) {
        return new FeedbackDto(f.getId(), f.getRating(), f.getComments(), f.getCreatedAt());
    }
}
