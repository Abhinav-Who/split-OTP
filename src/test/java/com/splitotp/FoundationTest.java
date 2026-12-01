package com.splitotp;

import com.splitotp.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@ActiveProfiles("mock")
@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration",
        "splitotp.hmac-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "splitotp.demo.password=",
        "splitotp.demo.email=",
        "splitotp.demo.phone="
})
class FoundationTest {
    @MockitoBean
    UserRepository users;

    @MockitoBean
    com.splitotp.otp.repository.OtpChallengeRepository challenges;

    @Test
    void contextStartsWithoutExternalServices() {
    }
}
