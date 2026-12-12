package com.kisannexus.farmers;

import com.kisannexus.common.enums.BuyerType;
import com.kisannexus.common.enums.RequirementStatus;
import com.kisannexus.farmers.dto.FarmerStage6Dtos.*;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/farmer/marketplace")
public class FarmerMarketplaceController {

    private final FarmerMarketplaceService marketplaceService;

    public FarmerMarketplaceController(FarmerMarketplaceService marketplaceService) {
        this.marketplaceService = marketplaceService;
    }

    @GetMapping("/buyers")
    public ResponseEntity<DiscoverBuyersResponse> discoverBuyers(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) BuyerType buyerCategory,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String variety,
            @RequestParam(required = false) String location,
            @RequestParam(defaultValue = "false") boolean verifiedOnly,
            @RequestParam(defaultValue = "nameAsc") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        return ResponseEntity.ok(marketplaceService.discoverBuyers(
                principal, q, buyerCategory, crop, variety, location, verifiedOnly, sort, page, size));
    }

    @GetMapping("/buyers/{buyerId}")
    public ResponseEntity<PublicBuyerDetailDto> getBuyerProfile(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long buyerId
    ) {
        return ResponseEntity.ok(marketplaceService.getBuyerProfile(principal, buyerId));
    }

    @GetMapping("/requirements")
    public ResponseEntity<ExploreRequirementsResponse> exploreRequirements(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String cropCategory,
            @RequestParam(required = false) String variety,
            @RequestParam(required = false) BuyerType buyerCategory,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) RequirementStatus status,
            @RequestParam(required = false) BigDecimal minQty,
            @RequestParam(required = false) BigDecimal maxQty,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate requiredBefore,
            @RequestParam(defaultValue = "requiredByAsc") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "12") int size
    ) {
        return ResponseEntity.ok(marketplaceService.exploreRequirements(
                principal, q, cropCategory, variety, buyerCategory, location, status,
                minQty, maxQty, requiredBefore, sort, page, size));
    }

    @GetMapping("/requirements/{requirementId}")
    public ResponseEntity<RequirementDetailResponse> getRequirementDetail(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long requirementId
    ) {
        return ResponseEntity.ok(marketplaceService.getRequirementDetail(principal, requirementId));
    }

    @GetMapping("/eligible-supplies")
    public ResponseEntity<List<EligibleSupplyOptionDto>> listEligibleSupplies(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(marketplaceService.listEligibleSupplies(principal));
    }

    @GetMapping("/matches")
    public ResponseEntity<SmartMatchingDashboardResponse> listMatches(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String tier,
            @RequestParam(required = false) BigDecimal minQty,
            @RequestParam(defaultValue = "true") boolean refresh
    ) {
        return ResponseEntity.ok(marketplaceService.getSmartMatchesDashboard(
                principal, crop, location, tier, minQty, refresh));
    }

    @PostMapping("/matches/evaluate")
    public ResponseEntity<SmartMatchingDashboardResponse> evaluateMatches(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(marketplaceService.getSmartMatchesDashboard(
                principal, null, null, null, null, true));
    }

    @GetMapping("/matches/{matchId}")
    public ResponseEntity<MatchDetailResponse> getMatchDetail(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long matchId
    ) {
        return ResponseEntity.ok(marketplaceService.getMatchDetail(principal, matchId));
    }

    @GetMapping("/inquiries")
    public ResponseEntity<List<BuyerInquiryDto>> listInquiries(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(marketplaceService.listMyInquiries(principal));
    }

    @PostMapping("/inquiries")
    public ResponseEntity<BuyerInquiryDto> submitInquiry(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody BuyerInquiryCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(marketplaceService.submitInquiry(principal, request));
    }

    @GetMapping("/inquiries/{inquiryId}")
    public ResponseEntity<BuyerInquiryDto> getInquiryDetail(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long inquiryId
    ) {
        return ResponseEntity.ok(marketplaceService.getInquiryDetail(principal, inquiryId));
    }

    @PostMapping("/inquiries/{inquiryId}/messages")
    public ResponseEntity<BuyerInquiryDto> sendInquiryMessage(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long inquiryId,
            @Valid @RequestBody InquiryMessageSendRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(marketplaceService.sendInquiryMessage(principal, inquiryId, request));
    }

    @PatchMapping("/inquiries/{inquiryId}/withdraw")
    public ResponseEntity<BuyerInquiryDto> withdrawInquiry(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long inquiryId
    ) {
        return ResponseEntity.ok(marketplaceService.withdrawInquiry(principal, inquiryId));
    }

    @GetMapping("/connections")
    public ResponseEntity<List<BuyerConnectionDto>> listConnections(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(marketplaceService.listMyConnections(principal));
    }

    @PostMapping("/connections")
    public ResponseEntity<BuyerConnectionDto> requestConnection(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody BuyerConnectionCreateRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(marketplaceService.requestConnection(principal, request));
    }

    @PatchMapping("/connections/{connectionId}/status")
    public ResponseEntity<BuyerConnectionDto> updateConnectionStatus(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long connectionId,
            @Valid @RequestBody BuyerConnectionStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(marketplaceService.updateConnectionStatusByFarmer(principal, connectionId, request));
    }
}
