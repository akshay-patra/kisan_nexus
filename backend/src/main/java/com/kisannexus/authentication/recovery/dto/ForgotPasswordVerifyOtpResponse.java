package com.kisannexus.authentication.recovery.dto;

public record ForgotPasswordVerifyOtpResponse(
        boolean verified,
        String resetToken,
        long expiresIn,
        String message
) {
}
