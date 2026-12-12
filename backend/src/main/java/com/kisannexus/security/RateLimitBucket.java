package com.kisannexus.security;

import jakarta.persistence.*;

import java.time.Instant;

/**
 * Shared PostgreSQL-backed sliding-window rate limit counter compatible with multi-instance deployments.
 */
@Entity
@Table(
    name = "rate_limit_buckets",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_rate_limit_bucket_key", columnNames = {"bucket_key"})
    },
    indexes = {
        @Index(name = "idx_rate_limit_blocked_until", columnList = "blocked_until")
    }
)
public class RateLimitBucket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bucket_key", nullable = false, unique = true, length = 255)
    private String bucketKey;

    @Column(nullable = false, length = 64)
    private String operation;

    @Column(name = "attempt_count", nullable = false)
    private Integer attemptCount = 0;

    @Column(name = "window_start", nullable = false)
    private Instant windowStart;

    @Column(name = "blocked_until")
    private Instant blockedUntil;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public RateLimitBucket() {
    }

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (windowStart == null) {
            windowStart = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (attemptCount == null) {
            attemptCount = 0;
        }
    }

    public Long getId() {
        return id;
    }

    public String getBucketKey() {
        return bucketKey;
    }

    public void setBucketKey(String bucketKey) {
        this.bucketKey = bucketKey;
    }

    public String getOperation() {
        return operation;
    }

    public void setOperation(String operation) {
        this.operation = operation;
    }

    public Integer getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(Integer attemptCount) {
        this.attemptCount = attemptCount;
    }

    public Instant getWindowStart() {
        return windowStart;
    }

    public void setWindowStart(Instant windowStart) {
        this.windowStart = windowStart;
    }

    public Instant getBlockedUntil() {
        return blockedUntil;
    }

    public void setBlockedUntil(Instant blockedUntil) {
        this.blockedUntil = blockedUntil;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
