package com.splitotp.auth.controller;

import com.splitotp.auth.dto.AuthStatus;
import com.splitotp.auth.dto.LoginRequest;
import com.splitotp.auth.service.AuthenticationSession;
import com.splitotp.auth.service.PasswordAuthenticationService;
import com.splitotp.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final PasswordAuthenticationService passwords;
    private final AuthenticationSession sessions;

    public AuthController(PasswordAuthenticationService passwords, AuthenticationSession sessions) {
        this.passwords = passwords;
        this.sessions = sessions;
    }

    @GetMapping("/csrf")
    Map<String, String> csrf(CsrfToken token) {
        return Map.of("headerName", token.getHeaderName(), "token", token.getToken());
    }

    @PostMapping("/login")
    AuthStatus login(@Valid @RequestBody LoginRequest credentials, HttpServletRequest request, Principal principal) {
        if (principal != null) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_AUTHENTICATED", "Log out before signing in again.");
        }
        var pending = passwords.authenticate(credentials.username(), credentials.password());
        sessions.setPending(request, pending);
        return AuthStatus.pending();
    }

    @GetMapping("/status")
    AuthStatus status(HttpServletRequest request, Principal principal) {
        if (principal != null) {
            return AuthStatus.authenticated();
        }
        return sessions.pending(request) == null ? AuthStatus.anonymous() : AuthStatus.pending();
    }
}
