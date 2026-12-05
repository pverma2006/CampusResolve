package com.campusresolve.dto.reference;

import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.RoutingTarget;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @NotBlank(message = "Name is required") @Size(max = 100) String name,
        @Size(max = 500) String description,
        @NotNull(message = "Default priority is required") Priority defaultPriority,
        @NotNull(message = "SLA hours is required") @Min(1) @Max(720) Integer slaHours,
        @NotNull(message = "Routing target is required") RoutingTarget routingTarget,
        Boolean confidential,
        @Size(max = 1000) String keywords,
        Boolean active) {

    /** Mirrors DB chk_complaints_critical: CRITICAL must go straight to ADMIN and be confidential. */
    @JsonIgnore
    @AssertTrue(message = "CRITICAL categories must route to ADMIN and be confidential")
    public boolean isCriticalRoutedToAdmin() {
        return defaultPriority != Priority.CRITICAL
                || (routingTarget == RoutingTarget.ADMIN && Boolean.TRUE.equals(confidential));
    }
}
