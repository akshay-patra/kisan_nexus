package com.kisannexus.farmers;

import com.kisannexus.common.enums.OrderIssueCategory;
import com.kisannexus.common.enums.ShipmentEventType;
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

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/farmer/stage7")
public class FarmerStage7Controller {

    private final OfferManagementService offerService;
    private final FarmerOrderFulfilmentService fulfilmentService;
    private final PrivateStorageService storageService;

    public FarmerStage7Controller(
            OfferManagementService offerService,
            FarmerOrderFulfilmentService fulfilmentService,
            PrivateStorageService storageService
    ) {
        this.offerService = offerService;
        this.fulfilmentService = fulfilmentService;
        this.storageService = storageService;
    }

    // -------------------------------------------------------------------------
    // Bids, Offers & Negotiations
    // -------------------------------------------------------------------------

    @GetMapping("/offers")
    public ResponseEntity<BidsOverviewResponse> getBidsOverview(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(offerService.getFarmerBidsOverview(principal));
    }

    @GetMapping("/offers/{offerId}")
    public ResponseEntity<OfferDto> getOfferDetail(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId
    ) {
        return ResponseEntity.ok(offerService.getOfferDetailForFarmer(principal, offerId));
    }

    @PostMapping("/offers")
    public ResponseEntity<OfferDto> submitFarmerOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody FarmerSubmitOfferRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(offerService.submitFarmerOffer(principal, request));
    }

    @PostMapping("/offers/{offerId}/counter")
    public ResponseEntity<OfferDto> counterOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId,
            @Valid @RequestBody CounterOfferRequest request
    ) {
        return ResponseEntity.ok(offerService.farmerCounterOffer(principal, offerId, request));
    }

    @PostMapping("/offers/{offerId}/accept")
    public ResponseEntity<OfferDto> acceptOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId,
            @RequestBody(required = false) OfferDecisionRequest request
    ) {
        return ResponseEntity.ok(offerService.farmerAcceptOffer(principal, offerId, request));
    }

    @PostMapping("/offers/{offerId}/reject")
    public ResponseEntity<OfferDto> rejectOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId,
            @RequestBody(required = false) OfferDecisionRequest request
    ) {
        return ResponseEntity.ok(offerService.farmerRejectOffer(principal, offerId, request));
    }

    @PostMapping("/offers/{offerId}/withdraw")
    public ResponseEntity<OfferDto> withdrawOffer(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long offerId,
            @RequestBody(required = false) OfferDecisionRequest request
    ) {
        return ResponseEntity.ok(offerService.farmerWithdrawOffer(principal, offerId, request));
    }

    // -------------------------------------------------------------------------
    // Orders, Preparation, Pickups, Delivery & Issues
    // -------------------------------------------------------------------------

    @GetMapping("/orders")
    public ResponseEntity<OrdersDashboardResponse> getOrdersDashboard(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(fulfilmentService.getFarmerOrdersDashboard(principal));
    }

    @GetMapping("/orders/{orderId}")
    public ResponseEntity<OrderDetailDto> getOrderDetail(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(fulfilmentService.getOrderDetailForFarmer(principal, orderId));
    }

    @PutMapping("/orders/{orderId}/preparation")
    public ResponseEntity<OrderDetailDto> updatePreparation(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody UpdatePreparationRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.updateOrderPreparation(principal, orderId, request));
    }

    @PutMapping("/orders/{orderId}/pickup")
    public ResponseEntity<OrderDetailDto> schedulePickup(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody SchedulePickupRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.schedulePickup(principal, orderId, request));
    }

    @PostMapping("/orders/{orderId}/pickup/cancel")
    public ResponseEntity<OrderDetailDto> cancelPickup(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(fulfilmentService.cancelPickup(principal, orderId));
    }

    @PostMapping(value = "/orders/{orderId}/milestones", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OrderDetailDto> recordMilestoneJson(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody DeliveryMilestoneRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.recordDeliveryMilestone(principal, orderId, request, null));
    }

    @PostMapping(value = "/orders/{orderId}/milestones", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<OrderDetailDto> recordMilestoneMultipart(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @RequestParam ShipmentEventType eventType,
            @RequestParam(required = false) String locationText,
            @RequestParam(required = false) String description,
            @RequestParam(required = false) BigDecimal deliveredQuantity,
            @RequestParam(required = false) String deliveryRemarks,
            @RequestPart(value = "proofFile", required = false) MultipartFile proofFile
    ) {
        DeliveryMilestoneRequest req = new DeliveryMilestoneRequest(
                eventType, locationText, description, deliveredQuantity, deliveryRemarks);
        return ResponseEntity.ok(fulfilmentService.recordDeliveryMilestone(principal, orderId, req, proofFile));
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

    @PatchMapping("/orders/{orderId}/status")
    public ResponseEntity<OrderDetailDto> transitionOrderStatus(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody OrderStatusUpdateRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.transitionOrderStatus(principal, orderId, request));
    }

    @GetMapping("/issues")
    public ResponseEntity<List<OrderIssueDto>> listIssues(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(fulfilmentService.listFarmerIssues(principal));
    }

    @PostMapping(value = "/orders/{orderId}/issues", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<OrderIssueDto> reportIssueJson(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody CreateOrderIssueRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fulfilmentService.reportIssue(principal, orderId, request, null));
    }

    @PostMapping(value = "/orders/{orderId}/issues", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<OrderIssueDto> reportIssueMultipart(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @RequestParam OrderIssueCategory category,
            @RequestParam String description,
            @RequestPart(value = "evidenceFile", required = false) MultipartFile evidenceFile
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(fulfilmentService.reportIssue(principal, orderId,
                        new CreateOrderIssueRequest(category, description), evidenceFile));
    }

    @PatchMapping("/issues/{issueId}")
    public ResponseEntity<OrderIssueDto> updateIssue(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long issueId,
            @Valid @RequestBody ResolveOrderIssueRequest request
    ) {
        return ResponseEntity.ok(fulfilmentService.updateOrResolveIssue(principal, issueId, request));
    }

    // Commented by agent, reason: Remove duplicate getIssueEvidence endpoint auto-merged from feature/Design (keep hashed storage version above)
    // @GetMapping("/issues/{issueId}/evidence")
    // public ResponseEntity<byte[]> getIssueEvidence(
    //         @AuthenticationPrincipal AuthenticatedPrincipal principal,
    //         @PathVariable Long issueId
    // ) {
    //     FarmerOrderFulfilmentService.IssueEvidenceContent evidence =
    //             fulfilmentService.loadIssueEvidence(principal, issueId);
    //     MediaType type = evidence.contentType() != null
    //             ? MediaType.parseMediaType(evidence.contentType())
    //             : MediaType.APPLICATION_OCTET_STREAM;
    //     return ResponseEntity.ok().contentType(type).cacheControl(CacheControl.noStore()).body(evidence.bytes());
    // }
    // End commented by agent
}
