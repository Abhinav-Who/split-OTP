package com.splitotp.auth.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.stereotype.Component;

@Component
public class AuthenticationSession {
    private static final String PENDING = AuthenticationSession.class.getName() + ".pending";

    private final SecurityContextRepository contexts;
    private final SessionAuthenticationStrategy sessionStrategy;

    public AuthenticationSession(SecurityContextRepository contexts, SessionAuthenticationStrategy sessionStrategy) {
        this.contexts = contexts;
        this.sessionStrategy = sessionStrategy;
    }

    public PendingAuthentication pending(HttpServletRequest request) {
        var session = request.getSession(false);
        return session == null ? null : (PendingAuthentication) session.getAttribute(PENDING);
    }

    public void setPending(HttpServletRequest request, PendingAuthentication pending) {
        request.getSession().setAttribute(PENDING, pending);
    }

    public void complete(HttpServletRequest request, HttpServletResponse response, PendingAuthentication pending) {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                pending.username(), null, AuthorityUtils.createAuthorityList("ROLE_USER"));
        sessionStrategy.onAuthentication(authentication, request, response);
        request.getSession().removeAttribute(PENDING);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }
}
