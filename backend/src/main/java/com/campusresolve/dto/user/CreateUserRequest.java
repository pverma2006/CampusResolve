package com.campusresolve.dto.user;

import com.campusresolve.entity.enums.Role;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** ADMIN creates any role. Password optional - falls back to the configured default and forces a change. */
public record CreateUserRequest(
        @NotBlank(message = "Name is required") @Size(max = 150) String fullName,
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email") @Size(max = 190) String email,
        @NotNull(message = "Role is required") Role role,
        Long departmentId,
        @Size(max = 100) String designation,
        @Size(max = 50) String rollNo,
        @Pattern(regexp = "^$|^[+]?[0-9][0-9 \\-]{6,18}$", message = "Enter a valid mobile number") String mobileNo,
        @Size(min = 8, max = 72, message = "Password must be 8-72 characters") String password) {

    @JsonIgnore
    @AssertTrue(message = "Roll number is required for students")
    public boolean isRollNoPresentForStudent() {
        return role != Role.STUDENT || (rollNo != null && !rollNo.isBlank());
    }

    @JsonIgnore
    @AssertTrue(message = "Department is required for students, faculty and HODs")
    public boolean isDepartmentPresentForNonAdmin() {
        return role == null || role == Role.ADMIN || departmentId != null;
    }
}
