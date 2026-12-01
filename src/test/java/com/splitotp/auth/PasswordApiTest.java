package com.splitotp.auth;

import com.splitotp.auth.controller.AuthController;
import com.splitotp.auth.controller.DashboardController;
import com.splitotp.auth.service.AuthenticationSession;
import com.splitotp.auth.service.PasswordAuthenticationService;
import com.splitotp.auth.service.PendingAuthentication;
import com.splitotp.auth.service.OtpSessionFlow;
import com.splitotp.otp.controller.OtpController;
import com.splitotp.otp.model.VerificationResult;
import com.splitotp.otp.service.OtpService;
import com.splitotp.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ActiveProfiles("mock")
@WebMvcTest({AuthController.class, OtpController.class, DashboardController.class})
@Import({SecurityConfig.class, AuthenticationSession.class, OtpSessionFlow.class})
class PasswordApiTest {
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final String ID = "00000000-0000-0000-0000-000000000001";
    @Autowired MockMvc mvc;
    @MockitoBean PasswordAuthenticationService passwords;
    @MockitoBean OtpService otp;
    @MockitoBean Clock clock;

    @BeforeEach
    void setClock() {
        when(clock.instant()).thenReturn(Clock.fixed(NOW, ZoneOffset.UTC).instant());
    }

    @Test
    void passwordStageLeavesProtectedResourcesUnauthorized() throws Exception {
        var session = login();

        mvc.perform(get("/api/auth/status").session(session))
                .andExpect(jsonPath("$.status").value("OTP_REQUIRED"));
        mvc.perform(get("/api/dashboard").session(session))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void correctOtpPersistsAuthenticationAndRotatesSessionId() throws Exception {
        var session = login();
        String oldId = session.getId();
        when(otp.verify(15, ID, ID, "0123", "9876")).thenReturn(VerificationResult.VERIFIED);

        mvc.perform(post("/api/otp/verify").session(session).with(csrf()).contentType("application/json")
                        .content("""
                                {"challengeId":"%s","mobileOtp":"0123","emailOtp":"9876"}
                                """.formatted(ID)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AUTHENTICATED"));

        assertThat(session.getId()).isNotEqualTo(oldId);
        mvc.perform(get("/api/auth/status").session(session))
                .andExpect(jsonPath("$.status").value("AUTHENTICATED"));
    }

    @Test
    void dashboardAndLogoutEnforceAuthAndCsrf() throws Exception {
        mvc.perform(get("/dashboard.html")).andExpect(redirectedUrl("/"));
        var session = login();
        mvc.perform(get("/dashboard.html").session(session)).andExpect(redirectedUrl("/"));

        when(otp.verify(15, ID, ID, "0123", "9876")).thenReturn(VerificationResult.VERIFIED);
        mvc.perform(post("/api/otp/verify").session(session).with(csrf()).contentType("application/json")
                        .content("""
                                {"challengeId":"%s","mobileOtp":"0123","emailOtp":"9876"}
                                """.formatted(ID)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/dashboard").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.username").value("student"));
        mvc.perform(post("/api/auth/logout").session(session)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/logout").session(session).with(csrf())).andExpect(status().isNoContent());

        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
    }

    @Test
    void expiredChallengeAndLostSessionRequireFreshCodes() throws Exception {
        var session = login();
        when(otp.verify(15, ID, ID, "0123", "9876")).thenReturn(VerificationResult.EXPIRED);
        var submission = """
                {"challengeId":"%s","mobileOtp":"0123","emailOtp":"9876"}
                """.formatted(ID);
        mvc.perform(post("/api/otp/verify").session(session).with(csrf()).contentType("application/json")
                        .content(submission))
                .andExpect(status().isGone()).andExpect(jsonPath("$.code").value("OTP_EXPIRED"));

        String replacement = "00000000-0000-0000-0000-000000000002";
        when(otp.issue(15)).thenReturn(new OtpService.IssuedChallenge(replacement, NOW.plusSeconds(120)));
        mvc.perform(post("/api/otp/resend").session(session).with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.challengeId").value(replacement));

        session.invalidate();
        mvc.perform(post("/api/otp/verify").with(csrf()).contentType("application/json").content(submission))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SIGN_IN_REQUIRED"));
    }

    @Test
    void nonStringPortionReachesAttemptCounterAndDoesNotAuthenticate() throws Exception {
        var session = login();
        when(otp.verify(15, ID, ID, null, "9876")).thenReturn(VerificationResult.INCORRECT);

        mvc.perform(post("/api/otp/verify").session(session).with(csrf()).contentType("application/json")
                        .content("""
                                {"challengeId":"%s","mobileOtp":{"value":"0123"},"emailOtp":"9876"}
                                """.formatted(ID)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OTP_INCORRECT"));
        verify(otp).verify(15, ID, ID, null, "9876");
        mvc.perform(get("/api/dashboard").session(session)).andExpect(status().isUnauthorized());
    }

    private MockHttpSession login() throws Exception {
        when(otp.issue(15)).thenReturn(new OtpService.IssuedChallenge(ID, NOW.plusSeconds(120)));
        when(otp.activeExpiration(15, ID)).thenReturn(Optional.of(NOW.plusSeconds(120)));
        when(passwords.authenticate("student", "test-password"))
                .thenReturn(new PendingAuthentication(15, "student", null));
        var result = mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                        .content("""
                                {"username":"student","password":"test-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OTP_REQUIRED"))
                .andExpect(jsonPath("$.challengeId").value(ID))
                .andExpect(jsonPath("$.expiresIn").value(120))
                .andExpect(jsonPath("$.mobileOtp").doesNotExist())
                .andExpect(jsonPath("$.emailOtp").doesNotExist())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    @Test
    void rejectsMissingCredentialsAndMissingCsrf() throws Exception {
        mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mvc.perform(post("/api/auth/login").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(passwords);
    }
}
