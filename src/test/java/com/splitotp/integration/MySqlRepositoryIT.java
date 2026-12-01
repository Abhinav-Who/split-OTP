package com.splitotp.integration;

import com.splitotp.otp.entity.OtpChallenge;
import com.splitotp.otp.repository.OtpChallengeRepository;
import com.splitotp.user.entity.User;
import com.splitotp.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MySqlRepositoryIT extends MySqlTestSupport {
    @Autowired UserRepository users;
    @Autowired OtpChallengeRepository challenges;
    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager entityManager;

    @Test
    void mapsRelationshipAndBinaryMac() {
        var user = users.saveAndFlush(newUser());
        var now = Instant.parse("2026-01-01T00:00:00.123456Z");
        var id = UUID.randomUUID().toString();
        byte[] mac = new byte[32];
        mac[31] = (byte) 0xff;
        challenges.saveAndFlush(new OtpChallenge(id, user, mac, now, now.plusSeconds(120)));
        entityManager.clear();

        var found = challenges.findByIdAndUser_Id(id, user.getId()).orElseThrow();
        assertThat(found.getUserId()).isEqualTo(user.getId());
        assertThat(found.getCreatedAt()).isEqualTo(now);
        assertThat(found.getOtpMac()).containsExactly(mac);
    }

    @Test
    void rejectsDuplicateUsername() {
        var user = users.saveAndFlush(newUser());
        assertThatThrownBy(() -> users.saveAndFlush(new User(user.getUsername(), "hash",
                "student@example.test", "+15550100000"))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsChallengeWithoutAnExistingUser() {
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO otp_challenges (id,user_id,created_at,expires_at,failed_attempts,status)
                VALUES (?, -1, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6), 0, 'PENDING_DELIVERY')
                """, UUID.randomUUID().toString())).isInstanceOf(DataIntegrityViolationException.class);
    }

    private User newUser() {
        return new User("test_" + UUID.randomUUID(), "test-hash", "student@example.test", "+15550100000");
    }
}
