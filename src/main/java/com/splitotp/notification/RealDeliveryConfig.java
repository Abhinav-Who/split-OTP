package com.splitotp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitotp.notification.email.SmtpSender;
import com.splitotp.notification.sms.TwilioSmsSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.javamail.JavaMailSender;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
@Profile("real")
class RealDeliveryConfig {
    @Bean
    NotificationSender smsSender(ObjectMapper mapper,
                                 @Value("${splitotp.twilio.account-sid}") String sid,
                                 @Value("${splitotp.twilio.auth-token}") String token,
                                 @Value("${splitotp.twilio.from}") String from) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        return new TwilioSmsSender(client, mapper, sid, token, from);
    }

    @Bean
    NotificationSender emailSender(JavaMailSender mail,
                                   @Value("${spring.mail.host}") String host,
                                   @Value("${spring.mail.username}") String username,
                                   @Value("${spring.mail.password}") String password,
                                   @Value("${splitotp.smtp.from}") String from) {
        if (host.isBlank() || username.isBlank() || password.isBlank() || !from.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
            throw new IllegalArgumentException("Set SMTP_HOST, SMTP_USERNAME, SMTP_PASSWORD and SMTP_FROM in real mode.");
        }
        return new SmtpSender(mail, from);
    }
}
