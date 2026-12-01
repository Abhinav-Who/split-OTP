package com.splitotp.auth.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record AuthStatus(String status, String challengeId, Long expiresIn) {
    public static AuthStatus anonymous() {
        return new AuthStatus("ANONYMOUS", null, null);
    }

    public static AuthStatus pending() {
        return new AuthStatus("OTP_REQUIRED", null, null);
    }

    public static AuthStatus authenticated() {
        return new AuthStatus("AUTHENTICATED", null, null);
    }
}
