package com.campusresolve.dto.complaint;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReopenRequest(
        @NotBlank(message = "Please explain why the complaint is being reopened") @Size(max = 2000) String reason) {
}
