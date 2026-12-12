package com.kisannexus.security;

import com.kisannexus.authentication.otp.OtpRateLimitException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Optional;

/**
 * PostgreSQL-backed sliding-window rate limiter safe across multiple application instances.
 * Hashes sensitive keys (email, mobile, IP) so raw identifiers/IPs are not stored in bucket keys.
 * Uses REQUIRES_NEW transactions so failed login/OTP/reset attempts remain persisted even when caller throws.
 */
@Service
public class RateLimitService {

    private final RateLimitRepository rateLimitRepository;
    private final TransactionTemplate requiresNewTx;

    public RateLimitService(
            RateLimitRepository rateLimitRepository,
            PlatformTransactionManager transactionManager
    ) {
        this.rateLimitRepository = rateLimitRepository;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void assertNotBlocked(String operation, String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return;
        }
        String bucketKey = buildBucketKey(operation, rawKey);
        requiresNewTx.executeWithoutResult(status -> {
            Optional<RateLimitBucket> found = rateLimitRepository.findByBucketKeyForUpdate(bucketKey);
            if (found.isPresent()) {
                RateLimitBucket bucket = found.get();
                Instant now = Instant.now();
                if (bucket.getBlockedUntil() != null && bucket.getBlockedUntil().isAfter(now)) {
                    long retryAfter = Math.max(1L, ChronoUnit.SECONDS.between(now, bucket.getBlockedUntil()));
                    throw new OtpRateLimitException("Too many requests; please try again later", retryAfter);
                }
            }
        });
    }

    public void checkAndConsumeAttempt(
            String operation,
            String rawKey,
            int maxAttempts,
            long windowSeconds
    ) {
        if (maxAttempts <= 0 || rawKey == null || rawKey.isBlank()) {
            return;
        }
        String bucketKey = buildBucketKey(operation, rawKey);
        executeWithCreateRetry(() -> {
            Instant now = Instant.now();
            RateLimitBucket bucket = rateLimitRepository.findByBucketKeyForUpdate(bucketKey)
                    .orElseGet(() -> createNewBucket(bucketKey, operation, now));

            if (bucket.getBlockedUntil() != null && bucket.getBlockedUntil().isAfter(now)) {
                long retryAfter = Math.max(1L, ChronoUnit.SECONDS.between(now, bucket.getBlockedUntil()));
                throw new OtpRateLimitException("Too many requests; please try again later", retryAfter);
            }

            if (bucket.getWindowStart().plusSeconds(windowSeconds).isBefore(now)) {
                bucket.setWindowStart(now);
                bucket.setAttemptCount(0);
                bucket.setBlockedUntil(null);
            }

            int nextCount = bucket.getAttemptCount() + 1;
            bucket.setAttemptCount(nextCount);
            bucket.setUpdatedAt(now);

            if (nextCount > maxAttempts) {
                Instant blockedUntil = bucket.getWindowStart().plusSeconds(windowSeconds);
                if (!blockedUntil.isAfter(now)) {
                    blockedUntil = now.plusSeconds(windowSeconds);
                }
                bucket.setBlockedUntil(blockedUntil);
                rateLimitRepository.saveAndFlush(bucket);
                long retryAfter = Math.max(1L, ChronoUnit.SECONDS.between(now, blockedUntil));
                throw new OtpRateLimitException("Too many requests; please try again later", retryAfter);
            }

            rateLimitRepository.saveAndFlush(bucket);
        });
    }

    public void recordFailure(
            String operation,
            String rawKey,
            int maxFailures,
            long windowSeconds
    ) {
        if (maxFailures <= 0 || rawKey == null || rawKey.isBlank()) {
            return;
        }
        String bucketKey = buildBucketKey(operation, rawKey);
        executeWithCreateRetry(() -> {
            Instant now = Instant.now();
            RateLimitBucket bucket = rateLimitRepository.findByBucketKeyForUpdate(bucketKey)
                    .orElseGet(() -> createNewBucket(bucketKey, operation, now));

            if (bucket.getWindowStart().plusSeconds(windowSeconds).isBefore(now)
                    && (bucket.getBlockedUntil() == null || !bucket.getBlockedUntil().isAfter(now))) {
                bucket.setWindowStart(now);
                bucket.setAttemptCount(0);
                bucket.setBlockedUntil(null);
            }

            int nextCount = bucket.getAttemptCount() + 1;
            bucket.setAttemptCount(nextCount);
            bucket.setUpdatedAt(now);
            if (nextCount >= maxFailures) {
                bucket.setBlockedUntil(now.plusSeconds(windowSeconds));
            }
            rateLimitRepository.saveAndFlush(bucket);
        });
    }

    public void resetBucket(String operation, String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return;
        }
        String bucketKey = buildBucketKey(operation, rawKey);
        requiresNewTx.executeWithoutResult(status -> rateLimitRepository.deleteByBucketKey(bucketKey));
    }

    private void executeWithCreateRetry(Runnable action) {
        try {
            requiresNewTx.executeWithoutResult(status -> action.run());
        } catch (DataIntegrityViolationException concurrentInsert) {
            requiresNewTx.executeWithoutResult(status -> action.run());
        }
    }

    private RateLimitBucket createNewBucket(String bucketKey, String operation, Instant now) {
        RateLimitBucket b = new RateLimitBucket();
        b.setBucketKey(bucketKey);
        b.setOperation(operation);
        b.setAttemptCount(0);
        b.setWindowStart(now);
        b.setUpdatedAt(now);
        return b;
    }

    public String buildBucketKey(String operation, String rawKey) {
        return operation + ":" + sha256Hex(rawKey.trim().toLowerCase());
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
