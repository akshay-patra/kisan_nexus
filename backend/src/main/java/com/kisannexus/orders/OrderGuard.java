package com.kisannexus.orders;

import com.kisannexus.common.enums.MembershipStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.security.AuthenticatedPrincipal;
import org.springframework.stereotype.Component;

/**
 * Reusable Spring Security authorization guard verifying relationship-scoped access to Orders.
 */
@Component("orderGuard")
public class OrderGuard {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    public OrderGuard(
            OrderRepository orderRepository,
            OrderItemRepository orderItemRepository
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
    }

    public boolean canAccess(Long orderId, AuthenticatedPrincipal principal) {
        if (orderId == null || principal == null || principal.activeRole() == null) {
            return false;
        }
        String role = principal.activeRole();
        if (UserRole.ADMIN.name().equals(role)) {
            return true;
        }
        if (principal.roleAccountId() == null) {
            return false;
        }
        if (UserRole.BUYER.name().equals(role)) {
            return orderRepository.existsByIdAndBuyerRoleAccountId(orderId, principal.roleAccountId());
        }
        if (UserRole.FARMER.name().equals(role)) {
            return orderItemRepository.existsByOrderIdAndSupplyListingFarmerRoleAccountId(
                    orderId, principal.roleAccountId());
        }
        if (UserRole.FPO.name().equals(role)) {
            return orderItemRepository.existsFpoOrderAccess(
                    orderId, principal.roleAccountId(), MembershipStatus.ACTIVE);
        }
        return false;
    }
}
