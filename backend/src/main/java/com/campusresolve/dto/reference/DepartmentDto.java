package com.campusresolve.dto.reference;

import com.campusresolve.entity.Department;

public record DepartmentDto(Long id, String code, String name, String aliases, boolean active) {

    public static DepartmentDto from(Department d) {
        return new DepartmentDto(d.getId(), d.getCode(), d.getName(), d.getAliases(), d.isActive());
    }
}
