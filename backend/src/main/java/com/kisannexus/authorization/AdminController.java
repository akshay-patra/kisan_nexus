package com.kisannexus.authorization;

import com.kisannexus.orders.OrderService;
import com.kisannexus.security.AuthenticatedPrincipal;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminService.AdminDashboardSummary> dashboard() {
        return ResponseEntity.ok(adminService.getDashboardSummary());
    }

    @GetMapping("/users")
    public ResponseEntity<List<AdminService.AdminUserSummary>> listUsers() {
        return ResponseEntity.ok(adminService.listUsers());
    }

    @PatchMapping("/users/{userId}/status")
    public ResponseEntity<AdminService.AdminUserSummary> updateUserStatus(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long userId,
            @RequestBody AdminService.UpdateIdentityStatusRequest request
    ) {
        return ResponseEntity.ok(adminService.updateIdentityStatus(userId, request, principal));
    }

    @PatchMapping("/roles/{roleAccountId}/status")
    public ResponseEntity<AdminService.AdminRoleSummary> updateRoleStatus(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long roleAccountId,
            @RequestBody AdminService.UpdateRoleStatusRequest request
    ) {
        return ResponseEntity.ok(adminService.updateRoleStatus(roleAccountId, request, principal));
    }

    @GetMapping("/orders")
    public ResponseEntity<List<OrderService.OrderResponse>> listOrders(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(adminService.listAllOrders(principal));
    }

    @PatchMapping("/supply/{listingId}/moderate")
    public ResponseEntity<Void> moderateSupply(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId,
            @RequestBody AdminService.ModerateSupplyRequest request
    ) {
        adminService.moderateSupplyListing(listingId, request, principal);
        return ResponseEntity.noContent().build();
    }
}
