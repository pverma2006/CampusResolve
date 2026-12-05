package com.campusresolve.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Public self-registration - always creates a STUDENT. */
public record RegisterRequest(
        @NotBlank(message = "Name is required") @Size(max = 150) String fullName,
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email") @Size(max = 190) String email,
        @NotBlank(message = "Roll number is required") @Size(max = 50) String rollNo,
        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = "^[+]?[0-9][0-9 \\-]{6,18}$", message = "Enter a valid mobile number") String mobileNo,
        @NotNull(message = "Branch / department is required") Long departmentId,
        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be 8-72 characters") String password) {
}
