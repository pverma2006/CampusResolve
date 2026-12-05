package com.campusresolve.dto.user;

import com.campusresolve.entity.enums.Role;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Partial update - null fields are left unchanged. */
public record UpdateUserRequest(
        @Size(max = 150) String fullName,
        @Pattern(regexp = "^$|^[+]?[0-9][0-9 \\-]{6,18}$", message = "Enter a valid mobile number") String mobileNo,
        Role role,
        Long departmentId,
        @Size(max = 100) String designation,
        Boolean active) {
}
