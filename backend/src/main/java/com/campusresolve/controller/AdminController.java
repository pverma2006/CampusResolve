package com.campusresolve.controller;

import com.campusresolve.dto.audit.AuditLogDto;
import com.campusresolve.dto.common.MessageResponse;
import com.campusresolve.dto.common.PageResponse;
import com.campusresolve.dto.complaint.EscalationDto;
import com.campusresolve.dto.reference.CategoryDto;
import com.campusresolve.dto.reference.CategoryRequest;
import com.campusresolve.dto.reference.DepartmentDto;
import com.campusresolve.dto.reference.DepartmentRequest;
import com.campusresolve.dto.user.CreateUserRequest;
import com.campusresolve.dto.user.UpdateUserRequest;
import com.campusresolve.dto.user.UserDto;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.security.SecurityUtils;
import com.campusresolve.service.AdminService;
import com.campusresolve.service.EscalationScheduler;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Higher Authority: users, departments, categories, audit logs, escalations. */
@Tag(name = "Admin")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final AdminService adminService;
    private final EscalationScheduler escalationScheduler;

    @GetMapping("/users")
    public PageResponse<UserDto> users(@RequestParam(required = false) Role role,
                                       @RequestParam(required = false) Long departmentId,
                                       @RequestParam(required = false) String q,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return adminService.users(role, departmentId, q, page, size);
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public UserDto createUser(@Valid @RequestBody CreateUserRequest req) {
        return adminService.createUser(req);
    }

    @PatchMapping("/users/{id}")
    public UserDto updateUser(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest req) {
        return adminService.updateUser(id, req, SecurityUtils.currentUser());
    }

    @PostMapping("/users/{id}/reset-password")
    public MessageResponse resetPassword(@PathVariable Long id) {
        adminService.resetPassword(id);
        return MessageResponse.of("Password reset to the default; the user must change it at next login");
    }

    @GetMapping("/departments")
    public List<DepartmentDto> departments() {
        return adminService.departments(false);
    }

    @PostMapping("/departments")
    @ResponseStatus(HttpStatus.CREATED)
    public DepartmentDto createDepartment(@Valid @RequestBody DepartmentRequest req) {
        return adminService.saveDepartment(null, req);
    }

    @PutMapping("/departments/{id}")
    public DepartmentDto updateDepartment(@PathVariable Long id, @Valid @RequestBody DepartmentRequest req) {
        return adminService.saveDepartment(id, req);
    }

    @GetMapping("/categories")
    public List<CategoryDto> categories() {
        return adminService.categories(false, true);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryDto createCategory(@Valid @RequestBody CategoryRequest req) {
        return adminService.saveCategory(null, req);
    }

    @PutMapping("/categories/{id}")
    public CategoryDto updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryRequest req) {
        return adminService.saveCategory(id, req);
    }

    @GetMapping("/audit-logs")
    public PageResponse<AuditLogDto> auditLogs(@RequestParam(required = false) String action,
                                               @RequestParam(required = false) String entityType,
                                               @RequestParam(required = false) Long entityId,
                                               @RequestParam(required = false) Long actorId,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "50") int size) {
        return adminService.auditLogs(action, entityType, entityId, actorId, page, size);
    }

    @GetMapping("/escalations")
    public PageResponse<EscalationDto> escalations(@RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return adminService.escalations(page, size);
    }

    /** Runs the auto-escalation job immediately (handy for demos and testing). */
    @PostMapping("/escalations/run")
    public MessageResponse runEscalation() {
        return MessageResponse.of(escalationScheduler.runNow() + " complaint(s) escalated");
    }
}
