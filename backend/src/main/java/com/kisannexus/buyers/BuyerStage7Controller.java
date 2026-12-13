package com.kisannexus.buyers;

import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.farmers.dto.FarmerStage7Dtos.*;
import com.kisannexus.orders.FarmerOrderFulfilmentService;
import com.kisannexus.orders.OfferManagementService;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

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
    private final PrivateStorageService storageService;

    public BuyerStage7Controller(
            OfferManagementService offerService,
            FarmerOrderFulfilmentService fulfilmentService,
            PrivateStorageService storageService
    ) {
        this.offerService = offerService;
        this.fulfilmentService = fulfilmentService;
        this.storageService = storageService;
    }

    @GetMapping("/offers")
    public ResponseEntity<List<OfferDto>> listOffers(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(offerService.listBuyerOffers(principal));
    }

    @GetMapping("/offers/{offerId}")
    public ResponseEntity<OfferDto> getOfferDetail(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId
    ) {
        return ResponseEntity.ok(offerService.getBuyerOfferDetail(principal, offerId));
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

    @PostMapping("/offers/{offerId}/withdraw")
    public ResponseEntity<OfferDto> withdrawOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId,
            @RequestBody(required = false) OfferDecisionRequest request
    ) {
        return ResponseEntity.ok(offerService.buyerWithdrawOffer(principal, offerId, request));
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

    @PostMapping("/orders/{orderId}/cancel")
    public ResponseEntity<OrderDetailDto> cancelOrder(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(fulfilmentService.buyerCancelOrder(principal, orderId));
    }

    @PostMapping("/orders/{orderId}/confirm-delivery")
    public ResponseEntity<OrderDetailDto> confirmDelivery(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody ConfirmDeliveryReceiptRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.buyerConfirmDeliveryReceipt(principal, orderId, request));
    }

    @PostMapping(value = "/orders/{orderId}/issues", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OrderIssueDto> reportIssue(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody CreateOrderIssueRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fulfilmentService.reportIssue(principal, orderId, request, null));
    }

    @PostMapping(value = "/orders/{orderId}/issues", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<OrderIssueDto> reportIssueWithEvidence(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @RequestParam com.kisannexus.common.enums.OrderIssueCategory category,
            @RequestParam String description,
            @RequestPart(value = "evidenceFile", required = false) MultipartFile evidenceFile
    ) {
        CreateOrderIssueRequest request = new CreateOrderIssueRequest(category, description);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fulfilmentService.reportIssue(principal, orderId, request, evidenceFile));
    }

    @PatchMapping("/issues/{issueId}")
    public ResponseEntity<OrderIssueDto> updateIssue(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long issueId,
            @Valid @RequestBody ResolveOrderIssueRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.updateOrResolveIssue(principal, issueId, request));
    }

    @GetMapping("/orders/{orderId}/delivery-proof")
    public ResponseEntity<byte[]> getDeliveryProof(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId
    ) {
        PrivateStorageService.StoredHashedFileResult meta = fulfilmentService.loadDeliveryProof(principal, orderId);
        byte[] bytes = storageService.loadFileBytes(meta.storageKey());
        MediaType mt = meta.contentType() != null
                ? MediaType.parseMediaType(meta.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        return ResponseEntity.ok()
                .contentType(mt)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(meta.originalFileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(bytes);
    }

    @GetMapping("/issues/{issueId}/evidence")
    public ResponseEntity<byte[]> getIssueEvidence(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long issueId
    ) {
        PrivateStorageService.StoredHashedFileResult meta = fulfilmentService.loadIssueEvidence(principal, issueId);
        byte[] bytes = storageService.loadFileBytes(meta.storageKey());
        MediaType mt = meta.contentType() != null
                ? MediaType.parseMediaType(meta.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        return ResponseEntity.ok()
                .contentType(mt)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(meta.originalFileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(bytes);
    }
}
