package com.kisannexus.communication;

import com.kisannexus.communication.Stage9Dtos.*;
import com.kisannexus.logistics.BuyerReceiptService;
import com.kisannexus.logistics.BuyerReceiptService.EvidenceContent;
import com.kisannexus.logistics.BuyerReceiptService.ReceiptRecordsDto;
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
import java.util.Map;

@RestController
@RequestMapping("/api/farmer/stage9")
public class FarmerStage9Controller {

    private final CommunicationAndAccountService service;
    private final BuyerReceiptService receiptService;

    public FarmerStage9Controller(
            CommunicationAndAccountService service,
            BuyerReceiptService receiptService
    ) {
        this.service = service;
        this.receiptService = receiptService;
    }

    @GetMapping("/orders/{orderId}/receipt")
    public ResponseEntity<ReceiptRecordsDto> getOrderReceiptRecords(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long orderId
    ) {
        return ResponseEntity.ok(receiptService.getReceiptRecords(principal, orderId));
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

    // Notifications & Preferences
    @GetMapping("/notifications")
    public ResponseEntity<NotificationFeedDto> listNotifications(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "false") boolean includeArchived
    ) {
        return ResponseEntity.ok(service.listNotifications(principal, category, unreadOnly, includeArchived));
    }

    @PostMapping("/notifications/{id}/archive")
    public ResponseEntity<NotificationDto> archiveNotification(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(service.archiveNotification(principal, id));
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

    // Conversations & Real-Time Messaging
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
    public ResponseEntity<ConversationMessageDto> sendMessageJson(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody SendMessageRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.sendMessage(principal, id, request, null));
    }

    @PostMapping(value = "/conversations/{id}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ConversationMessageDto> sendMessageMultipart(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @RequestParam String body,
            @RequestParam(required = false) String idempotencyKey,
            @RequestPart(value = "attachment", required = false) MultipartFile attachment
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.sendMessage(principal, id, new SendMessageRequest(body, idempotencyKey), attachment));
    }

    // Commented by agent, reason: Remove duplicate getMessageAttachment endpoint auto-merged from feature/Design (keep loadMessageAttachment version below)
    // @GetMapping("/messages/{messageId}/attachment")
    // public ResponseEntity<byte[]> getMessageAttachment(
    //         @AuthenticationPrincipal AuthenticatedPrincipal principal,
    //         @PathVariable Long messageId
    // ) {
    //     CommunicationAndAccountService.AttachmentContent attachment =
    //             service.loadConversationAttachment(principal, messageId);
    //     MediaType type = attachment.contentType() != null
    //             ? MediaType.parseMediaType(attachment.contentType())
    //             : MediaType.APPLICATION_OCTET_STREAM;
    //     return ResponseEntity.ok()
    //             .contentType(type)
    //             .header(HttpHeaders.CONTENT_DISPOSITION, "attachment")
    //             .cacheControl(org.springframework.http.CacheControl.noStore())
    //             .body(attachment.bytes());
    // }
    // End commented by agent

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
        CommunicationAndAccountService.StoredAttachmentPayload payload = service.loadMessageAttachment(principal, messageId);
        MediaType mt = MediaType.parseMediaType(payload.contentType());
        return ResponseEntity.ok()
                .contentType(mt)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(payload.fileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(payload.bytes());
    }

    // Help Center & FAQs
    @GetMapping("/faqs")
    public ResponseEntity<List<FaqDto>> listFaqs(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category
    ) {
        return ResponseEntity.ok(service.listFaqs(q, category));
    }

    @PostMapping("/faqs/{id}/feedback")
    public ResponseEntity<FaqDto> faqFeedback(
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean helpful
    ) {
        return ResponseEntity.ok(service.markFaqFeedback(id, helpful));
    }

    // Support Tickets & Unified Complaints
    @GetMapping("/tickets")
    public ResponseEntity<List<SupportTicketDto>> listTickets(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.listMyTickets(principal));
    }

    @PostMapping("/tickets")
    public ResponseEntity<SupportTicketDto> createTicket(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody CreateTicketRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createTicket(principal, request));
    }

    @PostMapping(value = "/tickets/{id}/reply", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SupportTicketDto> replyTicket(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody ReplyTicketRequest request
    ) {
        return ResponseEntity.ok(service.replyToTicket(principal, id, request));
    }

    @PostMapping(value = "/tickets/{id}/reply", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<SupportTicketDto> replyTicketMultipart(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @RequestParam String message,
            @RequestPart(value = "attachment", required = false) MultipartFile attachment
    ) {
        return ResponseEntity.ok(service.replyToTicket(principal, id, new ReplyTicketRequest(message), attachment));
    }

    @GetMapping("/tickets/messages/{messageId}/attachment")
    public ResponseEntity<byte[]> getTicketAttachment(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long messageId
    ) {
        CommunicationAndAccountService.StoredAttachmentPayload payload = service.loadTicketAttachment(principal, messageId);
        MediaType mt = MediaType.parseMediaType(payload.contentType());
        return ResponseEntity.ok()
                .contentType(mt)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(payload.fileName()).build().toString())
                .cacheControl(CacheControl.noStore())
                .body(payload.bytes());
    }

    @GetMapping("/complaints")
    public ResponseEntity<List<UnifiedComplaintDto>> listComplaints(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(service.listUnifiedFarmerComplaints(principal));
    }

    // Account Preferences, Sessions & Security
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
        return ResponseEntity.ok().contentType(type).cacheControl(CacheControl.noStore()).body(evidence.bytes());
    }
}
