package com.kisannexus.authorization;

import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.FpoMembershipRole;
import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.fpos.FpoMember;
import com.kisannexus.fpos.FpoMemberRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.security.JwtTokenType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves authoritative domain identities (Farmer, Buyer, active FpoMember) strictly
 * from the validated AuthenticatedPrincipal (userId + roleAccountId + activeRole).
 * Never resolves ownership from client-supplied domain IDs.
 */
@Component
public class DomainIdentityResolver {

    private final FarmerRepository farmerRepository;
    private final BuyerRepository buyerRepository;
    private final FpoMemberRepository fpoMemberRepository;

    public DomainIdentityResolver(
            FarmerRepository farmerRepository,
            BuyerRepository buyerRepository,
            FpoMemberRepository fpoMemberRepository
    ) {
        this.farmerRepository = farmerRepository;
        this.buyerRepository = buyerRepository;
        this.fpoMemberRepository = fpoMemberRepository;
    }

    public void requireActiveRole(AuthenticatedPrincipal principal, UserRole expectedRole) {
        if (principal == null
                || principal.tokenType() != JwtTokenType.ACCESS
                || principal.userId() == null
                || principal.roleAccountId() == null
                || !expectedRole.name().equals(principal.activeRole())) {
            throw new AccessDeniedException("Active " + expectedRole + " role session is required");
        }
    }

    @Transactional(readOnly = true)
    public Farmer requireActiveFarmer(AuthenticatedPrincipal principal) {
        requireActiveRole(principal, UserRole.FARMER);
        return farmerRepository.findByRoleAccountIdAndRoleAccountUserIdAndRoleAccountRoleStatus(
                        principal.roleAccountId(),
                        principal.userId(),
                        RoleStatus.ACTIVE
                )
                .orElseThrow(() -> new AccessDeniedException("Active farmer profile not found for authenticated principal"));
    }

    @Transactional(readOnly = true)
    public Buyer requireActiveBuyer(AuthenticatedPrincipal principal) {
        requireActiveRole(principal, UserRole.BUYER);
        return buyerRepository.findByRoleAccountIdAndRoleAccountUserIdAndRoleAccountRoleStatus(
                        principal.roleAccountId(),
                        principal.userId(),
                        RoleStatus.ACTIVE
                )
                .orElseThrow(() -> new AccessDeniedException("Active buyer profile not found for authenticated principal"));
    }

    @Transactional(readOnly = true)
    public FpoMember requireActiveFpoMembership(
            AuthenticatedPrincipal principal,
            Long fpoId,
            boolean requireAdminRole
    ) {
        requireActiveRole(principal, UserRole.FPO);
        if (fpoId == null) {
            throw new AccessDeniedException("Target FPO identifier is required");
        }
        FpoMember membership = fpoMemberRepository.findActiveMembership(
                        fpoId,
                        principal.roleAccountId(),
                        principal.userId(),
                        MembershipStatus.ACTIVE,
                        RoleStatus.ACTIVE
                )
                .orElseThrow(() -> new AccessDeniedException("Active membership for FPO is required"));

        if (requireAdminRole && membership.getMembershipRole() != FpoMembershipRole.ADMIN) {
            throw new AccessDeniedException("FPO ADMIN membership is required for this operation");
        }
        return membership;
    }
}
