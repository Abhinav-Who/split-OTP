package com.splitotp.notification;

import java.time.Instant;

public record OtpDelivery(String challengeId, String destination, String portion, Instant expiresAt) {
    @Override
    public String toString() {
        return "OtpDelivery[challengeId=" + challengeId + "]";
    }
}
