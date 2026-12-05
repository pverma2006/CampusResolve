package com.campusresolve.dto.user;

import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.Role;

/** Minimal staff card for pickers (assign ticket, Faculty Connect). No email / mobile. */
public record StaffLookupDto(Long id, String fullName, Role role, String designation, String departmentCode) {

    public static StaffLookupDto from(User u) {
        return new StaffLookupDto(u.getId(), u.getFullName(), u.getRole(), u.getDesignation(),
                u.getDepartment() != null ? u.getDepartment().getCode() : null);
    }
}
