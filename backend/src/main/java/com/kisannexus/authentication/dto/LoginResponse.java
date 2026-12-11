package com.kisannexus.authentication.dto;

import com.kisannexus.common.enums.UserRole;

import java.util.List;

public class LoginResponse {

    private Long userId;
    private String fullName;
    private String mobileNumber;
    private boolean requiresRoleSelection;
    private boolean requiresRoleCreation;
    private RoleAccountSummary selectedRole;
    private List<RoleAccountSummary> availableRoles;
    private String message;

    public LoginResponse(
            Long userId,
            String fullName,
            String mobileNumber,
            boolean requiresRoleSelection,
            boolean requiresRoleCreation,
            RoleAccountSummary selectedRole,
            List<RoleAccountSummary> availableRoles,
            String message
    ) {
        this.userId = userId;
        this.fullName = fullName;
        this.mobileNumber = mobileNumber;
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
