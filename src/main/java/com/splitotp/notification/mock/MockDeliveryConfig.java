package com.splitotp.notification.mock;

import com.splitotp.notification.NotificationSender;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Configuration
@Profile("mock & !real")
class MockDeliveryConfig {
    @Bean
    NotificationSender smsSender(MockInbox inbox) {
        return inbox::sms;
    }

    @Bean
    NotificationSender emailSender(MockInbox inbox) {
        return inbox::email;
    }
}
