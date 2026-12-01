package com.splitotp.otp.model;

public enum ChallengeStatus {
    PENDING_DELIVERY, ACTIVE, DELIVERY_FAILED, VERIFIED, EXPIRED, ATTEMPTS_EXCEEDED, INVALIDATED;

    public boolean isOpen() {
        return this == PENDING_DELIVERY || this == ACTIVE;
    }
}
