package com.kisannexus.authentication;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Query("""
            SELECT rt
            FROM RefreshToken rt
            JOIN FETCH rt.user
            JOIN FETCH rt.roleAccount
            WHERE rt.tokenHash = :tokenHash
            """)
    Optional<RefreshToken> findWithUserAndRoleByTokenHash(@Param("tokenHash") String tokenHash);

    List<RefreshToken> findByUserIdAndRevokedAtIsNull(Long userId);

    List<RefreshToken> findByTokenFamilyIdAndRevokedAtIsNull(UUID tokenFamilyId);

    List<RefreshToken> findByTokenFamilyIdOrderByIdAsc(UUID tokenFamilyId);

    long countByUserIdAndRevokedAtIsNull(Long userId);

    long countByTokenFamilyIdAndRevokedAtIsNull(UUID tokenFamilyId);

    /**
     * Atomically consumes an active, unexpired refresh token exactly once across concurrent requests/instances.
     * Returns 1 only for the single winning transaction; 0 for all losing/replayed/expired attempts.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE RefreshToken rt
            SET rt.revokedAt = :now,
                rt.revocationReason = :reason,
                rt.lastUsedAt = :now
            WHERE rt.id = :id
              AND rt.revokedAt IS NULL
              AND rt.expiresAt > :now
              AND rt.absoluteExpiresAt > :now
            """)
    int consumeIfActive(
            @Param("id") Long id,
            @Param("now") Instant now,
            @Param("reason") String reason
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE RefreshToken rt
            SET rt.replacedBy = :replacement
            WHERE rt.id = :id
            """)
    int linkReplacement(@Param("id") Long id, @Param("replacement") RefreshToken replacement);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE RefreshToken rt
            SET rt.revokedAt = :now,
                rt.revocationReason = :reason
            WHERE rt.tokenFamilyId = :familyId
              AND rt.revokedAt IS NULL
            """)
    int revokeActiveByFamilyId(
            @Param("familyId") UUID familyId,
            @Param("now") Instant now,
            @Param("reason") String reason
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE RefreshToken rt
            SET rt.revokedAt = :now,
                rt.revocationReason = :reason
            WHERE rt.user.id = :userId
              AND rt.revokedAt IS NULL
            """)
    int revokeActiveByUserId(
            @Param("userId") Long userId,
            @Param("now") Instant now,
            @Param("reason") String reason
    );
}
