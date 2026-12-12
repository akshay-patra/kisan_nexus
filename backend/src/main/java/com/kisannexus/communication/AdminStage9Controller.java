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
@RequestMapping("/api/admin/stage9")
public class AdminStage9Controller {

    private final CommunicationAndAccountService service;

    public AdminStage9Controller(CommunicationAndAccountService service) {
        this.service = service;
    }

    @GetMapping("/tickets")
    public ResponseEntity<List<SupportTicketDto>> listAllTickets() {
        return ResponseEntity.ok(service.listAllTicketsAdmin());
    }

    @PatchMapping("/tickets/{id}")
    public ResponseEntity<SupportTicketDto> updateTicket(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody AdminTicketUpdateRequest request
    ) {
        return ResponseEntity.ok(service.adminUpdateTicket(principal, id, request));
    }

    @PostMapping("/faqs")
    public ResponseEntity<FaqDto> createFaq(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody AdminFaqRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createFaq(principal, request));
    }
}
