package com.splitotp;

import com.splitotp.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration"
})
class FoundationTest {
    @MockitoBean
    UserRepository users;

    @Test
    void contextStartsWithoutExternalServices() {
    }
}
