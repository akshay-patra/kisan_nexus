package com.kisannexus.fpos;

import com.kisannexus.aggregation.AggregationRepository;
import com.kisannexus.common.enums.FpoMembershipRole;
import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.security.AuthenticatedPrincipal;

import org.springframework.stereotype.Component;

/**
 * Reusable Spring Security authorization guard for FPO membership and aggregation checks.
 */
@Component("fpoGuard")
public class FpoGuard {

    private final FpoMemberRepository fpoMemberRepository;
    private final AggregationRepository aggregationRepository;

    public FpoGuard(
            FpoMemberRepository fpoMemberRepository,
            AggregationRepository aggregationRepository
    ) {
        this.fpoMemberRepository = fpoMemberRepository;
        this.aggregationRepository = aggregationRepository;
    }

    public boolean isActiveMember(Long fpoId, AuthenticatedPrincipal principal) {
        if (fpoId == null || principal == null || principal.roleAccountId() == null || principal.userId() == null) {
            return false;
        }
        if (!UserRole.FPO.name().equals(principal.activeRole())) {
            return false;
        }
        return fpoMemberRepository.findActiveMembership(
                fpoId,
                principal.roleAccountId(),
                principal.userId(),
                MembershipStatus.ACTIVE,
                RoleStatus.ACTIVE
        ).isPresent();
    }

    public boolean isActiveAdmin(Long fpoId, AuthenticatedPrincipal principal) {
        if (fpoId == null || principal == null || principal.roleAccountId() == null || principal.userId() == null) {
            return false;
        }
        if (!UserRole.FPO.name().equals(principal.activeRole())) {
            return false;
        }
        return fpoMemberRepository.findActiveMembership(
                fpoId,
                principal.roleAccountId(),
                principal.userId(),
                MembershipStatus.ACTIVE,
                RoleStatus.ACTIVE
        ).map(m -> m.getMembershipRole() == FpoMembershipRole.ADMIN).orElse(false);
    }

    public boolean canManageAggregation(Long aggregationId, AuthenticatedPrincipal principal) {
        if (aggregationId == null || principal == null || principal.roleAccountId() == null) {
            return false;
        }
        if (!UserRole.FPO.name().equals(principal.activeRole())) {
            return false;
        }
        return aggregationRepository.existsActiveFpoMemberAccess(
                aggregationId,
                principal.roleAccountId(),
                MembershipStatus.ACTIVE
        );
    }
}
