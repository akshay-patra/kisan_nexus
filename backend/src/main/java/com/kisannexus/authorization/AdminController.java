package com.kisannexus.authorization;

import com.kisannexus.orders.OrderService;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyStage5Service;
import com.kisannexus.supply.dto.SupplyStage5Dtos;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final SupplyStage5Service supplyStage5Service;

    public AdminController(AdminService adminService, SupplyStage5Service supplyStage5Service) {
        this.adminService = adminService;
        this.supplyStage5Service = supplyStage5Service;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<AdminService.AdminDashboardSummary> dashboard() {
        return ResponseEntity.ok(adminService.getDashboardSummary());
    }

    @GetMapping("/overview")
    public ResponseEntity<AdminService.AdminPlatformOverview> overview() {
        return ResponseEntity.ok(adminService.getPlatformOverview());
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

    @PatchMapping("/supply/{listingId}/verify")
    public ResponseEntity<SupplyStage5Dtos.SupplyDetailDto> verifySupplyEvidence(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long listingId,
            @Valid @RequestBody SupplyStage5Dtos.AdminVerificationDecisionRequest request
    ) {
        return ResponseEntity.ok(
                supplyStage5Service.applyAdminVerificationDecision(principal, listingId, request)
        );
    }
}
