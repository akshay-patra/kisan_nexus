package com.kisannexus.buyers;

import com.kisannexus.farmers.dto.FarmerStage7Dtos.*;
import com.kisannexus.orders.FarmerOrderFulfilmentService;
import com.kisannexus.orders.OfferManagementService;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Shared Buyer-Portal endpoints integrated with Stage 7 offers, negotiations, orders,
 * delivery confirmation, and issue management.
 */
@RestController
@RequestMapping("/api/buyer/stage7")
public class BuyerStage7Controller {

    private final OfferManagementService offerService;
    private final FarmerOrderFulfilmentService fulfilmentService;

    public BuyerStage7Controller(
            OfferManagementService offerService,
            FarmerOrderFulfilmentService fulfilmentService
    ) {
        this.offerService = offerService;
        this.fulfilmentService = fulfilmentService;
    }

    @GetMapping("/offers")
    public ResponseEntity<List<OfferDto>> listOffers(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(offerService.listBuyerOffers(principal));
    }

    @PostMapping("/offers")
    public ResponseEntity<OfferDto> submitOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody BuyerCreateOfferRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(offerService.submitBuyerOffer(principal, request));
    }

    @PostMapping("/offers/{offerId}/counter")
    public ResponseEntity<OfferDto> counterOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId,
            @Valid @RequestBody CounterOfferRequest request
    ) {
        return ResponseEntity.ok(offerService.buyerCounterOffer(principal, offerId, request));
    }

    @PostMapping("/offers/{offerId}/accept")
    public ResponseEntity<OfferDto> acceptOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId,
            @RequestBody(required = false) OfferDecisionRequest request
    ) {
        return ResponseEntity.ok(offerService.buyerAcceptOffer(principal, offerId, request));
    }

    @PostMapping("/offers/{offerId}/reject")
    public ResponseEntity<OfferDto> rejectOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId,
            @RequestBody(required = false) OfferDecisionRequest request
    ) {
        return ResponseEntity.ok(offerService.buyerRejectOffer(principal, offerId, request));
    }

    @GetMapping("/orders")
    public ResponseEntity<OrdersDashboardResponse> listOrders(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(fulfilmentService.getBuyerOrdersDashboard(principal));
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<OrderDetailDto> getOrderDetail(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(fulfilmentService.getOrderDetailForBuyer(principal, orderId));
    }

    @PostMapping("/orders/{orderId}/confirm-delivery")
    public ResponseEntity<OrderDetailDto> confirmDelivery(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody ConfirmDeliveryReceiptRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.buyerConfirmDeliveryReceipt(principal, orderId, request));
    }

    @PostMapping("/orders/{orderId}/issues")
    public ResponseEntity<OrderIssueDto> reportIssue(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody CreateOrderIssueRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fulfilmentService.reportIssue(principal, orderId, request, null));
    }

    @PatchMapping("/issues/{issueId}")
    public ResponseEntity<OrderIssueDto> updateIssue(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long issueId,
            @Valid @RequestBody ResolveOrderIssueRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.updateOrResolveIssue(principal, issueId, request));
    }
}
