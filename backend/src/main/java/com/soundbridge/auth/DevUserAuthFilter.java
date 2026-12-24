package com.soundbridge.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * TEMPORARY. Reads a dev header to identify the "logged in" SoundBridge user
 * so the OAuth2 linking flow can be built/tested before real user accounts exist.
 * Replace with a proper session/JWT-based filter in the user-accounts step.
 */
public class DevUserAuthFilter extends OncePerRequestFilter {

    private static final String HEADER = "X-Debug-User-Id";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String userId = request.getHeader(HEADER);
        if ((userId == null || userId.isBlank()) && request.getCookies() != null) {
            // Full-page navigations (the OAuth redirects) can't send headers, so also accept a cookie.
            for (Cookie c : request.getCookies()) {
                if (HEADER.equals(c.getName())) {
                    userId = c.getValue();
                }
            }
        }
        if (userId != null && !userId.isBlank() && SecurityContextHolder.getContext().getAuthentication() == null) {
            var auth = new UsernamePasswordAuthenticationToken(
                    userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
            SecurityContextHolder.getContext().setAuthentication(auth);
        }
        chain.doFilter(request, response);
    }
}