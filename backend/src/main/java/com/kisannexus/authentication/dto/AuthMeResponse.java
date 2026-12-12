package com.kisannexus.authentication.dto;

import com.kisannexus.common.enums.IdentityStatus;

import java.util.List;
import java.util.Set;

public record AuthMeResponse(
        Long userId,
        String fullName,
        String mobileNumber,
        String email,
        boolean emailVerified,
        boolean mobileVerified,
        IdentityStatus identityStatus,
        LoginResponse.RoleAccountSummary selectedRole,
        List<LoginResponse.RoleAccountSummary> availableRoles,
        Set<String> authorities
) {
}
