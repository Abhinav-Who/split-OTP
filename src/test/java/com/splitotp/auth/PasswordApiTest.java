package com.splitotp.auth;

import com.splitotp.auth.controller.AuthController;
import com.splitotp.auth.service.AuthenticationSession;
import com.splitotp.auth.service.PasswordAuthenticationService;
import com.splitotp.auth.service.PendingAuthentication;
import com.splitotp.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AuthController.class)
@Import({SecurityConfig.class, AuthenticationSession.class})
class PasswordApiTest {
    @Autowired MockMvc mvc;
    @MockitoBean PasswordAuthenticationService passwords;

    @Test
    void passwordStageLeavesProtectedResourcesUnauthorized() throws Exception {
        when(passwords.authenticate("student", "test-password"))
                .thenReturn(new PendingAuthentication(15, "student", null));
        var result = mvc.perform(post("/api/auth/login").with(csrf()).contentType("application/json")
                        .content("""
                                {"username":"student","password":"test-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OTP_REQUIRED"))
                .andReturn();
        var session = (MockHttpSession) result.getRequest().getSession(false);

        mvc.perform(get("/api/auth/status").session(session))
                .andExpect(jsonPath("$.status").value("OTP_REQUIRED"));
        mvc.perform(get("/api/dashboard").session(session))
                .andExpect(status().isUnauthorized());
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
