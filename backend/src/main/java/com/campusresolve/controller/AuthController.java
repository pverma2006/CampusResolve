package com.campusresolve.controller;

import com.campusresolve.dto.auth.AuthResponse;
import com.campusresolve.dto.auth.ChangePasswordRequest;
import com.campusresolve.dto.auth.LoginRequest;
import com.campusresolve.dto.auth.RegisterRequest;
import com.campusresolve.dto.common.MessageResponse;
import com.campusresolve.dto.user.UserDto;
import com.campusresolve.security.SecurityUtils;
import com.campusresolve.service.AuthService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Auth")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    /** Public student self-registration. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody RegisterRequest req) {
        return authService.register(req);
    }

    @GetMapping("/me")
    public UserDto me() {
        return authService.me(SecurityUtils.currentUser());
    }

    @PostMapping("/change-password")
    public MessageResponse changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        authService.changePassword(req, SecurityUtils.currentUser());
        return MessageResponse.of("Password changed");
    }
}
