package com.splitotp.otp.service;

import com.splitotp.exception.ApiException;
import com.splitotp.otp.entity.OtpChallenge;
import com.splitotp.otp.model.ChallengeStatus;
import com.splitotp.otp.model.OtpPolicy;
import com.splitotp.otp.model.VerificationResult;
import com.splitotp.otp.repository.OtpChallengeRepository;
import com.splitotp.security.OtpHasher;
import com.splitotp.user.entity.User;
import com.splitotp.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
public class OtpTransactions {
    private static final List<ChallengeStatus> OPEN_STATUSES =
            List.of(ChallengeStatus.ACTIVE, ChallengeStatus.PENDING_DELIVERY);

    private final UserRepository users;
    private final OtpChallengeRepository challenges;
    private final OtpHasher hasher;
    private final Clock clock;

    public OtpTransactions(UserRepository users, OtpChallengeRepository challenges, OtpHasher hasher, Clock clock) {
        this.users = users;
        this.challenges = challenges;
        this.hasher = hasher;
        this.clock = clock;
    }

    @Transactional
    public Reservation reserve(long userId, String challengeId, String otp) {
        User user = lockUser(userId);
        Instant now = now();
        Instant cutoff = now.minus(OtpPolicy.ISSUANCE_WINDOW);
        var recent = challenges.findByUser_IdAndCreatedAtAfterOrderByCreatedAtAsc(userId, cutoff);
        checkIssuanceLimits(recent, now);

        challenges.prune(userId, cutoff);
        for (var challenge : challenges.findByUser_IdAndStatusIn(userId, OPEN_STATUSES)) {
            challenge.finish(now.isBefore(challenge.getExpiresAt())
                    ? ChallengeStatus.INVALIDATED : ChallengeStatus.EXPIRED);
        }

        Instant expiresAt = now.plus(OtpPolicy.LIFETIME);
        byte[] mac = hasher.hash(userId, challengeId, otp);
        challenges.save(new OtpChallenge(challengeId, user, mac, now, expiresAt));
        return new Reservation(user.getPhoneNumber(), user.getEmail(), expiresAt);
    }

    @Transactional
    public ChallengeStatus finishDelivery(long userId, String challengeId, boolean delivered) {
        lockUser(userId);
        var challenge = challenges.findByIdAndUser_Id(challengeId, userId).orElse(null);
        if (challenge == null) {
            return ChallengeStatus.INVALIDATED;
        }
        if (challenge.getStatus() != ChallengeStatus.PENDING_DELIVERY) {
            return challenge.getStatus();
        }
        if (!now().isBefore(challenge.getExpiresAt())) {
            challenge.finish(ChallengeStatus.EXPIRED);
        } else if (delivered) {
            challenge.activate();
        } else {
            challenge.finish(ChallengeStatus.DELIVERY_FAILED);
        }
        return challenge.getStatus();
    }

    @Transactional
    public VerificationResult verify(long userId, String challengeId, String sms, String email) {
        lockUser(userId);
        var challenge = challenges.findByIdAndUser_Id(challengeId, userId).orElse(null);
        if (challenge == null) {
            return VerificationResult.UNAVAILABLE;
        }
        if (challenge.getStatus() == ChallengeStatus.EXPIRED) {
            return VerificationResult.EXPIRED;
        }
        if (!challenge.getStatus().isOpen()) {
            return VerificationResult.UNAVAILABLE;
        }
        if (!now().isBefore(challenge.getExpiresAt())) {
            challenge.finish(ChallengeStatus.EXPIRED);
            return VerificationResult.EXPIRED;
        }
        if (challenge.getStatus() != ChallengeStatus.ACTIVE) {
            return VerificationResult.UNAVAILABLE;
        }
        if (OtpPolicy.validPortion(sms) && OtpPolicy.validPortion(email)
                && hasher.matches(challenge.getOtpMac(), userId, challengeId, sms + email)) {
            challenge.finish(ChallengeStatus.VERIFIED);
            return VerificationResult.VERIFIED;
        }
        if (challenge.recordFailedAttempt() >= OtpPolicy.MAX_ATTEMPTS) {
            challenge.finish(ChallengeStatus.ATTEMPTS_EXCEEDED);
            return VerificationResult.ATTEMPTS_EXCEEDED;
        }
        return VerificationResult.INCORRECT;
    }

    @Transactional
    public void maintain(long userId) {
        if (users.lockById(userId).isEmpty()) {
            return;
        }
        Instant now = now();
        challenges.prune(userId, now.minus(OtpPolicy.ISSUANCE_WINDOW));
        for (var challenge : challenges.findByUser_IdAndStatusInAndExpiresAtLessThanEqual(
                userId, OPEN_STATUSES, now)) {
            challenge.finish(ChallengeStatus.EXPIRED);
        }
    }

    @Transactional(readOnly = true)
    public Optional<Instant> activeExpiration(long userId, String challengeId) {
        return challenges.findByIdAndUser_Id(challengeId, userId)
                .filter(challenge -> challenge.getStatus() == ChallengeStatus.ACTIVE)
                .map(OtpChallenge::getExpiresAt)
                .filter(expiresAt -> now().isBefore(expiresAt));
    }

    private User lockUser(long userId) {
        return users.lockById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "SIGN_IN_REQUIRED", "Sign in again to continue."));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private void checkIssuanceLimits(List<OtpChallenge> recent, Instant now) {
        if (recent.isEmpty()) {
            return;
        }
        Instant afterCooldown = recent.get(recent.size() - 1).getCreatedAt().plus(OtpPolicy.COOLDOWN);
        Instant allowedAt = afterCooldown;
        if (recent.size() >= OtpPolicy.MAX_ISSUANCES) {
            Instant afterWindow = recent.get(recent.size() - OtpPolicy.MAX_ISSUANCES)
                    .getCreatedAt().plus(OtpPolicy.ISSUANCE_WINDOW);
            if (afterWindow.isAfter(allowedAt)) {
                allowedAt = afterWindow;
            }
        }
        if (now.isBefore(allowedAt)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "OTP_RATE_LIMIT",
                    "Please wait before requesting another code.", OtpPolicy.secondsRemaining(now, allowedAt));
        }
    }

    public record Reservation(String phone, String email, Instant expiresAt) {
    }
}
