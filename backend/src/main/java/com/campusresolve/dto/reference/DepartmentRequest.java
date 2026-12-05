package com.campusresolve.dto.reference;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(
        @NotBlank(message = "Code is required")
        @Pattern(regexp = "^[A-Za-z0-9]{2,20}$", message = "Code must be 2-20 letters/digits, e.g. CSE") String code,
        @NotBlank(message = "Name is required") @Size(max = 150) String name,
        @Size(max = 500) String aliases,
        Boolean active) {
}
