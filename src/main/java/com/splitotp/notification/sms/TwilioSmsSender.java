package com.splitotp.notification.sms;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.splitotp.notification.DeliveryException;
import com.splitotp.notification.NotificationSender;
import com.splitotp.notification.OtpDelivery;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Set;

public class TwilioSmsSender implements NotificationSender {
    private static final Set<String> ACCEPTED = Set.of("accepted", "queued", "sending", "sent", "delivered", "scheduled");

    private final HttpClient client;
    private final ObjectMapper mapper;
    private final URI endpoint;
    private final String authorization;
    private final String from;

    public TwilioSmsSender(HttpClient client, ObjectMapper mapper, String accountSid, String token, String from) {
        if (!accountSid.matches("AC[0-9a-fA-F]{32}") || token.isBlank() || !from.matches("\\+[1-9][0-9]{7,14}")) {
            throw new IllegalArgumentException("Set TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN and TWILIO_FROM in real mode.");
        }
        this.client = client;
        this.mapper = mapper;
        this.endpoint = URI.create("https://api.twilio.com/2010-04-01/Accounts/" + accountSid + "/Messages.json");
        this.authorization = "Basic " + Base64.getEncoder()
                .encodeToString((accountSid + ":" + token).getBytes(StandardCharsets.UTF_8));
        this.from = from;
    }

    @Override
    public void send(OtpDelivery delivery) throws DeliveryException {
        String body = "From=" + encode(from) + "&To=" + encode(delivery.destination())
                + "&Body=" + encode("Your Split OTP SMS code is " + delivery.portion() + ".");
        var request = HttpRequest.newBuilder(endpoint)
                .timeout(Duration.ofSeconds(8))
                .header("Authorization", authorization)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            var bodyJson = response.statusCode() == 201 ? mapper.readTree(response.body()) : null;
            if (bodyJson == null || !ACCEPTED.contains(bodyJson.path("status").asText())) {
                throw new DeliveryException("Twilio did not accept the message.");
            }
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            throw new DeliveryException("SMS delivery was interrupted.");
        } catch (IOException failure) {
            throw new DeliveryException("SMS provider communication failed.");
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
