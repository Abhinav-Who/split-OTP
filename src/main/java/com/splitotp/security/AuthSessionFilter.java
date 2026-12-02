package com.splitotp.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

import java.io.IOException;
import java.util.Set;

final class AuthSessionFilter extends OncePerRequestFilter {
    private static final Set<String> AUTH_POST_PATHS = Set.of(
            "/api/auth/login", "/api/auth/logout", "/api/otp/verify", "/api/otp/resend");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.startsWith("/api/registration/")
                && (!request.getMethod().equals("POST") || !AUTH_POST_PATHS.contains(path));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        var session = request.getSession(false);
        if (session == null) {
            chain.doFilter(request, response);
            return;
        }
        // Serialize login, verification and logout within this session. The database
        // user lock independently protects challenges across different sessions.
        synchronized (WebUtils.getSessionMutex(session)) {
            chain.doFilter(request, response);
        }
    }
}
