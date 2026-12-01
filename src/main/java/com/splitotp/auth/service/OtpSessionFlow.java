package com.splitotp.auth.service;

import com.splitotp.auth.dto.AuthStatus;
import com.splitotp.exception.ApiException;
import com.splitotp.otp.model.OtpPolicy;
import com.splitotp.otp.model.VerificationResult;
import com.splitotp.otp.service.OtpService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Clock;

@Service
public class OtpSessionFlow {
    private final AuthenticationSession sessions;
    private final OtpService otp;
    private final Clock clock;

    public OtpSessionFlow(AuthenticationSession sessions, OtpService otp, Clock clock) {
        this.sessions = sessions;
        this.otp = otp;
        this.clock = clock;
    }

    public AuthStatus issue(HttpServletRequest request, PendingAuthentication pending) {
        var previous = sessions.pending(request);
        try {
            var issued = otp.issue(pending.userId());
            sessions.setPending(request, new PendingAuthentication(pending.userId(), pending.username(), issued.id()));
            return new AuthStatus("OTP_REQUIRED", issued.id(), OtpPolicy.secondsRemaining(clock.instant(), issued.expiresAt()));
        } catch (ApiException failure) {
            boolean keepExisting = failure.status() == HttpStatus.TOO_MANY_REQUESTS
                    && previous != null && previous.userId() == pending.userId();
            if (!keepExisting) {
                sessions.setPending(request, new PendingAuthentication(pending.userId(), pending.username(), null));
            }
            throw failure;
        }
    }

    public AuthStatus status(HttpServletRequest request) {
        var pending = sessions.pending(request);
        if (pending == null) {
            return AuthStatus.anonymous();
        }
        return otp.activeExpiration(pending.userId(), pending.challengeId())
                .map(expiresAt -> new AuthStatus("OTP_REQUIRED", pending.challengeId(),
                        OtpPolicy.secondsRemaining(clock.instant(), expiresAt)))
                .orElseGet(AuthStatus::pending);
    }

    public AuthStatus resend(HttpServletRequest request) {
        return issue(request, requirePending(request));
    }

    public void verify(HttpServletRequest request, HttpServletResponse response,
                       String challengeId, String mobileOtp, String emailOtp) {
        var pending = requirePending(request);
        VerificationResult result = otp.verify(pending.userId(), pending.challengeId(), challengeId, mobileOtp, emailOtp);
        switch (result) {
            case VERIFIED -> sessions.complete(request, response, pending);
            case INCORRECT -> throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INCORRECT",
                    "The verification code was incorrect.");
            case ATTEMPTS_EXCEEDED -> throw new ApiException(HttpStatus.CONFLICT, "OTP_ATTEMPTS_EXCEEDED",
                    "The verification code was incorrect. Request a new code.");
            case EXPIRED -> throw new ApiException(HttpStatus.GONE, "OTP_EXPIRED",
                    "The code expired. Request a new one.");
            case UNAVAILABLE -> throw new ApiException(HttpStatus.CONFLICT, "OTP_UNAVAILABLE", "Request a new code.");
        }
    }

    private PendingAuthentication requirePending(HttpServletRequest request) {
        var pending = sessions.pending(request);
        if (pending == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "SIGN_IN_REQUIRED", "Sign in before verifying a code.");
        }
        return pending;
    }
}
