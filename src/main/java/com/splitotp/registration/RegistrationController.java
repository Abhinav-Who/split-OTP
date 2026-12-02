package com.splitotp.registration;

import com.splitotp.exception.ApiException;
import com.splitotp.notification.DeliveryException;
import com.splitotp.notification.NotificationSender;
import com.splitotp.notification.OtpDelivery;
import com.splitotp.notification.mock.MockInbox;
import com.splitotp.otp.dto.VerificationRequest;
import com.splitotp.otp.model.OtpPolicy;
import com.splitotp.security.OtpGenerator;
import com.splitotp.security.OtpHasher;
import com.splitotp.user.entity.User;
import com.splitotp.user.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/registration")
class RegistrationController {
    private static final String SESSION_KEY = RegistrationController.class.getName();
    // Sign-in challenge MACs use positive, persisted user IDs.
    private static final long REGISTRATION_MAC_SCOPE = -1;
    private static final Duration REGISTRATION_LIFETIME = Duration.ofMinutes(10);

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final OtpGenerator generator;
    private final OtpHasher hasher;
    private final NotificationSender smsSender;
    private final NotificationSender emailSender;
    private final ObjectProvider<MockInbox> inbox;
    private final RegistrationLimits limits;
    private final Clock clock;

    RegistrationController(UserRepository users, PasswordEncoder passwords, OtpGenerator generator,
                           OtpHasher hasher, @Qualifier("smsSender") NotificationSender smsSender,
                           @Qualifier("emailSender") NotificationSender emailSender,
                           ObjectProvider<MockInbox> inbox, RegistrationLimits limits, Clock clock) {
        this.users = users;
        this.passwords = passwords;
        this.generator = generator;
        this.hasher = hasher;
        this.smsSender = smsSender;
        this.emailSender = emailSender;
        this.inbox = inbox;
        this.limits = limits;
        this.clock = clock;
    }

