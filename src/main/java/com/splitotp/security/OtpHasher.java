package com.splitotp.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;

@Component
public class OtpHasher {
    private static final String ALGORITHM = "HmacSHA256";
    private final SecretKeySpec key;

    public OtpHasher(@Value("${splitotp.hmac-key}") String encodedKey) {
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encodedKey);
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("OTP_HMAC_KEY must be base64-encoded.");
        }
        if (decoded.length < 32) {
            throw new IllegalArgumentException("OTP_HMAC_KEY must contain at least 32 random bytes.");
        }
        key = new SecretKeySpec(decoded, ALGORITHM);
    }

    public byte[] hash(long userId, String challengeId, String otp) {
        UUID id = UUID.fromString(challengeId);
        byte[] digits = otp.getBytes(StandardCharsets.US_ASCII);
        var input = ByteBuffer.allocate(3 * Long.BYTES + digits.length)
                .putLong(userId).putLong(id.getMostSignificantBits()).putLong(id.getLeastSignificantBits())
                .put(digits).array();
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return mac.doFinal(input);
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException("Could not compute OTP authentication code.", failure);
        }
    }

    public boolean matches(byte[] expected, long userId, String challengeId, String otp) {
        return expected != null && MessageDigest.isEqual(expected, hash(userId, challengeId, otp));
    }
}
