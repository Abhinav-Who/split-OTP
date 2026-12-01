package com.splitotp.integration;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

abstract class MySqlTestSupport {
    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry properties) {
        var url = System.getenv("MYSQL_TEST_URL");
        if (url == null || !url.matches("jdbc:mysql://[^/?]+/split_otp_test(?:\\?.*)?")) {
            throw new IllegalStateException("Set MYSQL_TEST_URL to a dedicated MySQL split_otp_test schema.");
        }
        properties.add("spring.datasource.url", () -> url);
        properties.add("spring.datasource.username", () -> System.getenv("MYSQL_TEST_USERNAME"));
        properties.add("spring.datasource.password", () -> System.getenv("MYSQL_TEST_PASSWORD"));
    }
}
