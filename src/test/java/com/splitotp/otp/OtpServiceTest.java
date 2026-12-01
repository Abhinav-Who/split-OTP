package com.splitotp.otp;

import com.splitotp.exception.ApiException;
import com.splitotp.notification.DeliveryException;
import com.splitotp.notification.NotificationSender;
import com.splitotp.notification.OtpDelivery;
import com.splitotp.otp.model.ChallengeStatus;
import com.splitotp.otp.model.VerificationResult;
import com.splitotp.otp.service.OtpService;
import com.splitotp.otp.service.OtpTransactions;
import com.splitotp.security.OtpGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class OtpServiceTest {
    private static final Instant EXPIRY = Instant.parse("2026-01-01T00:02:00Z");
    private final OtpTransactions transactions = mock(OtpTransactions.class);
    private final OtpGenerator generator = mock(OtpGenerator.class);
    private final NotificationSender sms = mock(NotificationSender.class);
    private final NotificationSender email = mock(NotificationSender.class);
    private final OtpService otp = new OtpService(transactions, generator, sms, email);

    @BeforeEach
    void setup() {
        when(generator.generate()).thenReturn("01239876");
        when(transactions.reserve(eq(1L), anyString(), eq("01239876")))
                .thenReturn(new OtpTransactions.Reservation("+15550100000", "student@example.test", EXPIRY));
    }

    @Test
    void sendsOnlyTheExpectedPortionToEachChannelAndActivatesAfterBoth() throws DeliveryException {
        when(transactions.finishDelivery(eq(1L), anyString(), eq(true))).thenReturn(ChallengeStatus.ACTIVE);

        var result = otp.issue(1);
        var order = inOrder(transactions, sms, email);
        order.verify(transactions).reserve(1, result.id(), "01239876");
        order.verify(sms).send(new OtpDelivery(result.id(), "+15550100000", "0123", EXPIRY));
        order.verify(email).send(new OtpDelivery(result.id(), "student@example.test", "9876", EXPIRY));
        order.verify(transactions).finishDelivery(1, result.id(), true);
    }

    @Test
    void partialFailureFinalizesAsFailed() throws DeliveryException {
        doThrow(new DeliveryException("mail rejected")).when(email).send(any());
        when(transactions.finishDelivery(eq(1L), anyString(), eq(false))).thenReturn(ChallengeStatus.DELIVERY_FAILED);

        assertThatThrownBy(() -> otp.issue(1)).isInstanceOfSatisfying(ApiException.class,
                failure -> assertThat(failure.code()).isEqualTo("DELIVERY_FAILED"));
        verify(sms).send(any());
        verify(transactions).finishDelivery(eq(1L), anyString(), eq(false));
    }

    @Test
    void challengeFromAnotherSessionDoesNotReachVerification() {
        assertThat(otp.verify(1, "expected", "other", "0123", "9876")).isEqualTo(VerificationResult.UNAVAILABLE);
        verifyNoInteractions(transactions);
    }
}
