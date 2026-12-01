package com.splitotp.otp.entity;

import com.splitotp.otp.model.ChallengeStatus;
import com.splitotp.user.entity.User;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;

import java.sql.Types;
import java.time.Instant;

@Entity
@Table(name = "otp_challenges")
public class OtpChallenge {
    @Id
    @JdbcTypeCode(Types.CHAR)
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @JdbcTypeCode(Types.BINARY)
    @Column(name = "otp_mac", length = 32)
    private byte[] otpMac;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(Types.VARCHAR)
    @Column(nullable = false, length = 30)
    private ChallengeStatus status;

    protected OtpChallenge() {
    }

    public OtpChallenge(String id, User user, byte[] otpMac, Instant createdAt, Instant expiresAt) {
        this.id = id;
        this.user = user;
        this.otpMac = otpMac.clone();
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.status = ChallengeStatus.PENDING_DELIVERY;
    }

    public String getId() { return id; }

    public long getUserId() { return user.getId(); }

    public byte[] getOtpMac() { return otpMac == null ? null : otpMac.clone(); }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getExpiresAt() { return expiresAt; }

    public int getFailedAttempts() { return failedAttempts; }

    public ChallengeStatus getStatus() { return status; }

    public void activate() {
        status = ChallengeStatus.ACTIVE;
    }

    public void finish(ChallengeStatus terminalStatus) {
        if (terminalStatus.isOpen()) {
            throw new IllegalArgumentException("A terminal challenge status is required");
        }
        status = terminalStatus;
        otpMac = null;
    }

    public int recordFailedAttempt() {
        return ++failedAttempts;
    }
}
