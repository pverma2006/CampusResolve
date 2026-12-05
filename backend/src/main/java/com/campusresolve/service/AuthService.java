package com.campusresolve.service;

import com.campusresolve.dto.auth.AuthResponse;
import com.campusresolve.dto.auth.ChangePasswordRequest;
import com.campusresolve.dto.auth.LoginRequest;
import com.campusresolve.dto.auth.RegisterRequest;
import com.campusresolve.dto.user.UserDto;
import com.campusresolve.entity.Department;
import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.Role;
import com.campusresolve.exception.ApiException;
import com.campusresolve.repository.DepartmentRepository;
import com.campusresolve.repository.UserRepository;
import com.campusresolve.security.JwtUtil;
import com.campusresolve.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

import static com.campusresolve.service.AuditService.kv;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final AuditService auditService;

    /** Not transactional on purpose: a failed-login audit row must survive the exception. */
    public AuthResponse login(LoginRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        Authentication auth;
        try {
            auth = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email, req.password()));
        } catch (BadCredentialsException e) {
            auditService.logAs(null, "LOGIN_FAILED", "USER", null, kv("email", email));
            throw e;
        }
        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));
        user.setLastLoginAt(Instant.now());
        userRepository.save(user);
        auditService.logAs(principal, "LOGIN", "USER", user.getId(), null);
        return AuthResponse.bearer(jwtUtil.generateToken(principal), jwtUtil.getExpirationMs(), UserDto.from(user));
    }

    @Transactional
    public AuthResponse register(RegisterRequest req) {
        String email = req.email().trim().toLowerCase(Locale.ROOT);
        String roll = req.rollNo().trim().toUpperCase(Locale.ROOT);
        Department dept = departmentRepository.findById(req.departmentId()).filter(Department::isActive)
                .orElseThrow(() -> ApiException.badRequest("Please choose a valid branch"));
        if (userRepository.existsByEmailIgnoreCase(email)) throw ApiException.conflict("An account with this email already exists");
        if (userRepository.existsByRollNoIgnoreCase(roll)) throw ApiException.conflict("An account with this roll number already exists");
        User user = userRepository.save(User.builder()
                .fullName(req.fullName().trim()).email(email).rollNo(roll).mobileNo(req.mobileNo().trim())
                .passwordHash(passwordEncoder.encode(req.password())).role(Role.STUDENT).department(dept)
                .lastLoginAt(Instant.now())
                .build());
        UserPrincipal principal = UserPrincipal.from(user);
        auditService.logAs(principal, "REGISTER", "USER", user.getId(), kv("department", dept.getCode()));
        return AuthResponse.bearer(jwtUtil.generateToken(principal), jwtUtil.getExpirationMs(), UserDto.from(user));
    }

    @Transactional(readOnly = true)
    public UserDto me(UserPrincipal me) {
        return userRepository.findById(me.getId()).map(UserDto::from)
                .orElseThrow(() -> ApiException.notFound("User not found"));
    }

    @Transactional
    public void changePassword(ChangePasswordRequest req, UserPrincipal me) {
        User user = userRepository.findById(me.getId()).orElseThrow(() -> ApiException.notFound("User not found"));
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("Current password is incorrect");
        }
        if (passwordEncoder.matches(req.newPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("New password must be different from the current one");
        }
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setMustChangePassword(false);
        auditService.log("PASSWORD_CHANGE", "USER", user.getId(), null);
    }
}
