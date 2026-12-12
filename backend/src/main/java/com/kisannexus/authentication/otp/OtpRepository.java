package com.kisannexus.authentication.otp;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface OtpRepository extends JpaRepository<OtpVerification, Long> {

    Optional<OtpVerification> findTopByDestinationAndPurposeAndUsedFalseOrderByCreatedAtDesc(
            String destination,
            OtpPurpose purpose);

    Optional<OtpVerification> findTopByDestinationAndPurposeAndUsedTrueAndVerifiedAtIsNotNullOrderByCreatedAtDesc(
            String destination,
            OtpPurpose purpose);

    Optional<OtpVerification> findTopByDestinationAndPurposeOrderByCreatedAtDesc(
            String destination,
            OtpPurpose purpose);

    Optional<OtpVerification> findTopByDestinationAndPurposeAndUsedTrueAndVerifiedAtIsNotNullAndConsumedAtIsNullOrderByVerifiedAtDesc(
            String destination,
            OtpPurpose purpose);

    long countByDestinationAndPurposeAndCreatedAtAfter(
            String destination,
            OtpPurpose purpose,
            Instant since);

    long countByDestinationAndCreatedAtAfter(
            String destination,
            Instant since);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OtpVerification o
            SET o.used = true
            WHERE o.destination = :destination
              AND o.purpose = :purpose
              AND o.used = false
            """)
    int invalidatePendingOtps(
            @Param("destination") String destination,
            @Param("purpose") OtpPurpose purpose);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OtpVerification o
            SET o.attempts = o.attempts + 1
            WHERE o.id = :id
              AND o.used = false
              AND o.attempts < :maxAttempts
              AND o.expiresAt > :now
            """)
    int incrementAttemptsIfEligible(
            @Param("id") Long id,
            @Param("maxAttempts") int maxAttempts,
            @Param("now") Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OtpVerification o
            SET o.used = true,
                o.verifiedAt = :verifiedAt
            WHERE o.id = :id
              AND o.used = false
            """)
    int markVerifiedIfUnused(
            @Param("id") Long id,
            @Param("verifiedAt") Instant verifiedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OtpVerification o
            SET o.consumedAt = :consumedAt
            WHERE o.id = :id
              AND o.used = true
              AND o.verifiedAt IS NOT NULL
              AND o.consumedAt IS NULL
            """)
    int markConsumedIfUnconsumed(
            @Param("id") Long id,
            @Param("consumedAt") Instant consumedAt);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE OtpVerification o
            SET o.used = true,
                o.verifiedAt = :now,
                o.consumedAt = :now
            WHERE o.id = :id
              AND o.used = false
              AND o.consumedAt IS NULL
              AND o.expiresAt > :now
            """)
    int markVerifiedAndConsumedIfUnused(
            @Param("id") Long id,
            @Param("now") Instant now);
}
