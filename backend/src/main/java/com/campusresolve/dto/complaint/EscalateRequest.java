package com.campusresolve.dto.complaint;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EscalateRequest(
        @NotBlank(message = "Escalation reason is required") @Size(max = 1000) String reason) {
}
