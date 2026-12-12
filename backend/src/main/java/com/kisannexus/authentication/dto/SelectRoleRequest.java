package com.kisannexus.authentication.dto;

import jakarta.validation.constraints.NotNull;

public class SelectRoleRequest {

    @NotNull(message = "Role account ID is required")
    private Long roleAccountId;

    public Long getRoleAccountId() {
        return roleAccountId;
    }

    public void setRoleAccountId(Long roleAccountId) {
        this.roleAccountId = roleAccountId;
    }
}
