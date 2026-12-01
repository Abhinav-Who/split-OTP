package com.splitotp.notification;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitotp.notification.email.SmtpSender;
import com.splitotp.notification.sms.TwilioSmsSender;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.net.SocketTimeoutException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeliveryAdaptersTest {
    private static final String SID = "AC" + "1".repeat(32);
    private static final Instant EXPIRY = Instant.parse("2026-01-01T00:02:00Z");

    @Test
    void smtpSendsEmailPortionToRegisteredDestination() throws DeliveryException {
        var transport = mock(JavaMailSender.class);
        var sender = new SmtpSender(transport, "sender@example.test");
        sender.send(new OtpDelivery("id", "user@example.test", "9876", EXPIRY));

        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(transport).send(message.capture());
        assertThat(message.getValue().getFrom()).isEqualTo("sender@example.test");
        assertThat(message.getValue().getTo()).containsExactly("user@example.test");
        assertThat(message.getValue().getText()).contains("9876");
    }

    @Test
    void smtpFailureDoesNotExposeUnderlyingProviderMessage() {
        var transport = mock(JavaMailSender.class);
        var sender = new SmtpSender(transport, "sender@example.test");
        doThrow(new MailSendException("provider detail")).when(transport).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> sender.send(new OtpDelivery("id", "user@example.test", "9876", EXPIRY)))
                .isInstanceOf(DeliveryException.class).hasMessage("SMTP did not accept the message.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void twilioUsesHttpsBasicAuthAndFormWithOnlySmsCode() throws Exception {
        var client = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(201);
        when(response.body()).thenReturn("{\"status\":\"queued\"}");
        when(client.send(any(), any(HttpResponse.BodyHandler.class))).thenReturn(response);
        var sender = new TwilioSmsSender(client, new ObjectMapper(), SID, "test-token", "+15550100001");

        sender.send(new OtpDelivery("id", "+15550100000", "0123", EXPIRY));

        var request = ArgumentCaptor.forClass(HttpRequest.class);
        verify(client).send(request.capture(), any(HttpResponse.BodyHandler.class));
        assertThat(request.getValue().method()).isEqualTo("POST");
        assertThat(request.getValue().uri().toString()).isEqualTo(
                "https://api.twilio.com/2010-04-01/Accounts/" + SID + "/Messages.json");
        assertThat(request.getValue().timeout()).contains(Duration.ofSeconds(8));
        var auth = Base64.getEncoder().encodeToString((SID + ":test-token").getBytes(StandardCharsets.UTF_8));
        assertThat(request.getValue().headers().firstValue("Authorization")).contains("Basic " + auth);
        assertThat(readBody(request.getValue())).isEqualTo(
                "From=%2B15550100001&To=%2B15550100000&Body=Your+Split+OTP+SMS+code+is+0123.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void twilioRejectsProviderErrorsAndShowsGenericTimeout() throws Exception {
        var client = mock(HttpClient.class);
        HttpResponse<String> response = mock(HttpResponse.class);
        when(response.statusCode()).thenReturn(400);
        when(client.send(any(), any(HttpResponse.BodyHandler.class)))
                .thenReturn(response).thenThrow(new SocketTimeoutException("timeout details"));
        var sender = new TwilioSmsSender(client, new ObjectMapper(), SID, "test-token", "+15550100001");
        var delivery = new OtpDelivery("id", "+15550100000", "0123", EXPIRY);

        assertThatThrownBy(() -> sender.send(delivery)).hasMessage("Twilio did not accept the message.");
        assertThatThrownBy(() -> sender.send(delivery)).hasMessage("SMS provider communication failed.");
    }

    @Test
    void twilioFailsFastForMissingCredentials() {
        assertThatThrownBy(() -> new TwilioSmsSender(mock(HttpClient.class), new ObjectMapper(), "", "", ""))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("TWILIO_ACCOUNT_SID");
    }

    @Test
    void realEmailConfigurationFailsFastForMissingCredentials() {
        var config = new RealDeliveryConfig();
        assertThatThrownBy(() -> config.emailSender(mock(JavaMailSender.class), "", "", "", ""))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("SMTP_HOST");
    }

    private String readBody(HttpRequest request) throws Exception {
        var body = new StringBuilder();
        var result = new CompletableFuture<String>();
        request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<>() {
            @Override public void onSubscribe(Flow.Subscription subscription) { subscription.request(Long.MAX_VALUE); }
            @Override public void onNext(ByteBuffer item) { body.append(StandardCharsets.UTF_8.decode(item)); }
            @Override public void onError(Throwable failure) { result.completeExceptionally(failure); }
            @Override public void onComplete() { result.complete(body.toString()); }
        });
        return result.get(2, TimeUnit.SECONDS);
    }
}
