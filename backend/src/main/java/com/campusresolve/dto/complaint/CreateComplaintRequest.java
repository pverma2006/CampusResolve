package com.campusresolve.dto.complaint;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Submitted by a STUDENT. Priority, routing, SLA due date and confidentiality are
 * decided server-side by ComplaintRoutingService - never trusted from the client.
 * departmentId defaults to the student's own department when null.
 */
public record CreateComplaintRequest(
        @NotBlank(message = "Title is required") @Size(min = 5, max = 200, message = "Title must be 5-200 characters") String title,
        @NotBlank(message = "Description is required") @Size(min = 20, max = 10000, message = "Description must be 20-10000 characters") String description,
        @NotNull(message = "Category is required") Long categoryId,
        Long departmentId,
        boolean anonymous,
        Long accusedUserId,
        @Size(max = 500) String accusedDescription,
        @PastOrPresent(message = "Incident date cannot be in the future") LocalDate incidentDate,
        @Size(max = 200) String incidentLocation) {
}
