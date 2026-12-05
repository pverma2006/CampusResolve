package com.campusresolve.dto.connect;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendMessageRequest(
        @NotBlank(message = "Message cannot be empty") @Size(max = 5000) String body) {
}
