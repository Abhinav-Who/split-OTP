package com.splitotp;

import com.splitotp.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration",
        "splitotp.hmac-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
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
