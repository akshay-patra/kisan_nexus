package com.kisannexus.authentication.dto;

public record RefreshResponse(
        String accessToken,
        String tokenType,
        Long expiresIn,
        LoginResponse.RoleAccountSummary selectedRole,
        String message
) {
}
