package com.splitotp.auth;

import com.splitotp.auth.service.PasswordAuthenticationService;
import com.splitotp.exception.ApiException;
import com.splitotp.user.entity.User;
import com.splitotp.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PasswordAuthenticationTest {
    private final UserRepository users = mock(UserRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final PasswordAuthenticationService passwords = new PasswordAuthenticationService(users, encoder);

    @Test
    void validPasswordProducesPendingIdentity() {
        String hash = encoder.encode("test-password");
        assertThat(hash).isNotEqualTo("test-password");
        var user = new User("student", hash, "student@example.test", "+15550100000");
        ReflectionTestUtils.setField(user, "id", 15L);
        when(users.findByUsername("student")).thenReturn(Optional.of(user));

        assertThat(passwords.authenticate("student", "test-password").userId()).isEqualTo(15);
    }

    @Test
    void unknownUserAndIncorrectPasswordReturnSameError() {
        var user = new User("student", encoder.encode("test-password"), "student@example.test", "+15550100000");
        when(users.findByUsername("student")).thenReturn(Optional.of(user));

        for (String username : new String[]{"student", "missing"}) {
            assertThatThrownBy(() -> passwords.authenticate(username, "wrong-password"))
                    .isInstanceOfSatisfying(ApiException.class, failure -> {
                        assertThat(failure.status().value()).isEqualTo(401);
                        assertThat(failure.code()).isEqualTo("INVALID_CREDENTIALS");
                        assertThat(failure).hasMessage("Invalid username or password.");
                    });
        }
    }
}
