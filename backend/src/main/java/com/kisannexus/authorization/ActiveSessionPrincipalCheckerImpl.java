package com.kisannexus.authorization;

import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.security.ActiveSessionPrincipalChecker;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.Optional;

/**
 * Validates that an ACCESS JWT's userId, roleAccountId, and activeRole correspond to an
 * active persisted User and active RoleAccount in PostgreSQL.
 */
@Component
public class ActiveSessionPrincipalCheckerImpl implements ActiveSessionPrincipalChecker {

    private final RoleAccountRepository roleAccountRepository;

    public ActiveSessionPrincipalCheckerImpl(RoleAccountRepository roleAccountRepository) {
        this.roleAccountRepository = roleAccountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public AccountValidationResult validateAccessPrincipal(Long userId, Long roleAccountId, String activeRole) {
        return validateAccessPrincipal(userId, roleAccountId, activeRole, null);
    }

    @Override
    @Transactional(readOnly = true)
    public AccountValidationResult validateAccessPrincipal(
            Long userId,
            Long roleAccountId,
            String activeRole,
            Long tokenVersion
    ) {
        if (userId == null || roleAccountId == null || activeRole == null || activeRole.isBlank()) {
            return AccountValidationResult.INVALID;
        }
        Optional<RoleAccount> found = roleAccountRepository.findByIdAndUserIdWithUser(roleAccountId, userId);
        if (found.isEmpty()) {
            return AccountValidationResult.INVALID;
        }
        RoleAccount roleAccount = found.get();
        if (!roleAccount.getRole().name().equals(activeRole)) {
            return AccountValidationResult.INVALID;
        }
        Long currentTokenVersion = roleAccount.getUser().getTokenVersion();
        if (tokenVersion == null || !Objects.equals(currentTokenVersion, tokenVersion)) {
            return AccountValidationResult.INVALID;
        }
        if (roleAccount.getUser().getIdentityStatus() != IdentityStatus.ACTIVE
                || roleAccount.getRoleStatus() != RoleStatus.ACTIVE) {
            return AccountValidationResult.INACTIVE;
        }
        return AccountValidationResult.ACTIVE;
    }
}
