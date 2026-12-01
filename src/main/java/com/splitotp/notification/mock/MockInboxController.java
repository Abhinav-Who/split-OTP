package com.splitotp.notification.mock;

import com.splitotp.auth.service.AuthenticationSession;
import com.splitotp.otp.service.OtpService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Profile("mock & !real")
class MockInboxController {
    private final AuthenticationSession sessions;
    private final OtpService otp;
    private final MockInbox inbox;

    MockInboxController(AuthenticationSession sessions, OtpService otp, MockInbox inbox) {
        this.sessions = sessions;
        this.otp = otp;
        this.inbox = inbox;
    }

    @GetMapping("/api/otp/mock-inbox")
    ResponseEntity<Map<String, String>> read(HttpServletRequest request) {
        var pending = sessions.pending(request);
        if (pending == null || otp.activeExpiration(pending.userId(), pending.challengeId()).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        return inbox.find(pending.challengeId())
                .map(entry -> ResponseEntity.ok(Map.of("mobileOtp", entry.sms(), "emailOtp", entry.email())))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
