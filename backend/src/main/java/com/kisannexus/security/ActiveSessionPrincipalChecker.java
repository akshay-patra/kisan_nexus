package com.kisannexus.security;

/**
 * Verifies against backend account/role persistence that an ACCESS token principal
 * still corresponds to an active identity, an active role account, and the expected role.
 */
public interface ActiveSessionPrincipalChecker {

    enum AccountValidationResult {
        ACTIVE,
        INACTIVE,
        INVALID
    }

    AccountValidationResult validateAccessPrincipal(Long userId, Long roleAccountId, String activeRole);

    default AccountValidationResult validateAccessPrincipal(
            Long userId,
            Long roleAccountId,
            String activeRole,
            Long tokenVersion
    ) {
        return validateAccessPrincipal(userId, roleAccountId, activeRole);
    }
}
