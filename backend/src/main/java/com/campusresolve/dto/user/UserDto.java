package com.campusresolve.dto.user;

import com.campusresolve.entity.Department;
import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.Role;

import java.time.Instant;

/** Full user view - for the user themself and for ADMIN / HOD management screens only. */
public record UserDto(Long id,
                      String fullName,
                      String email,
                      String rollNo,
                      String mobileNo,
                      Role role,
                      Long departmentId,
                      String departmentCode,
                      String departmentName,
                      String designation,
                      boolean active,
                      boolean mustChangePassword,
                      Instant lastLoginAt,
                      Instant createdAt) {

    /** Call inside a transaction (department is lazy). */
    public static UserDto from(User u) {
        Department d = u.getDepartment();
        return new UserDto(u.getId(), u.getFullName(), u.getEmail(), u.getRollNo(), u.getMobileNo(), u.getRole(),
                d != null ? d.getId() : null, d != null ? d.getCode() : null, d != null ? d.getName() : null,
                u.getDesignation(), u.isActive(), u.isMustChangePassword(), u.getLastLoginAt(), u.getCreatedAt());
    }
}
