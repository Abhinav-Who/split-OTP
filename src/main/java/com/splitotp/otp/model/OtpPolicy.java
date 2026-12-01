package com.splitotp.otp.model;

import java.time.Duration;
import java.time.Instant;
import java.util.regex.Pattern;

public final class OtpPolicy {
    public static final Duration LIFETIME = Duration.ofSeconds(120);
    public static final Duration COOLDOWN = Duration.ofSeconds(30);
    public static final Duration ISSUANCE_WINDOW = Duration.ofMinutes(10);
    public static final int MAX_ISSUANCES = 3;
    public static final int MAX_ATTEMPTS = 3;
    public static final int PORTION_LENGTH = 4;

    private static final Pattern PORTION = Pattern.compile("[0-9]{4}");

    private OtpPolicy() {
    }

    public static boolean validPortion(String part) {
        return part != null && PORTION.matcher(part).matches();
    }

    public static long secondsRemaining(Instant now, Instant until) {
        var duration = Duration.between(now, until);
        return duration.isNegative() ? 0 : duration.getSeconds() + (duration.getNano() == 0 ? 0 : 1);
    }
}
