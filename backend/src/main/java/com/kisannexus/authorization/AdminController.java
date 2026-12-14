package com.kisannexus.authorization;

import com.kisannexus.buyers.BuyerStage4Service;
import com.kisannexus.buyers.dto.BuyerStage4Dtos;
import com.kisannexus.common.enums.SupplyEvidenceStatus;
import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.orders.OrderService;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyStage5Service;
import com.kisannexus.supply.dto.SupplyStage5Dtos;
import jakarta.validation.Valid;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final SupplyStage5Service supplyStage5Service;
    private final BuyerStage4Service buyerStage4Service;

    public AdminController(
            AdminService adminService,
            SupplyStage5Service supplyStage5Service,
            BuyerStage4Service buyerStage4Service
    ) {
        this.adminService = adminService;
        this.supplyStage5Service = supplyStage5Service;
        this.buyerStage4Service = buyerStage4Service;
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

    @GetMapping("/supply")
    public ResponseEntity<List<SupplyStage5Dtos.SupplyDetailDto>> listSupplyForVerification(
            @RequestParam(required = false) SupplyStatus status,
            @RequestParam(required = false) SupplyEvidenceStatus verificationStatus
    ) {
        return ResponseEntity.ok(supplyStage5Service.listSuppliesForAdmin(status, verificationStatus));
    }

    @GetMapping("/supply/{listingId}")
    public ResponseEntity<SupplyStage5Dtos.SupplyDetailDto> getSupplyDetailForAdmin(
            @PathVariable Long listingId
    ) {
        return ResponseEntity.ok(supplyStage5Service.getSupplyDetailForAdmin(listingId));
    }

    @GetMapping("/supply/{listingId}/images/{imageId}")
    public ResponseEntity<byte[]> getSupplyImageForAdmin(
            @PathVariable Long listingId,
            @PathVariable Long imageId
    ) {
        SupplyStage5Service.ImageBinaryPayload payload = supplyStage5Service.loadSupplyImageForAdmin(listingId, imageId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(payload.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.filename() + "\"")
                .body(payload.bytes());
    }

    @PatchMapping("/buyers/{buyerId}/verify")
    public ResponseEntity<BuyerStage4Dtos.BuyerFullProfileDto> verifyBuyerAccount(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long buyerId,
            @Valid @RequestBody BuyerStage4Dtos.AdminBuyerVerificationDecisionRequest request
    ) {
        return ResponseEntity.ok(
                buyerStage4Service.adminDecideBuyerVerification(principal, buyerId, request)
        );
    }

    @PatchMapping("/buyers/documents/{docId}/review")
    public ResponseEntity<BuyerStage4Dtos.BuyerDocumentDto> reviewBuyerDocument(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long docId,
            @Valid @RequestBody BuyerStage4Dtos.AdminBuyerVerificationDecisionRequest request
    ) {
        return ResponseEntity.ok(
                buyerStage4Service.adminReviewBuyerDocument(principal, docId, request)
        );
    }
}
