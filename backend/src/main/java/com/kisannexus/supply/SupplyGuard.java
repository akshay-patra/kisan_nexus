package com.kisannexus.supply;

import com.kisannexus.common.enums.UserRole;
import com.kisannexus.security.AuthenticatedPrincipal;

import org.springframework.stereotype.Component;

/**
 * Reusable Spring Security authorization guard for SupplyListing ownership checks.
 */
@Component("supplyGuard")
public class SupplyGuard {

    private final SupplyRepository supplyRepository;

    public SupplyGuard(SupplyRepository supplyRepository) {
        this.supplyRepository = supplyRepository;
    }

    public boolean isOwner(Long listingId, AuthenticatedPrincipal principal) {
        if (listingId == null || principal == null || principal.roleAccountId() == null) {
            return false;
        }
        if (!UserRole.FARMER.name().equals(principal.activeRole())) {
            return false;
        }
        return supplyRepository.existsByIdAndFarmerRoleAccountId(listingId, principal.roleAccountId());
    }
}
