package com.splitotp.otp.repository;

import com.splitotp.otp.entity.OtpChallenge;
import com.splitotp.otp.model.ChallengeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OtpChallengeRepository extends JpaRepository<OtpChallenge, String> {
    Optional<OtpChallenge> findByIdAndUserId(String id, long userId);

    List<OtpChallenge> findByUserIdAndCreatedAtAfterOrderByCreatedAtAsc(long userId, Instant cutoff);

    List<OtpChallenge> findByUserIdAndStatusIn(long userId, Collection<ChallengeStatus> statuses);

    @Modifying
    @Query("""
            delete from OtpChallenge c
            where c.user.id = :userId and c.createdAt <= :cutoff
            """)
    int prune(@Param("userId") long userId, @Param("cutoff") Instant cutoff);
}
