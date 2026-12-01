package com.splitotp.notification.mock;

import com.splitotp.notification.OtpDelivery;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Component
@Profile("mock & !real")
public class MockInbox {
    private final Clock clock;
    private final ConcurrentMap<String, Entry> entries = new ConcurrentHashMap<>();

    public MockInbox(Clock clock) {
        this.clock = clock;
    }

    void sms(OtpDelivery message) {
        entries.compute(message.challengeId(), (id, existing) ->
                new Entry(message.portion(), existing == null ? null : existing.email(), message.expiresAt()));
    }

    void email(OtpDelivery message) {
        entries.compute(message.challengeId(), (id, existing) ->
                new Entry(existing == null ? null : existing.sms(), message.portion(), message.expiresAt()));
    }

    public Optional<Entry> find(String id) {
        return Optional.ofNullable(entries.get(id)).filter(entry ->
                entry.sms() != null && entry.email() != null && clock.instant().isBefore(entry.expiresAt()));
    }

    public void discard(String id) {
        entries.remove(id);
    }

    @Scheduled(fixedDelay = 30_000)
    void prune() {
        Instant now = clock.instant();
        entries.values().removeIf(entry -> !now.isBefore(entry.expiresAt()));
    }

    public record Entry(String sms, String email, Instant expiresAt) {
        @Override
        public String toString() {
            return "MockInbox.Entry[expiresAt=" + expiresAt + "]";
        }
    }
}
