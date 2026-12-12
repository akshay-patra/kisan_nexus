package com.kisannexus.authentication.recovery;

import com.kisannexus.authentication.otp.OtpPurpose;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    @Query("""
            SELECT p
            FROM PasswordResetToken p
            JOIN FETCH p.user
            WHERE p.tokenHash = :tokenHash
            """)
    Optional<PasswordResetToken> findWithUserByTokenHash(@Param("tokenHash") String tokenHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE PasswordResetToken p
            SET p.revokedAt = :now
            WHERE p.user.id = :userId
              AND p.purpose = :purpose
              AND p.consumedAt IS NULL
              AND p.revokedAt IS NULL
            """)
    int revokeActiveByUserIdAndPurpose(
            @Param("userId") Long userId,
            @Param("purpose") OtpPurpose purpose,
            @Param("now") Instant now
    );

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE PasswordResetToken p
            SET p.consumedAt = :now
            WHERE p.id = :id
              AND p.purpose = :purpose
              AND p.consumedAt IS NULL
              AND p.revokedAt IS NULL
              AND p.expiresAt > :now
            """)
    int consumeIfValid(
            @Param("id") Long id,
            @Param("purpose") OtpPurpose purpose,
            @Param("now") Instant now
    );
}
