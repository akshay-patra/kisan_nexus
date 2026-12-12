package com.kisannexus.communication;

import com.kisannexus.communication.Stage9Dtos.*;
import com.kisannexus.security.AuthenticatedPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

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
}
