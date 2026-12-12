package com.kisannexus.security;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface RateLimitRepository extends JpaRepository<RateLimitBucket, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM RateLimitBucket r WHERE r.bucketKey = :bucketKey")
    Optional<RateLimitBucket> findByBucketKeyForUpdate(@Param("bucketKey") String bucketKey);

    void deleteByBucketKey(String bucketKey);
}
