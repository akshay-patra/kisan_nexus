package com.kisannexus.communication;

import com.kisannexus.communication.Stage9Dtos.*;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/buyer/stage9")
public class BuyerStage9Controller {

    private final CommunicationAndAccountService service;

    public BuyerStage9Controller(CommunicationAndAccountService service) {
        this.service = service;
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

    @PostMapping("/conversations/{id}/messages")
    public ResponseEntity<ConversationMessageDto> sendMessage(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody SendMessageRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.sendMessage(principal, id, request, null));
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
}
