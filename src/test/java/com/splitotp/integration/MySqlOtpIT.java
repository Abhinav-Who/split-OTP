package com.splitotp.integration;

import com.splitotp.exception.ApiException;
import com.splitotp.notification.DeliveryException;
import com.splitotp.notification.NotificationSender;
import com.splitotp.otp.entity.OtpChallenge;
import com.splitotp.otp.model.ChallengeStatus;
import com.splitotp.otp.model.VerificationResult;
import com.splitotp.otp.repository.OtpChallengeRepository;
import com.splitotp.otp.service.OtpService;
import com.splitotp.otp.service.OtpTransactions;
import com.splitotp.security.OtpGenerator;
import com.splitotp.user.entity.User;
import com.splitotp.user.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "splitotp.hmac-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "splitotp.demo.password=",
        "splitotp.demo.email=",
        "splitotp.demo.phone="
})
@ActiveProfiles("mock")
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class MySqlOtpIT extends MySqlTestSupport {
    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
    private static final String CODE = "01239876";
    private static final String PASSWORD = "test-only-password-otp-regression";

    @Autowired OtpService otp;
    @Autowired OtpTransactions transactions;
    @Autowired OtpChallengeRepository challenges;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired MockMvc mvc;

    @MockitoBean Clock clock;
    @MockitoBean OtpGenerator generator;
    @MockitoBean(name = "smsSender") NotificationSender sms;
    @MockitoBean(name = "emailSender") NotificationSender email;

    private final AtomicReference<Instant> time = new AtomicReference<>(START);
    private User user;

    @BeforeEach
    void setup() {
        when(clock.instant()).thenAnswer(invocation -> time.get());
        when(generator.generate()).thenReturn(CODE);
        user = users.saveAndFlush(new User("test_" + UUID.randomUUID(), passwordEncoder.encode(PASSWORD),
                "student@example.test", "+15550100000"));
    }

    @AfterEach
    void cleanFixtures() {
        if (user != null) {
            jdbc.update("DELETE FROM otp_challenges WHERE user_id = ?", user.getId());
            users.deleteById(user.getId());
        }
    }

    @Test
    void concurrentVerificationConsumesOnlyOnce() throws Exception {
        String id = otp.issue(user.getId()).id();

        var results = race(() -> verifyChallenge(id), () -> verifyChallenge(id));

        assertThat(results).containsExactlyInAnyOrder(VerificationResult.VERIFIED, VerificationResult.UNAVAILABLE);
        assertThat(existing(id).getStatus()).isEqualTo(ChallengeStatus.VERIFIED);
        assertThat(existing(id).getOtpMac()).isNull();
    }

    @Test
    void concurrentIssuanceReservesOneChallenge() throws Exception {
        var results = race(this::issueResult, this::issueResult);

        assertThat(results).containsExactlyInAnyOrder("ISSUED", "OTP_RATE_LIMIT");
        assertThat(challenges.findByUser_IdAndStatusIn(user.getId(), List.of(ChallengeStatus.ACTIVE))).hasSize(1);
        verify(sms).send(any());
        verify(email).send(any());
    }

    @Test
    void concurrentResendAndVerificationLeaveAtMostOneActiveChallenge() throws Exception {
        String id = otp.issue(user.getId()).id();
        time.set(START.plusSeconds(30));

        var results = race(() -> verifyChallenge(id).name(), this::issueResult);

        assertThat(results.get(1)).isEqualTo("ISSUED");
        var previous = existing(id);
        if (results.get(0).equals("VERIFIED")) {
            assertThat(previous.getStatus()).isEqualTo(ChallengeStatus.VERIFIED);
        } else {
            assertThat(results.get(0)).isEqualTo("UNAVAILABLE");
            assertThat(previous.getStatus()).isEqualTo(ChallengeStatus.INVALIDATED);
        }
        assertThat(previous.getOtpMac()).isNull();
        assertThat(challenges.findByUser_IdAndStatusIn(user.getId(), List.of(ChallengeStatus.ACTIVE))).hasSize(1);
    }

    @Test
    void lateProviderResponseCannotReviveInvalidatedReservation() throws Exception {
        var firstSms = new AtomicBoolean(true);
        var started = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        doAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            if (firstSms.getAndSet(false)) {
                started.countDown();
                assertThat(release.await(8, TimeUnit.SECONDS)).isTrue();
            }
            return null;
        }).when(sms).send(any());
        var workers = Executors.newSingleThreadExecutor();
        try {
            var original = workers.submit(this::issueResult);
            assertThat(started.await(8, TimeUnit.SECONDS)).isTrue();
            var pending = challenges.findByUser_IdAndStatusIn(user.getId(),
                    List.of(ChallengeStatus.PENDING_DELIVERY));
            assertThat(pending).hasSize(1);
            String id = pending.get(0).getId();
            assertThat(verifyChallenge(id)).isEqualTo(VerificationResult.UNAVAILABLE);

            time.set(START.plusSeconds(30));
            var replacement = otp.issue(user.getId());
            release.countDown();

            assertThat(original.get(8, TimeUnit.SECONDS)).isEqualTo("OTP_UNAVAILABLE");
            assertThat(existing(id).getStatus()).isEqualTo(ChallengeStatus.INVALIDATED);
            assertThat(existing(replacement.id()).getStatus()).isEqualTo(ChallengeStatus.ACTIVE);
        } finally {
            release.countDown();
            workers.shutdownNow();
        }
    }

    @Test
    void expiryDuringDeliveryAndPartialFailurePersistTerminalStates() throws Exception {
        doAnswer(invocation -> {
            time.set(START.plusSeconds(120));
            return null;
        }).when(email).send(any());
        assertThat(issueResult()).isEqualTo("OTP_EXPIRED");

        doThrow(new DeliveryException("fixture failure")).when(email).send(any());
        assertThat(issueResult()).isEqualTo("DELIVERY_FAILED");
        var terminal = challenges.findByUser_IdAndStatusIn(user.getId(),
                List.of(ChallengeStatus.EXPIRED, ChallengeStatus.DELIVERY_FAILED));
        assertThat(terminal).hasSize(2).allSatisfy(challenge -> assertThat(challenge.getOtpMac()).isNull());
        assertThat(issueResult()).isEqualTo("OTP_RATE_LIMIT");
    }

    @Test
    void rolledBackConsumptionLeavesChallengeAvailable() {
        String id = otp.issue(user.getId()).id();
        var transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> {
            assertThat(verifyChallenge(id)).isEqualTo(VerificationResult.VERIFIED);
            status.setRollbackOnly();
        });

        assertThat(existing(id).getStatus()).isEqualTo(ChallengeStatus.ACTIVE);
        assertThat(verifyChallenge(id)).isEqualTo(VerificationResult.VERIFIED);
    }

    @Test
    void repeatedLoginsShareLimitsAndKeepSecretsOutOfApiAndLogs(CapturedOutput logs) throws Exception {
        String body = """
                {"username":"%s","password":"%s"}
                """.formatted(user.getUsername(), PASSWORD);
        var first = mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var second = mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "30")).andReturn().getResponse().getContentAsString();

        for (String output : List.of(first, second, logs.getAll())) {
            assertThat(output).doesNotContain(PASSWORD, CODE, "mobileOtp", "emailOtp");
        }
    }

    @Test
    void maintenanceClearsExpiredMacAndPrunesAtRetentionBoundary() {
        String id = otp.issue(user.getId()).id();
        time.set(START.plusSeconds(120));
        transactions.maintain(user.getId());
        assertThat(existing(id).getStatus()).isEqualTo(ChallengeStatus.EXPIRED);
        assertThat(existing(id).getOtpMac()).isNull();

        time.set(START.plusSeconds(600));
        transactions.maintain(user.getId());
        assertThat(challenges.findById(id)).isEmpty();
    }

    private String issueResult() {
        try {
            otp.issue(user.getId());
            return "ISSUED";
        } catch (ApiException failure) {
            return failure.code();
        }
    }

    private OtpChallenge existing(String id) {
        return challenges.findById(id).orElseThrow();
    }

    private VerificationResult verifyChallenge(String id) {
        return otp.verify(user.getId(), id, id, CODE.substring(0, 4), CODE.substring(4));
    }

    private <T> List<T> race(Callable<T> first, Callable<T> second) throws Exception {
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        var workers = Executors.newFixedThreadPool(2);
        try {
            var left = workers.submit(() -> synchronizedStart(ready, start, first));
            var right = workers.submit(() -> synchronizedStart(ready, start, second));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            return List.of(left.get(8, TimeUnit.SECONDS), right.get(8, TimeUnit.SECONDS));
        } finally {
            start.countDown();
            workers.shutdownNow();
        }
    }

    private <T> T synchronizedStart(CountDownLatch ready, CountDownLatch start, Callable<T> action) throws Exception {
        ready.countDown();
        assertThat(start.await(5, TimeUnit.SECONDS)).isTrue();
        return action.call();
    }
}
