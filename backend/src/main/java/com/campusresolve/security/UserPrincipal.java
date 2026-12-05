package com.campusresolve.security;

import com.campusresolve.entity.User;
import com.campusresolve.entity.enums.Role;
import lombok.Getter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Authenticated user held in the SecurityContext. Immutable snapshot of the
 * fields the API needs, so services never touch a detached / lazy User entity.
 */
@Getter
public class UserPrincipal implements UserDetails {

    private final Long id;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final Role role;
    private final Long departmentId;
    private final boolean active;
    private final boolean mustChangePassword;
    private final List<GrantedAuthority> authorities;

    public UserPrincipal(Long id, String email, String fullName, String passwordHash, Role role,
                         Long departmentId, boolean active, boolean mustChangePassword) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.role = role;
        this.departmentId = departmentId;
        this.active = active;
        this.mustChangePassword = mustChangePassword;
        this.authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /** Caller must have the department loaded (UserRepository fetches it via @EntityGraph). */
    public static UserPrincipal from(User u) {
        return new UserPrincipal(
                u.getId(), u.getEmail(), u.getFullName(), u.getPasswordHash(), u.getRole(),
                u.getDepartment() != null ? u.getDepartment().getId() : null,
                u.isActive(), u.isMustChangePassword());
    }

    public boolean hasRole(Role r) {
        return role == r;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return active;
    }
}
