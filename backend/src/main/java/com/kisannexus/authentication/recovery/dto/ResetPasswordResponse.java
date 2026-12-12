package com.kisannexus.authentication.recovery.dto;

public record ResetPasswordResponse(
        boolean success,
        String message
) {
}
