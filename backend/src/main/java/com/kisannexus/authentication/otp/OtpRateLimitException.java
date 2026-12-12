package com.kisannexus.authentication.otp;

/**
 * Thrown when OTP send or resend requests exceed cooldown or hourly rate limits.
 */
public class OtpRateLimitException extends RuntimeException {

    private final long retryAfterSeconds;

    public OtpRateLimitException(String message) {
        this(message, 0L);
    }

    public OtpRateLimitException(String message, long retryAfterSeconds) {
        super(message);
        this.retryAfterSeconds = Math.max(0L, retryAfterSeconds);
    }

    public long getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
