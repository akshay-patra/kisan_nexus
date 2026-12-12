package com.kisannexus.authentication.recovery.dto;

public record ForgotPasswordResponse(
        boolean success,
        String message
) {
}
