package com.kisannexus.authentication.otp;

/**
 * Pluggable transport interface for delivering OTP codes without coupling OTP business logic
 * to a specific transactional email provider.
 */
public interface OtpSender {

    void sendOtp(String destination, String otp, OtpPurpose purpose);
}
