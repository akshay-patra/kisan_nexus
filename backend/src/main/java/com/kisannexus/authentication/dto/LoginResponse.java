package com.kisannexus.authentication.dto;

import com.kisannexus.common.enums.UserRole;

import java.util.List;

public class LoginResponse {

    private Long userId;
    private String fullName;
    private String mobileNumber;
    private String email;
    private String accessToken;
    private String preAuthToken;
    private String tokenType;
    private Long expiresIn;
    private boolean requiresRoleSelection;
    private boolean requiresRoleCreation;
    private RoleAccountSummary selectedRole;
    private List<RoleAccountSummary> availableRoles;
    private String message;

    public LoginResponse(
            Long userId,
            String fullName,
            String mobileNumber,
            String email,
            String accessToken,
            String preAuthToken,
            String tokenType,
            Long expiresIn,
            boolean requiresRoleSelection,
            boolean requiresRoleCreation,
            RoleAccountSummary selectedRole,
            List<RoleAccountSummary> availableRoles,
            String message
    ) {
        this.userId = userId;
        this.fullName = fullName;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.accessToken = accessToken;
        this.preAuthToken = preAuthToken;
        this.tokenType = tokenType;
        this.expiresIn = expiresIn;
        this.requiresRoleSelection = requiresRoleSelection;
        this.requiresRoleCreation = requiresRoleCreation;
        this.selectedRole = selectedRole;
        this.availableRoles = availableRoles;
        this.message = message;
    }

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public String getEmail() {
        return email;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public String getPreAuthToken() {
        return preAuthToken;
    }

    public String getTokenType() {
        return tokenType;
    }

    public Long getExpiresIn() {
        return expiresIn;
    }

    public boolean isRequiresRoleSelection() {
        return requiresRoleSelection;
    }

    public boolean isRequiresRoleCreation() {
        return requiresRoleCreation;
    }

    public RoleAccountSummary getSelectedRole() {
        return selectedRole;
    }

    public List<RoleAccountSummary> getAvailableRoles() {
        return availableRoles;
    }

    public String getMessage() {
        return message;
    }

    public record RoleAccountSummary(
            Long roleAccountId,
            UserRole role,
            String email,
            boolean emailVerified,
            boolean profileCompleted
    ) {
    }
}
