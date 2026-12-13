package com.kisannexus.buyers;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.common.enums.ConnectionStatus;
import com.kisannexus.common.enums.InquiryStatus;
import com.kisannexus.common.enums.NotificationChannel;
import com.kisannexus.common.enums.NotificationDeliveryStatus;
import com.kisannexus.farmers.dto.FarmerStage6Dtos.*;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

/**
 * Authenticated buyer endpoints to genuinely respond to farmer inquiries and manage connections.
 */
@RestController
@RequestMapping("/api/buyer/interactions")
public class BuyerInteractionController {

    private final DomainIdentityResolver domainIdentityResolver;
    private final BuyerInquiryRepository inquiryRepository;
    private final InquiryMessageRepository messageRepository;
    private final BuyerConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;

    public BuyerInteractionController(
            DomainIdentityResolver domainIdentityResolver,
            BuyerInquiryRepository inquiryRepository,
            InquiryMessageRepository messageRepository,
            BuyerConnectionRepository connectionRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            AuditLogRepository auditLogRepository
    ) {
        this.domainIdentityResolver = domainIdentityResolver;
        this.inquiryRepository = inquiryRepository;
        this.messageRepository = messageRepository;
        this.connectionRepository = connectionRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping("/inquiries")
    @PreAuthorize("hasRole('BUYER')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<BuyerInquiryDto>> listBuyerInquiries(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        List<BuyerInquiryDto> items = inquiryRepository.findByBuyerIdWithDetails(buyer.getId())
                .stream()
                .map(this::toInquiryDto)
                .toList();
        return ResponseEntity.ok(items);
    }

    @PostMapping("/inquiries/{inquiryId}/respond")
    @PreAuthorize("hasRole('BUYER')")
    @Transactional
    public ResponseEntity<BuyerInquiryDto> respondToInquiry(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long inquiryId,
            @Valid @RequestBody BuyerInquiryRespondRequest request
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        BuyerInquiry inquiry = inquiryRepository.findByIdAndBuyerId(inquiryId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Inquiry is not accessible"));

        if (inquiry.getStatus() == InquiryStatus.WITHDRAWN || inquiry.getStatus() == InquiryStatus.CLOSED) {
            throw new IllegalStateException("Cannot respond to a withdrawn or closed inquiry");
        }
        if (request.status() != InquiryStatus.RESPONDED
                && request.status() != InquiryStatus.ACCEPTED
                && request.status() != InquiryStatus.DECLINED
                && request.status() != InquiryStatus.VIEWED) {
            throw new IllegalArgumentException("Invalid buyer inquiry response status");
        }

        Instant now = Instant.now();
        if (inquiry.getViewedAt() == null) {
            inquiry.setViewedAt(now);
        }
        inquiry.setStatus(request.status());
        inquiry.setBuyerResponse(request.responseMessage().trim());
        inquiry.setRespondedAt(now);
        inquiry = inquiryRepository.save(inquiry);

        User buyerUser = userRepository.findById(principal.userId())
                .orElseThrow(() -> new AccessDeniedException("Buyer account unavailable"));

        InquiryMessage msg = new InquiryMessage();
        msg.setInquiry(inquiry);
        msg.setSenderUser(buyerUser);
        msg.setSenderRole("BUYER");
        msg.setBody(request.responseMessage().trim());
        msg.setDeliveredAt(now);
        messageRepository.save(msg);

        Notification notif = new Notification();
        notif.setUser(inquiry.getFarmer().getRoleAccount().getUser());
        notif.setChannel(NotificationChannel.IN_APP);
        notif.setNotificationType("BUYER_INQUIRY_RESPONSE");
        notif.setTitle("Buyer responded to your inquiry #" + inquiry.getId());
        notif.setBody((buyer.getOrganizationName() != null ? buyer.getOrganizationName() : buyer.getName())
                + ": " + request.responseMessage().trim());
        notif.setPayloadJson("{\"inquiryId\":" + inquiry.getId() + ",\"status\":\"" + inquiry.getStatus().name() + "\"}");
        notif.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(notif);

        AuditLog audit = new AuditLog();
        audit.setActorUser(buyerUser);
        audit.setAction("BUYER_INQUIRY_RESPONDED");
        audit.setEntityType("BUYER_INQUIRY");
        audit.setEntityId(inquiry.getId());
        audit.setMetadataJson("{\"status\":\"" + inquiry.getStatus().name() + "\"}");
        auditLogRepository.save(audit);

        return ResponseEntity.ok(toInquiryDto(inquiry));
    }

    @GetMapping("/connections")
    @PreAuthorize("hasRole('BUYER')")
    @Transactional(readOnly = true)
    public ResponseEntity<List<BuyerConnectionDto>> listBuyerConnections(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        List<BuyerConnectionDto> items = connectionRepository.findByBuyerIdWithFarmer(buyer.getId())
                .stream()
                .map(c -> new BuyerConnectionDto(
                        c.getId(),
                        buyer.getId(),
                        buyer.getOrganizationName() != null ? buyer.getOrganizationName() : buyer.getName(),
                        buyer.getBuyerType(),
                        buyer.getVerificationStatus(),
                        buyer.getRegisteredLocation() != null ? buyer.getRegisteredLocation() : buyer.getDeliveryLocation(),
                        c.getFarmer().getId(),
                        c.getFarmer().getRoleAccount().getUser().getFullName(),
                        c.getStatus(),
                        c.getInitiatedBy(),
                        c.getRequestNote(),
                        c.getResponseNote(),
                        c.getRequestedAt(),
                        c.getRespondedAt(),
                        c.getClosedAt(),
                        c.getUpdatedAt()
                ))
                .toList();
        return ResponseEntity.ok(items);
    }

    @PatchMapping("/connections/{connectionId}/respond")
    @PreAuthorize("hasRole('BUYER')")
    @Transactional
    public ResponseEntity<BuyerConnectionDto> respondToConnection(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @PathVariable Long connectionId,
            @Valid @RequestBody BuyerConnectionStatusUpdateRequest request
    ) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        BuyerConnection conn = connectionRepository.findByIdAndBuyerId(connectionId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Connection request not accessible"));

        if (request.status() == ConnectionStatus.PENDING) {
            throw new IllegalArgumentException("Connection response must be ACCEPTED, DECLINED, or CLOSED");
        }
        Instant now = Instant.now();
        conn.setStatus(request.status());
        if (request.note() != null && !request.note().isBlank()) {
            conn.setResponseNote(request.note().trim());
        }
        if (request.status() == ConnectionStatus.ACCEPTED || request.status() == ConnectionStatus.DECLINED) {
            conn.setRespondedAt(now);
        } else if (request.status() == ConnectionStatus.CLOSED) {
            conn.setClosedAt(now);
        }
        conn = connectionRepository.save(conn);

        Notification notif = new Notification();
        notif.setUser(conn.getFarmer().getRoleAccount().getUser());
        notif.setChannel(NotificationChannel.IN_APP);
        notif.setNotificationType("BUYER_CONNECTION_" + request.status().name());
        notif.setTitle("Connection request " + request.status().name().toLowerCase());
        notif.setBody((buyer.getOrganizationName() != null ? buyer.getOrganizationName() : buyer.getName())
                + " marked your connection request as " + request.status().name());
        notif.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(notif);

        AuditLog audit = new AuditLog();
        audit.setActorUser(buyer.getRoleAccount().getUser());
        audit.setAction("BUYER_CONNECTION_RESPONDED");
        audit.setEntityType("BUYER_CONNECTION");
        audit.setEntityId(conn.getId());
        audit.setMetadataJson("{\"status\":\"" + conn.getStatus().name() + "\"}");
        auditLogRepository.save(audit);

        return ResponseEntity.ok(new BuyerConnectionDto(
                conn.getId(),
                buyer.getId(),
                buyer.getOrganizationName() != null ? buyer.getOrganizationName() : buyer.getName(),
                buyer.getBuyerType(),
                buyer.getVerificationStatus(),
                buyer.getRegisteredLocation() != null ? buyer.getRegisteredLocation() : buyer.getDeliveryLocation(),
                conn.getFarmer().getId(),
                conn.getFarmer().getRoleAccount().getUser().getFullName(),
                conn.getStatus(),
                conn.getInitiatedBy(),
                conn.getRequestNote(),
                conn.getResponseNote(),
                conn.getRequestedAt(),
                conn.getRespondedAt(),
                conn.getClosedAt(),
                conn.getUpdatedAt()
        ));
    }

    private BuyerInquiryDto toInquiryDto(BuyerInquiry inq) {
        List<InquiryMessageDto> thread = messageRepository
                .findByInquiryIdWithSenderOrderByCreatedAtAsc(inq.getId())
                .stream()
                .map(m -> new InquiryMessageDto(
                        m.getId(),
                        m.getSenderUser().getId(),
                        m.getSenderUser().getFullName(),
                        m.getSenderRole(),
                        m.getBody(),
                        m.getDeliveredAt(),
                        m.getCreatedAt()
                ))
                .toList();
        Buyer b = inq.getBuyer();
        return new BuyerInquiryDto(
                inq.getId(),
                b.getId(),
                b.getOrganizationName() != null ? b.getOrganizationName() : b.getName(),
                b.getBuyerType(),
                inq.getFarmer().getId(),
                inq.getFarmer().getRoleAccount().getUser().getFullName(),
                inq.getRequirement() != null ? inq.getRequirement().getId() : null,
                inq.getSupplyListing().getId(),
                inq.getSupplyListing().getProduct().getName(),
                inq.getSupplyListing().getCropVariety(),
                inq.getProposedQuantity(),
                inq.getUnit(),
                inq.getProposedPricePerUnit(),
                inq.getCurrency(),
                inq.getMessage(),
                inq.getBuyerResponse(),
                inq.getStatus(),
                inq.getViewedAt(),
                inq.getRespondedAt(),
                inq.getCreatedAt(),
                inq.getUpdatedAt(),
                thread,
                inquirySupplySnapshot(inq)
        );
    }

    private InquirySupplySnapshotDto inquirySupplySnapshot(BuyerInquiry inquiry) {
        var listing = inquiry.getSupplyListing();
        var farmer = inquiry.getFarmer();
        String district = farmer.getDistrict() == null || farmer.getDistrict().isBlank()
                ? null
                : farmer.getDistrict().trim();
        String state = farmer.getState() == null || farmer.getState().isBlank()
                ? null
                : farmer.getState().trim();
        String approximateLocation = district != null && state != null
                ? district + ", " + state
                : district != null ? district : state;
        return new InquirySupplySnapshotDto(
                listing.getUnreservedQuantity(),
                listing.getUnit(),
                listing.getExpectedPricePerUnit(),
                listing.getQuality(),
                approximateLocation,
                listing.getAvailableFrom(),
                listing.getAvailableUntil(),
                farmer.getVerificationStatus(),
                listing.getVerificationStatus(),
                listing.getInspectionStatus()
        );
    }
}
