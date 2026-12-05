package com.campusresolve.controller;

import com.campusresolve.dto.reference.CategoryDto;
import com.campusresolve.dto.reference.DepartmentDto;
import com.campusresolve.dto.user.StaffLookupDto;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.repository.UserRepository;
import com.campusresolve.security.SecurityUtils;
import com.campusresolve.security.UserPrincipal;
import com.campusresolve.service.AdminService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Reference data. GET /api/departments and /api/categories are public (registration form). */
@Tag(name = "Reference data")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReferenceController {

    private final AdminService adminService;
    private final UserRepository userRepository;

    @GetMapping("/departments")
    public List<DepartmentDto> departments() {
        return adminService.departments(true);
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return adminService.categories(true, false);
    }

    /** Faculty + HOD of a department (defaults to the caller's). Used by Faculty Connect. */
    @GetMapping("/staff/faculty")
    @Transactional(readOnly = true)
    public List<StaffLookupDto> faculty(@RequestParam(required = false) Long departmentId) {
        UserPrincipal me = SecurityUtils.currentUser();
        Long dept = departmentId != null ? departmentId : me.getDepartmentId();
        if (dept == null) return List.of();
        return userRepository.findByRoleInAndDepartment_IdAndActiveTrueOrderByFullNameAsc(
                        List.of(Role.FACULTY, Role.HOD), dept)
                .stream().map(StaffLookupDto::from).toList();
    }
}
