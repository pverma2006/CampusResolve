package com.campusresolve.dto.auth;

import com.campusresolve.dto.user.UserDto;

public record AuthResponse(String token, String tokenType, long expiresInMs, UserDto user) {

    public static AuthResponse bearer(String token, long expiresInMs, UserDto user) {
        return new AuthResponse(token, "Bearer", expiresInMs, user);
    }
}
