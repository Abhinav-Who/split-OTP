package com.splitotp.notification;

import com.splitotp.auth.service.AuthenticationSession;
import com.splitotp.notification.mock.MockInbox;
import com.splitotp.otp.service.OtpService;
import com.splitotp.security.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = com.splitotp.auth.controller.AuthController.class)
@ActiveProfiles({"real", "mock"})
@Import(SecurityConfig.class)
class RealProfileApiTest {
    @Autowired MockMvc mvc;
    @Autowired ApplicationContext context;
    @MockitoBean com.splitotp.auth.service.PasswordAuthenticationService passwords;
    @MockitoBean com.splitotp.auth.service.OtpSessionFlow flow;

    @Test
    void realProfileExcludesInboxAndRedirectsPlainHttp() throws Exception {
        assertThat(context.getBeansOfType(MockInbox.class)).isEmpty();
        mvc.perform(get("/api/otp/mock-inbox").secure(true)).andExpect(status().isNotFound());
        mvc.perform(get("/api/auth/csrf")).andExpect(status().is3xxRedirection());
    }
}
