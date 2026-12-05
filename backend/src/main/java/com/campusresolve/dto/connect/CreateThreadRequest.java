package com.campusresolve.dto.connect;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Student starts an anonymous conversation with a faculty member. */
public record CreateThreadRequest(
        @NotNull(message = "Faculty is required") Long facultyId,
        @NotBlank(message = "Subject is required") @Size(max = 200) String subject,
        @NotBlank(message = "Message is required") @Size(max = 5000) String message) {
}
