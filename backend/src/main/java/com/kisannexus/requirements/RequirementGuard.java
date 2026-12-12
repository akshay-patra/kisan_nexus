package com.kisannexus.requirements;

import com.kisannexus.common.enums.UserRole;
import com.kisannexus.security.AuthenticatedPrincipal;

import org.springframework.stereotype.Component;

/**
 * Reusable Spring Security authorization guard for BuyerRequirement ownership checks.
 */
@Component("requirementGuard")
public class RequirementGuard {

    private final RequirementRepository requirementRepository;

    public RequirementGuard(RequirementRepository requirementRepository) {
        this.requirementRepository = requirementRepository;
    }

    public boolean isOwner(Long requirementId, AuthenticatedPrincipal principal) {
        if (requirementId == null || principal == null || principal.roleAccountId() == null) {
            return false;
        }
        if (!UserRole.BUYER.name().equals(principal.activeRole())) {
            return false;
        }
        return requirementRepository.existsByIdAndBuyerRoleAccountId(requirementId, principal.roleAccountId());
    }
}
