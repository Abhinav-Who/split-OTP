package com.splitotp.registration;

import com.splitotp.exception.ApiException;
import com.splitotp.otp.model.OtpPolicy;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
class RegistrationLimits {
    private final Map<String, Window> windows = new HashMap<>();
    private final Clock clock;

    RegistrationLimits(Clock clock) {
        this.clock = clock;
    }

    synchronized void reserve(String address, String email, String phone) {
        Instant now = clock.instant();
        var keys = List.of("ip:" + address, "email:" + email.toLowerCase(Locale.ROOT), "phone:" + phone);
        long retryAfter = 0;
        for (String key : keys) {
            Window window = windows.get(key);
            int limit = key.startsWith("ip:") ? 12 : OtpPolicy.MAX_ISSUANCES;
            if (window != null && window.count() >= limit) {
                retryAfter = Math.max(retryAfter, OtpPolicy.secondsRemaining(now, window.end()));
            }
        }
        if (retryAfter > 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "REGISTRATION_RATE_LIMIT",
                    "Too many registration sends. Try again later.", retryAfter);
        }
        if (windows.size() >= 30_000) {
            prune();
            if (windows.size() >= 30_000) {
                throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "REGISTRATION_BUSY",
                        "Registration is busy. Try again later.");
            }
        }
        for (String key : keys) {
            windows.compute(key, (ignored, current) -> current == null || !now.isBefore(current.end())
                    ? new Window(now.plus(OtpPolicy.ISSUANCE_WINDOW), 1)
                    : new Window(current.end(), current.count() + 1));
        }
    }

    @Scheduled(fixedDelay = 60_000)
    synchronized void prune() {
        Instant now = clock.instant();
        windows.values().removeIf(window -> !now.isBefore(window.end()));
    }

    private record Window(Instant end, int count) {
    }
}
