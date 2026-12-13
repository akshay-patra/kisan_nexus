package com.kisannexus.communication;

import com.kisannexus.communication.Stage9Dtos.*;
import com.kisannexus.farmers.dto.FarmerStage7Dtos.OrderDetailDto;
import com.kisannexus.farmers.dto.FarmerStage7Dtos.SchedulePickupRequest;
import com.kisannexus.logistics.BuyerReceiptService;
import com.kisannexus.logistics.BuyerReceiptService.*;
import com.kisannexus.orders.FarmerOrderFulfilmentService;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/buyer/stage9")
public class BuyerStage9Controller {

    private final CommunicationAndAccountService service;
    private final FarmerOrderFulfilmentService fulfilmentService;
    private final BuyerReceiptService receiptService;

    public BuyerStage9Controller(
            CommunicationAndAccountService service,
            FarmerOrderFulfilmentService fulfilmentService,
            BuyerReceiptService receiptService
    ) {
        this.service = service;
        this.fulfilmentService = fulfilmentService;
        this.receiptService = receiptService;
    }

    @PostMapping("/orders/{orderId}/pickup")
    public ResponseEntity<OrderDetailDto> requestPickup(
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

    @GetMapping("/orders/{orderId}/receipt")
    public ResponseEntity<ReceiptRecordsDto> getReceiptRecords(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(receiptService.getReceiptRecords(principal, orderId));
    }

    @PostMapping(value = "/orders/{orderId}/quantity-verifications", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<QuantityVerificationDto> recordQuantityVerification(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody QuantityVerificationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(receiptService.recordQuantityVerification(principal, orderId, request, null));
    }

    @PostMapping(value = "/orders/{orderId}/quantity-verifications", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<QuantityVerificationDto> recordQuantityVerificationWithEvidence(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @RequestParam Long orderItemId,
            @RequestParam BigDecimal receivedQuantity,
            @RequestParam BigDecimal acceptedQuantity,
            @RequestParam BigDecimal rejectedQuantity,
            @RequestParam(required = false) BigDecimal dispatchedQuantity,
            @RequestParam(required = false) String notes,
            @RequestPart(value = "evidence", required = false) MultipartFile evidence
    ) {
        QuantityVerificationRequest request = new QuantityVerificationRequest(
                orderItemId, receivedQuantity, acceptedQuantity, rejectedQuantity, dispatchedQuantity, notes);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(receiptService.recordQuantityVerification(principal, orderId, request, evidence));
    }

    @PostMapping(value = "/orders/{orderId}/quality-inspections", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<QualityInspectionDto> recordQualityInspection(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @Valid @RequestBody QualityInspectionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(receiptService.recordQualityInspection(principal, orderId, request, null));
    }

    @PostMapping(value = "/orders/{orderId}/quality-inspections", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<QualityInspectionDto> recordQualityInspectionWithEvidence(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @RequestParam Long orderItemId,
            @RequestParam com.kisannexus.common.enums.OrderQualityInspectionResult result,
            @RequestParam(required = false) com.kisannexus.common.enums.QualityGrade observedGrade,
            @RequestParam(required = false) String visualCondition,
            @RequestParam(required = false) BigDecimal moisturePercent,
            @RequestParam(required = false) String packagingCondition,
            @RequestParam(required = false) String notes,
            @RequestPart(value = "evidence", required = false) MultipartFile evidence
    ) {
        QualityInspectionRequest request = new QualityInspectionRequest(
                orderItemId, result, observedGrade, visualCondition, moisturePercent, packagingCondition, notes);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(receiptService.recordQualityInspection(principal, orderId, request, evidence));
    }

    @GetMapping("/orders/{orderId}/quantity-verifications/{verificationId}/evidence")
    public ResponseEntity<byte[]> getQuantityVerificationEvidence(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @PathVariable Long verificationId
    ) {
        return evidenceResponse(receiptService.loadQuantityEvidence(principal, orderId, verificationId));
    }

    @GetMapping("/orders/{orderId}/quality-inspections/{inspectionId}/evidence")
    public ResponseEntity<byte[]> getQualityInspectionEvidence(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId,
            @PathVariable Long inspectionId
    ) {
        return evidenceResponse(receiptService.loadInspectionEvidence(principal, orderId, inspectionId));
    }

    @GetMapping("/conversations")
    public ResponseEntity<List<ConversationDto>> listConversations(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return ResponseEntity.ok(service.listConversations(principal, includeArchived));
    }

    @PostMapping("/conversations")
    public ResponseEntity<ConversationDto> startConversation(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody StartConversationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.startOrGetConversation(principal, request));
    }

    @GetMapping("/conversations/{id}")
    public ResponseEntity<ConversationDto> getConversation(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(service.getConversationDetail(principal, id));
    }

    @PostMapping(value = "/conversations/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ConversationMessageDto> sendMessage(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody SendMessageRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.sendMessage(principal, id, request, null));
    }

    @PostMapping(value = "/conversations/{id}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ConversationMessageDto> sendMessageWithAttachment(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @RequestParam String body,
            @RequestParam(required = false) String idempotencyKey,
            @RequestPart(value = "attachment", required = false) MultipartFile attachment
    ) {
        SendMessageRequest request = new SendMessageRequest(body, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.sendMessage(principal, id, request, attachment));
    }

    @PostMapping("/conversations/{id}/archive")
    public ResponseEntity<ConversationDto> archiveConversation(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(service.archiveConversation(principal, id));
    }

    @PostMapping("/messages/{messageId}/report")
    public ResponseEntity<Map<String, Boolean>> reportMessage(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long messageId,
            @Valid @RequestBody ReportMessageRequest request
    ) {
        service.reportMessage(principal, messageId, request);
        return ResponseEntity.ok(Map.of("reported", true));
    }

    @GetMapping("/messages/{messageId}/attachment")
    public ResponseEntity<byte[]> getMessageAttachment(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long messageId
    ) {
        CommunicationAndAccountService.AttachmentContent attachment =
                service.loadConversationAttachment(principal, messageId);
        MediaType type = attachment.contentType() != null
                ? MediaType.parseMediaType(attachment.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment")
                .cacheControl(CacheControl.noStore())
                .body(attachment.bytes());
    }

    @GetMapping("/tickets")
    public ResponseEntity<List<SupportTicketDto>> listTickets(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.listMyTickets(principal));
    }

    @GetMapping("/complaints")
    public ResponseEntity<List<UnifiedComplaintDto>> listComplaints(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.listUnifiedBuyerComplaints(principal));
    }

    @PostMapping("/tickets")
    public ResponseEntity<SupportTicketDto> createTicket(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody CreateTicketRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createTicket(principal, request));
    }

    @PostMapping("/tickets/{id}/reply")
    public ResponseEntity<SupportTicketDto> replyTicket(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ReplyTicketRequest request
    ) {
        return ResponseEntity.ok(service.replyToTicket(principal, id, request));
    }

    @GetMapping("/notification-preferences")
    public ResponseEntity<NotificationPreferenceDto> getNotificationPrefs(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.getNotificationPreferences(principal));
    }

    @PutMapping("/notification-preferences")
    public ResponseEntity<NotificationPreferenceDto> updateNotificationPrefs(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody UpdateNotificationPreferenceRequest request
    ) {
        return ResponseEntity.ok(service.updateNotificationPreferences(principal, request));
    }

    @GetMapping("/preferences")
    public ResponseEntity<UserPreferenceDto> getPreferences(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.getUserPreferences(principal));
    }