    @PostMapping("/start")
    Status start(@Valid @RequestBody Details details, HttpServletRequest request) {
        if (request.getUserPrincipal() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "ALREADY_AUTHENTICATED", "Sign out to create an account.");
        }
        String username = details.username().strip();
        String email = details.email().strip();
        String phone = details.phone().strip().replaceAll("[ ().-]", "");
        if (!phone.matches("\\+[1-9][0-9]{7,14}")
                || details.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REGISTRATION",
                    "Enter an international phone number and a password of at most 72 UTF-8 bytes.");
        }
        if (users.findByUsername(username).isPresent()) {
            throw usernameUnavailable();
        }
        var previous = pending(request);
        if (previous != null) {
            checkCooldown(previous);
        }
        limits.reserve(request.getRemoteAddr(), email, phone);
        clear(request, previous);
        var pending = new Pending(username, passwords.encode(details.password()), email, phone,
                clock.instant().plus(REGISTRATION_LIFETIME));
        request.getSession().setAttribute(SESSION_KEY, pending);
        return send(pending);
    }

    @GetMapping("/status")
    Status status(HttpServletRequest request) {
        var pending = pending(request);
        return pending == null ? new Status("ANONYMOUS", null, 0, 0, null, null) : status(pending);
    }

    @PostMapping("/resend")
    Status resend(HttpServletRequest request) {
        var pending = requirePending(request);
        checkCooldown(pending);
        limits.reserve(request.getRemoteAddr(), pending.email, pending.phone);
        return send(pending);
    }

    @PostMapping("/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void cancel(HttpServletRequest request) {
        clear(request, pending(request));
    }

    @PostMapping("/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void verify(@RequestBody VerificationRequest submitted, HttpServletRequest request) {
        var pending = requirePending(request);
        var challenge = pending.challenge;
        if (challenge == null || !challenge.id.equals(VerificationRequest.text(submitted.challengeId()))) {
            throw new ApiException(HttpStatus.CONFLICT, "OTP_UNAVAILABLE", "Request a new pair of codes.");
        }
        if (!clock.instant().isBefore(challenge.expiresAt)) {
            discardChallenge(pending);
            throw new ApiException(HttpStatus.GONE, "OTP_EXPIRED", "The codes expired. Request a new pair.");
        }
        String sms = VerificationRequest.text(submitted.mobileOtp());
        String email = VerificationRequest.text(submitted.emailOtp());
        if (!OtpPolicy.validPortion(sms) || !OtpPolicy.validPortion(email)
                || !hasher.matches(challenge.mac, REGISTRATION_MAC_SCOPE, challenge.id, sms + email)) {
            if (++challenge.attempts >= OtpPolicy.MAX_ATTEMPTS) {
                discardChallenge(pending);
                throw new ApiException(HttpStatus.CONFLICT, "OTP_ATTEMPTS_EXCEEDED", "Request a new pair of codes.");
            }
            throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INCORRECT", "The verification code was incorrect.");
        }
        try {
            users.saveAndFlush(new User(pending.username, pending.passwordHash, pending.email, pending.phone));
        } catch (DataIntegrityViolationException conflict) {
            if (users.findByUsername(pending.username).isPresent()) {
                clear(request, pending);
                throw usernameUnavailable();
            }
            throw conflict;
        }
        clear(request, pending);
    }

    @GetMapping("/mock-inbox")
    Map<String, String> mockInbox(HttpServletRequest request) {
        var mock = inbox.getIfAvailable();
        var pending = pending(request);
        if (mock != null && pending != null && pending.challenge != null) {
            var entry = mock.find(pending.challenge.id);
            if (entry.isPresent()) {
                return Map.of("mobileOtp", entry.get().sms(), "emailOtp", entry.get().email());
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, "INBOX_UNAVAILABLE", "No simulated delivery is available.");
    }

    private Status send(Pending pending) {
        discardChallenge(pending);
        Instant now = clock.instant();
        pending.resendAt = now.plus(OtpPolicy.COOLDOWN);
        String id = UUID.randomUUID().toString();
        String otp = generator.generate();
        Instant expiresAt = now.plus(OtpPolicy.LIFETIME);
        if (pending.expiresAt.isBefore(expiresAt)) {
            expiresAt = pending.expiresAt;
        }
        try {
            OtpDelivery.sendSplit(smsSender, emailSender, id, pending.phone, pending.email, otp, expiresAt);
        } catch (DeliveryException failure) {
            discardInbox(id);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "DELIVERY_FAILED",
                    "We could not send both codes. Try again after the cooldown.",
                    OtpPolicy.secondsRemaining(clock.instant(), pending.resendAt));
        }
        pending.challenge = new Challenge(id, hasher.hash(REGISTRATION_MAC_SCOPE, id, otp), expiresAt);
        return status(pending);
    }

    private Status status(Pending pending) {
        Instant now = clock.instant();
        var challenge = pending.challenge;
        long lifetime = challenge == null ? 0 : OtpPolicy.secondsRemaining(now, challenge.expiresAt);
        if (challenge != null && lifetime == 0) {
            discardChallenge(pending);
        }
        return new Status("REGISTRATION_PENDING", lifetime > 0 ? challenge.id : null, lifetime,
                OtpPolicy.secondsRemaining(now, pending.resendAt),
                "***" + pending.email.substring(pending.email.lastIndexOf('@')),
                "••••" + pending.phone.substring(pending.phone.length() - 4));
    }

    private Pending requirePending(HttpServletRequest request) {
        var pending = pending(request);
        if (pending == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "REGISTRATION_REQUIRED", "Start your registration again.");
        }
        return pending;
    }

    private Pending pending(HttpServletRequest request) {
        var session = request.getSession(false);
        if (session == null) {
            return null;
        }
        var pending = (Pending) session.getAttribute(SESSION_KEY);
        if (pending != null && !clock.instant().isBefore(pending.expiresAt)) {
            clear(request, pending);
            return null;
        }
        return pending;
    }

    private void clear(HttpServletRequest request, Pending pending) {
        if (pending != null) {
            discardChallenge(pending);
            request.getSession(false).removeAttribute(SESSION_KEY);
        }
    }

    private void discardChallenge(Pending pending) {
        if (pending.challenge != null) {
            discardInbox(pending.challenge.id);
            pending.challenge = null;
        }
    }

    private void discardInbox(String id) {
        var mock = inbox.getIfAvailable();
        if (mock != null) {
            mock.discard(id);
        }
    }

    private void checkCooldown(Pending pending) {
        long seconds = OtpPolicy.secondsRemaining(clock.instant(), pending.resendAt);
        if (seconds > 0) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RESEND_COOLDOWN",
                    "Wait before sending more codes.", seconds);
        }
    }

    private ApiException usernameUnavailable() {
        return new ApiException(HttpStatus.CONFLICT, "USERNAME_UNAVAILABLE", "Choose another username.");
    }

    record Details(@NotBlank @Size(max = 100) String username,
                   @NotBlank @Size(min = 12, max = 72) String password,
                   @NotBlank @Email @Size(max = 255) String email,
                   @NotBlank @Size(max = 40) String phone) {
        @Override
        public String toString() {
            return "Registration details";
        }
    }

    record Status(String status, String challengeId, long expiresIn, long resendIn, String email, String phone) {
    }

    private static final class Pending {
        final String username;
        final String passwordHash;
        final String email;
        final String phone;
        final Instant expiresAt;
        Instant resendAt = Instant.EPOCH;
        Challenge challenge;

        Pending(String username, String passwordHash, String email, String phone, Instant expiresAt) {
            this.username = username;
            this.passwordHash = passwordHash;
            this.email = email;
            this.phone = phone;
            this.expiresAt = expiresAt;
        }
    }

    private static final class Challenge {
        final String id;
        final byte[] mac;
        final Instant expiresAt;
        int attempts;

        Challenge(String id, byte[] mac, Instant expiresAt) {
            this.id = id;
            this.mac = mac;
            this.expiresAt = expiresAt;
        }
    }
}
