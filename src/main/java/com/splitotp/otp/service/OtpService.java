package com.splitotp.otp.service;

import com.splitotp.exception.ApiException;
import com.splitotp.notification.DeliveryException;
import com.splitotp.notification.NotificationSender;
import com.splitotp.notification.OtpDelivery;
import com.splitotp.otp.model.ChallengeStatus;
import com.splitotp.otp.model.OtpPolicy;
import com.splitotp.otp.model.VerificationResult;
import com.splitotp.security.OtpGenerator;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class OtpService {
    private final OtpTransactions transactions;
    private final OtpGenerator generator;
    private final NotificationSender smsSender;
    private final NotificationSender emailSender;

    public OtpService(OtpTransactions transactions, OtpGenerator generator,
                      @Qualifier("smsSender") NotificationSender smsSender,
                      @Qualifier("emailSender") NotificationSender emailSender) {
        this.transactions = transactions;
        this.generator = generator;
        this.smsSender = smsSender;
        this.emailSender = emailSender;
    }

    public IssuedChallenge issue(long userId) {
        String id = UUID.randomUUID().toString();
        String otp = generator.generate();
        var reservation = transactions.reserve(userId, id, otp);
        boolean delivered = false;
        ChallengeStatus status;
        try {
            smsSender.send(new OtpDelivery(id, reservation.phone(), otp.substring(0, OtpPolicy.PORTION_LENGTH),
                    reservation.expiresAt()));
            emailSender.send(new OtpDelivery(id, reservation.email(), otp.substring(OtpPolicy.PORTION_LENGTH),
                    reservation.expiresAt()));
            delivered = true;
        } catch (DeliveryException failure) {
            // Provider failures are reported generically after the transaction clears the MAC.
        } finally {
            status = transactions.finishDelivery(userId, id, delivered);
        }
        if (status == ChallengeStatus.EXPIRED) {
            throw new ApiException(HttpStatus.GONE, "OTP_EXPIRED", "The code expired during delivery.");
        }
        if (status == ChallengeStatus.DELIVERY_FAILED) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DELIVERY_FAILED", "We could not send both codes.");
        }
        if (status != ChallengeStatus.ACTIVE) {
            throw new ApiException(HttpStatus.CONFLICT, "OTP_UNAVAILABLE", "Request a new code.");
        }
        return new IssuedChallenge(id, reservation.expiresAt());
    }

    public VerificationResult verify(long userId, String expectedId, String submittedId, String sms, String email) {
        if (expectedId == null || !expectedId.equals(submittedId)) {
            return VerificationResult.UNAVAILABLE;
        }
        return transactions.verify(userId, submittedId, sms, email);
    }

    public Optional<Instant> activeExpiration(long userId, String challengeId) {
        return challengeId == null ? Optional.empty() : transactions.activeExpiration(userId, challengeId);
    }

    public record IssuedChallenge(String id, Instant expiresAt) {
    }
}
