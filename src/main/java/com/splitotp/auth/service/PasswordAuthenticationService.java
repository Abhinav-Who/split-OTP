package com.splitotp.auth.service;

import com.splitotp.exception.ApiException;
import com.splitotp.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Service
public class PasswordAuthenticationService {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String dummyHash;

    public PasswordAuthenticationService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    public PendingAuthentication authenticate(String username, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalidCredentials();
        }
        var user = users.findByUsername(username).orElse(null);
        String hash = user == null ? dummyHash : user.getPasswordHash();
        if (!encoder.matches(password, hash) || user == null) {
            throw invalidCredentials();
        }
        return new PendingAuthentication(user.getId(), user.getUsername(), null);
    }

    private ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid username or password.");
    }
}
