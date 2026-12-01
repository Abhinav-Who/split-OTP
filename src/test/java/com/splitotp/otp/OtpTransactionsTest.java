package com.splitotp.otp;

import com.splitotp.exception.ApiException;
import com.splitotp.otp.entity.OtpChallenge;
import com.splitotp.otp.model.ChallengeStatus;
import com.splitotp.otp.model.VerificationResult;
import com.splitotp.otp.repository.OtpChallengeRepository;
import com.splitotp.otp.service.OtpTransactions;
import com.splitotp.security.OtpHasher;
import com.splitotp.user.entity.User;
import com.splitotp.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OtpTransactionsTest {
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    private static final String NEXT_ID = "00000000-0000-0000-0000-000000000002";
    private static final Instant CREATED = Instant.parse("2026-01-01T00:00:00Z");
    private final User user = new User("student", "hash", "student@example.test", "+15550100000");
    private final UserRepository users = mock(UserRepository.class);
    private final OtpChallengeRepository challenges = mock(OtpChallengeRepository.class);
    private final Clock clock = mock(Clock.class);
    private final OtpHasher hasher = new OtpHasher("AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
    private final OtpTransactions transactions = new OtpTransactions(users, challenges, hasher, clock);

    @BeforeEach
    void setup() {
        when(users.lockById(1)).thenReturn(Optional.of(user));
        when(clock.instant()).thenReturn(CREATED);
    }

    @ParameterizedTest
    @CsvSource({"1111,9876", "0123,1111", "9876,0123", "ab12,9876", "123,9876", "'',9876", ",9876"})
    void rejectsBadPairsAndCountsAttempt(String sms, String email) {
        var challenge = activeChallenge();
        assertThat(transactions.verify(1, ID, sms, email)).isEqualTo(VerificationResult.INCORRECT);
        assertThat(challenge.getFailedAttempts()).isEqualTo(1);
    }

    @Test
    void consumesOnFinalAllowedAttemptAndRejectsReplay() {
        var challenge = activeChallenge();
        transactions.verify(1, ID, "0000", "0000");
        transactions.verify(1, ID, "0000", "0000");
        assertThat(transactions.verify(1, ID, "0123", "9876")).isEqualTo(VerificationResult.VERIFIED);
        assertThat(transactions.verify(1, ID, "0123", "9876")).isEqualTo(VerificationResult.UNAVAILABLE);
        assertThat(challenge.getOtpMac()).isNull();
    }

    @Test
    void thirdIncorrectAttemptClearsMac() {
        var challenge = activeChallenge();
        transactions.verify(1, ID, "0000", "0000");
        transactions.verify(1, ID, "0000", "0000");
        assertThat(transactions.verify(1, ID, "0000", "0000")).isEqualTo(VerificationResult.ATTEMPTS_EXCEEDED);
        assertThat(challenge.getStatus()).isEqualTo(ChallengeStatus.ATTEMPTS_EXCEEDED);
        assertThat(challenge.getOtpMac()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"119999999,VERIFIED", "120000000,EXPIRED", "120000001,EXPIRED"})
    void honorsExactExpirationBoundary(long elapsedMicros, VerificationResult result) {
        activeChallenge();
        when(clock.instant()).thenReturn(CREATED.plusNanos(elapsedMicros * 1000));
        assertThat(transactions.verify(1, ID, "0123", "9876")).isEqualTo(result);
    }

    @Test
    void verifiesOwnershipAndRejectsWhileDeliveryIsPending() {
        when(users.lockById(2)).thenReturn(Optional.of(user));
        var challenge = savedChallenge(CREATED);
        assertThat(transactions.verify(2, ID, "0123", "9876")).isEqualTo(VerificationResult.UNAVAILABLE);
        assertThat(transactions.verify(1, ID, "0123", "9876")).isEqualTo(VerificationResult.UNAVAILABLE);
        assertThat(challenge.getFailedAttempts()).isZero();
        assertThat(transactions.finishDelivery(1, ID, true)).isEqualTo(ChallengeStatus.ACTIVE);
    }

    @Test
    void invalidatesPriorChallengeAtCooldownBoundaryAndIgnoresLateResponse() {
        var challenge = savedChallenge(CREATED);
        when(challenges.findByUser_IdAndCreatedAtAfterOrderByCreatedAtAsc(eq(1L), any()))
                .thenReturn(List.of(challenge));
        when(challenges.findByUser_IdAndStatusIn(eq(1L), any())).thenReturn(List.of(challenge));
        when(clock.instant()).thenReturn(CREATED.plusSeconds(29));

        assertThatThrownBy(() -> transactions.reserve(1, NEXT_ID, "12345678"))
                .isInstanceOfSatisfying(ApiException.class, failure -> assertThat(failure.retryAfter()).isEqualTo(1));
        assertThat(challenge.getStatus()).isEqualTo(ChallengeStatus.PENDING_DELIVERY);

        when(clock.instant()).thenReturn(CREATED.plusSeconds(30));
        transactions.reserve(1, NEXT_ID, "12345678");

        assertThat(transactions.finishDelivery(1, ID, true)).isEqualTo(ChallengeStatus.INVALIDATED);
        assertThat(challenge.getOtpMac()).isNull();
    }

    @Test
    void rollingWindowOpensAtExactCutoff() {
        var first = savedChallenge(CREATED);
        var second = new OtpChallenge(NEXT_ID, user, new byte[32], CREATED.plusSeconds(30), CREATED.plusSeconds(150));
        var third = new OtpChallenge(NEXT_ID, user, new byte[32], CREATED.plusSeconds(60), CREATED.plusSeconds(180));
        when(clock.instant()).thenReturn(CREATED.plusSeconds(599));
        when(challenges.findByUser_IdAndCreatedAtAfterOrderByCreatedAtAsc(1, CREATED.minusSeconds(1)))
                .thenReturn(List.of(first, second, third));

        assertThatThrownBy(() -> transactions.reserve(1, NEXT_ID, "12345678"))
                .isInstanceOfSatisfying(ApiException.class, failure -> assertThat(failure.retryAfter()).isEqualTo(1));

        when(clock.instant()).thenReturn(CREATED.plusSeconds(600));
        when(challenges.findByUser_IdAndCreatedAtAfterOrderByCreatedAtAsc(1, CREATED)).thenReturn(List.of(second, third));
        transactions.reserve(1, NEXT_ID, "12345678");
        verify(challenges).prune(1, CREATED);
    }

    @Test
    void failedAndExpiredDeliveriesClearMac() {
        var failed = savedChallenge(CREATED);
        assertThat(transactions.finishDelivery(1, ID, false)).isEqualTo(ChallengeStatus.DELIVERY_FAILED);
        assertThat(failed.getOtpMac()).isNull();

        var expired = savedChallenge(CREATED);
        when(clock.instant()).thenReturn(CREATED.plusSeconds(120));
        assertThat(transactions.finishDelivery(1, ID, true)).isEqualTo(ChallengeStatus.EXPIRED);
        assertThat(expired.getOtpMac()).isNull();
    }

    private OtpChallenge activeChallenge() {
        var challenge = savedChallenge(CREATED);
        challenge.activate();
        return challenge;
    }

    private OtpChallenge savedChallenge(Instant created) {
        var challenge = new OtpChallenge(ID, user, hasher.hash(1, ID, "01239876"), created, created.plusSeconds(120));
        when(challenges.findByIdAndUser_Id(ID, 1)).thenReturn(Optional.of(challenge));
        return challenge;
    }
}
