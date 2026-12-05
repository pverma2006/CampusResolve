package com.campusresolve.service;

import com.campusresolve.dto.audit.AuditLogDto;
import com.campusresolve.dto.common.PageResponse;
import com.campusresolve.dto.complaint.EscalationDto;
import com.campusresolve.dto.reference.CategoryDto;
import com.campusresolve.dto.reference.CategoryRequest;
import com.campusresolve.dto.reference.DepartmentDto;
import com.campusresolve.dto.reference.DepartmentRequest;
import com.campusresolve.dto.user.CreateUserRequest;
import com.campusresolve.dto.user.UpdateUserRequest;
import com.campusresolve.dto.user.UserDto;
import com.campusresolve.entity.ComplaintCategory;
import com.campusresolve.entity.Department;
import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.Priority;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.entity.enums.RoutingTarget;
import com.campusresolve.exception.ApiException;
import com.campusresolve.repository.AuditLogRepository;
import com.campusresolve.repository.ComplaintCategoryRepository;
import com.campusresolve.repository.DepartmentRepository;
import com.campusresolve.repository.EscalationRepository;
import com.campusresolve.repository.UserRepository;
import com.campusresolve.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

import static com.campusresolve.service.AuditService.kv;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final ComplaintCategoryRepository categoryRepository;
    private final AuditLogRepository auditLogRepository;
    private final EscalationRepository escalationRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Value("${app.import.default-password}")
    private String defaultPassword;

    // ------------------------------------------------------------------ users
    @Transactional(readOnly = true)
    public PageResponse<UserDto> users(Role role, Long departmentId, String q, int page, int size) {
        return PageResponse.of(userRepository.search(role, departmentId, q == null || q.isBlank() ? null : q.trim(),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("fullName"))), UserDto::from);
    }

    @Transactional
    public UserDto createUser(CreateUserRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) throw ApiException.conflict("A user with this email already exists");
        String roll = req.rollNo() == null || req.rollNo().isBlank() ? null : req.rollNo().trim().toUpperCase(Locale.ROOT);
        if (roll != null && userRepository.existsByRollNoIgnoreCase(roll)) throw ApiException.conflict("A user with this roll number already exists");
        Department dept = req.departmentId() == null ? null : departmentRepository.findById(req.departmentId())
                .orElseThrow(() -> ApiException.badRequest("Department not found"));
        if (req.role() != Role.ADMIN && dept == null) throw ApiException.badRequest("Department is required");
        boolean generated = req.password() == null || req.password().isBlank();
        User u = userRepository.save(User.builder()
                .fullName(req.fullName().trim()).email(email).role(req.role()).department(dept)
                .designation(blank(req.designation())).rollNo(req.role() == Role.STUDENT ? roll : null)
                .mobileNo(blank(req.mobileNo()))
                .passwordHash(passwordEncoder.encode(generated ? defaultPassword : req.password()))
                .mustChangePassword(generated)
                .build());
        auditService.log("USER_CREATE", "USER", u.getId(), kv("email", email, "role", req.role()));
        return UserDto.from(u);
    }

    @Transactional
    public UserDto updateUser(Long id, UpdateUserRequest req, UserPrincipal me) {
        User u = userRepository.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        boolean self = u.getId().equals(me.getId());
        if (self && Boolean.FALSE.equals(req.active())) throw ApiException.badRequest("You cannot deactivate your own account");
        if (u.getRole() == Role.ADMIN && ((req.role() != null && req.role() != Role.ADMIN) || Boolean.FALSE.equals(req.active()))
                && userRepository.countByRole(Role.ADMIN) <= 1) {
            throw ApiException.badRequest("At least one active ADMIN must remain");
        }
        if (req.fullName() != null && !req.fullName().isBlank()) u.setFullName(req.fullName().trim());
        if (req.mobileNo() != null) u.setMobileNo(blank(req.mobileNo()));
        if (req.designation() != null) u.setDesignation(blank(req.designation()));
        if (req.departmentId() != null) {
            u.setDepartment(departmentRepository.findById(req.departmentId())
                    .orElseThrow(() -> ApiException.badRequest("Department not found")));
        }
        if (req.role() != null && req.role() != u.getRole()) {
            if (req.role() == Role.STUDENT && u.getRollNo() == null) throw ApiException.badRequest("A student needs a roll number");
            if (req.role() != Role.ADMIN && u.getDepartment() == null) throw ApiException.badRequest("Department is required for this role");
            u.setRole(req.role());
        }
        if (req.active() != null) u.setActive(req.active());
        auditService.log("USER_UPDATE", "USER", u.getId(), kv("role", u.getRole(), "active", u.isActive()));
        return UserDto.from(u);
    }

    @Transactional
    public void resetPassword(Long id) {
        User u = userRepository.findById(id).orElseThrow(() -> ApiException.notFound("User not found"));
        u.setPasswordHash(passwordEncoder.encode(defaultPassword));
        u.setMustChangePassword(true);
        auditService.log("PASSWORD_RESET", "USER", u.getId(), null);
    }

    // ------------------------------------------------------------------ departments
    @Transactional(readOnly = true)
    public List<DepartmentDto> departments(boolean activeOnly) {
        return (activeOnly ? departmentRepository.findAllByActiveTrueOrderByCodeAsc() : departmentRepository.findAllByOrderByCodeAsc())
                .stream().map(DepartmentDto::from).toList();
    }

    @Transactional
    public DepartmentDto saveDepartment(Long id, DepartmentRequest req) {
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        Department d;
        if (id == null) {
            if (departmentRepository.existsByCodeIgnoreCase(code)) throw ApiException.conflict("Department code already exists");
            d = new Department();
        } else {
            d = departmentRepository.findById(id).orElseThrow(() -> ApiException.notFound("Department not found"));
            departmentRepository.findByCodeIgnoreCase(code).filter(o -> !o.getId().equals(id))
                    .ifPresent(o -> { throw ApiException.conflict("Department code already exists"); });
        }
        d.setCode(code);
        d.setName(req.name().trim());
        d.setAliases(blank(req.aliases()) == null ? null : req.aliases().trim().toUpperCase(Locale.ROOT));
        if (req.active() != null) d.setActive(req.active());
        else if (id == null) d.setActive(true);
        d = departmentRepository.save(d);
        auditService.log(id == null ? "DEPARTMENT_CREATE" : "DEPARTMENT_UPDATE", "DEPARTMENT", d.getId(), kv("code", code));
        return DepartmentDto.from(d);
    }

    // ------------------------------------------------------------------ categories
    @Transactional(readOnly = true)
    public List<CategoryDto> categories(boolean activeOnly, boolean includeKeywords) {
        return (activeOnly ? categoryRepository.findAllByActiveTrueOrderByNameAsc() : categoryRepository.findAllByOrderByNameAsc())
                .stream().map(c -> CategoryDto.from(c, includeKeywords)).toList();
    }

    @Transactional
    public CategoryDto saveCategory(Long id, CategoryRequest req) {
        ComplaintCategory c;
        if (id == null) {
            if (categoryRepository.existsByNameIgnoreCase(req.name().trim())) throw ApiException.conflict("Category already exists");
            c = new ComplaintCategory();
        } else {
            c = categoryRepository.findById(id).orElseThrow(() -> ApiException.notFound("Category not found"));
            categoryRepository.findByNameIgnoreCase(req.name().trim()).filter(o -> !o.getId().equals(id))
                    .ifPresent(o -> { throw ApiException.conflict("Category already exists"); });
        }
        boolean critical = req.defaultPriority() == Priority.CRITICAL;
        c.setName(req.name().trim());
        c.setDescription(blank(req.description()));
        c.setDefaultPriority(req.defaultPriority());
        c.setSlaHours(req.slaHours());
        c.setRoutingTarget(critical ? RoutingTarget.ADMIN : req.routingTarget());
        c.setConfidential(critical || Boolean.TRUE.equals(req.confidential()));
        c.setKeywords(blank(req.keywords()));
        if (req.active() != null) c.setActive(req.active());
        else if (id == null) c.setActive(true);
        c = categoryRepository.save(c);
        auditService.log(id == null ? "CATEGORY_CREATE" : "CATEGORY_UPDATE", "CATEGORY", c.getId(), kv("name", c.getName()));
        return CategoryDto.from(c, true);
    }

    // ------------------------------------------------------------------ oversight
    @Transactional(readOnly = true)
    public PageResponse<AuditLogDto> auditLogs(String action, String entityType, Long entityId, Long actorId, int page, int size) {
        return PageResponse.of(auditLogRepository.search(blank(action), blank(entityType), entityId, actorId,
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200))), AuditLogDto::from);
    }

    @Transactional(readOnly = true)
    public PageResponse<EscalationDto> escalations(int page, int size) {
        return PageResponse.of(escalationRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100))), EscalationDto::from);
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