    @PutMapping("/preferences")
    public ResponseEntity<UserPreferenceDto> updatePreferences(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody UpdateUserPreferenceRequest request
    ) {
        return ResponseEntity.ok(service.updateUserPreferences(principal, request));
    }

    @GetMapping("/security/sessions")
    public ResponseEntity<List<ActiveSessionDto>> listSessions(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.listActiveSessions(principal));
    }

    @DeleteMapping("/security/sessions/{sessionId}")
    public ResponseEntity<Map<String, Boolean>> revokeSession(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long sessionId
    ) {
        service.revokeSession(principal, sessionId);
        return ResponseEntity.ok(Map.of("revoked", true));
    }

    @PostMapping("/security/sessions/revoke-all")
    public ResponseEntity<Map<String, Boolean>> revokeAllSessions(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        service.revokeAllSessions(principal);
        return ResponseEntity.ok(Map.of("revokedAll", true));
    }

    @PostMapping("/security/change-password")
    public ResponseEntity<Map<String, Boolean>> changePassword(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody ChangePasswordRequest request
    ) {
        service.changePassword(principal, request);
        return ResponseEntity.ok(Map.of("changed", true));
    }

    @GetMapping("/security/deactivation-requests")
    public ResponseEntity<List<DeactivationRequestDto>> listDeactivations(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.listDeactivationRequests(principal));
    }

    @PostMapping("/security/deactivation-requests")
    public ResponseEntity<DeactivationRequestDto> requestDeactivation(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody CreateDeactivationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.requestDeactivation(principal, request));
    }

    private static ResponseEntity<byte[]> evidenceResponse(EvidenceContent evidence) {
        MediaType type = evidence.contentType() != null
                ? MediaType.parseMediaType(evidence.contentType())
                : MediaType.APPLICATION_OCTET_STREAM;
        return ResponseEntity.ok()
                .contentType(type)
                .cacheControl(CacheControl.noStore())
                .body(evidence.bytes());
    }
}
