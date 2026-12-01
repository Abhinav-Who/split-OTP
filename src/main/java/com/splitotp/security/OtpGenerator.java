package com.splitotp.security;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.Locale;

@Component
public class OtpGenerator {
    private final SecureRandom random;

    public OtpGenerator() {
        this(new SecureRandom());
    }

    OtpGenerator(SecureRandom random) {
        this.random = random;
    }

    public String generate() {
        return String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000));
    }
}
