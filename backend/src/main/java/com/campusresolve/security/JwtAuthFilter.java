package com.campusresolve.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

/**
 * Reads "Authorization: Bearer &lt;jwt&gt;", verifies it and re-loads the user so that
 * deactivated accounts and role changes take effect immediately. No token => request
 * continues unauthenticated and the entry point answers 401 for protected routes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtUtil jwtUtil;
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER)
                && SecurityContextHolder.getContext().getAuthentication() == null) {

            Optional<Claims> claims = jwtUtil.parse(header.substring(BEARER.length()).trim());
            if (claims.isEmpty()) {
                request.setAttribute(RestAuthEntryPoint.ATTR_AUTH_ERROR, "Invalid or expired token");
            } else {
                try {
                    UserPrincipal user = userDetailsService.loadUserByUsername(claims.get().getSubject());
                    if (user.isEnabled()) {
                        var auth = new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    } else {
                        request.setAttribute(RestAuthEntryPoint.ATTR_AUTH_ERROR, "Account is deactivated");
                    }
                } catch (UsernameNotFoundException e) {
                    request.setAttribute(RestAuthEntryPoint.ATTR_AUTH_ERROR, "User no longer exists");
                }
            }
        }
        chain.doFilter(request, response);
    }
}
