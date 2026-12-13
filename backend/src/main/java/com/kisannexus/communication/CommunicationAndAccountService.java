package com.kisannexus.communication;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authentication.RefreshToken;
import com.kisannexus.authentication.RefreshTokenRepository;
import com.kisannexus.authentication.RefreshTokenService;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.FarmerRepository;
import com.kisannexus.finance.FinancialDispute;
import com.kisannexus.finance.FinancialDisputeRepository;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.orders.Order;
import com.kisannexus.orders.OrderGuard;
import com.kisannexus.orders.OrderIssue;
import com.kisannexus.orders.OrderIssueRepository;
import com.kisannexus.orders.OrderRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.security.PasswordPolicyValidator;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.*;

import static com.kisannexus.communication.Stage9Dtos.*;

@Service
public class CommunicationAndAccountService {

    public record AttachmentContent(byte[] bytes, String contentType, String fileName) {
    }

    private final DomainIdentityResolver identityResolver;
    private final NotificationRepository notificationRepository;
    private final NotificationPreferenceRepository notifPrefRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationMessageRepository messageRepository;
    private final FaqRepository faqRepository;
    private final SupportTicketRepository ticketRepository;
    private final SupportTicketMessageRepository ticketMessageRepository;
    private final UserPreferenceRepository userPrefRepository;
    private final AccountDeactivationRequestRepository deactivationRepository;
    private final OrderIssueRepository orderIssueRepository;
    private final FinancialDisputeRepository financialDisputeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RefreshTokenService refreshTokenService;
    private final FarmerRepository farmerRepository;
    private final BuyerRepository buyerRepository;
    private final OrderRepository orderRepository;
    private final OrderGuard orderGuard;
    private final SupplyRepository supplyRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final PrivateStorageService storageService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyValidator passwordPolicyValidator;

    public CommunicationAndAccountService(
            DomainIdentityResolver identityResolver,
            NotificationRepository notificationRepository,
            NotificationPreferenceRepository notifPrefRepository,
            ConversationRepository conversationRepository,
            ConversationMessageRepository messageRepository,
            FaqRepository faqRepository,
            SupportTicketRepository ticketRepository,
            SupportTicketMessageRepository ticketMessageRepository,
            UserPreferenceRepository userPrefRepository,
            AccountDeactivationRequestRepository deactivationRepository,
            OrderIssueRepository orderIssueRepository,
            FinancialDisputeRepository financialDisputeRepository,
            RefreshTokenRepository refreshTokenRepository,
            RefreshTokenService refreshTokenService,
            FarmerRepository farmerRepository,
            BuyerRepository buyerRepository,
            OrderRepository orderRepository,
            OrderGuard orderGuard,
            SupplyRepository supplyRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            PrivateStorageService storageService,
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidator passwordPolicyValidator
    ) {
        this.identityResolver = identityResolver;
        this.notificationRepository = notificationRepository;
        this.notifPrefRepository = notifPrefRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.faqRepository = faqRepository;
        this.ticketRepository = ticketRepository;
        this.ticketMessageRepository = ticketMessageRepository;
        this.userPrefRepository = userPrefRepository;
        this.deactivationRepository = deactivationRepository;
        this.orderIssueRepository = orderIssueRepository;
        this.financialDisputeRepository = financialDisputeRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenService = refreshTokenService;
        this.farmerRepository = farmerRepository;
        this.buyerRepository = buyerRepository;
        this.orderRepository = orderRepository;
        this.orderGuard = orderGuard;
        this.supplyRepository = supplyRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.storageService = storageService;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidator = passwordPolicyValidator;
    }

    // -------------------------------------------------------------------------
    // Module A & G: Notifications & Preferences
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public NotificationFeedDto listNotifications(AuthenticatedPrincipal principal, String category, boolean unreadOnly, boolean includeArchived) {
        List<Notification> all = notificationRepository.findByUserIdOrderByCreatedAtDesc(principal.userId());
        long unreadCount = all.stream().filter(n -> n.getReadAt() == null && n.getArchivedAt() == null).count();
        List<NotificationDto> filtered = all.stream()
                .filter(n -> includeArchived || n.getArchivedAt() == null)
                .filter(n -> !unreadOnly || n.getReadAt() == null)
                .filter(n -> category == null || category.isBlank() || "ALL".equalsIgnoreCase(category)
                        || category.equalsIgnoreCase(n.getCategory()))
                .map(this::toNotificationDto)
                .toList();
        return new NotificationFeedDto(unreadCount, filtered);
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public NotificationDto archiveNotification(AuthenticatedPrincipal principal, Long id) {
        Notification n = notificationRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Notification not found"));
        if (!Objects.equals(n.getUser().getId(), principal.userId())) {
            throw new AccessDeniedException("Not authorized");
        }
        n.setArchivedAt(Instant.now());
        if (n.getReadAt() == null) {
            n.setReadAt(Instant.now());
        }
        return toNotificationDto(notificationRepository.save(n));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public NotificationPreferenceDto getNotificationPreferences(AuthenticatedPrincipal principal) {
        NotificationPreference p = notifPrefRepository.findByUserId(principal.userId())
                .orElseGet(() -> {
                    NotificationPreference np = new NotificationPreference();
                    np.setUser(userRepository.findById(principal.userId()).orElseThrow());
                    return np;
                });
        return toNotifPrefDto(p);
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public NotificationPreferenceDto updateNotificationPreferences(AuthenticatedPrincipal principal, UpdateNotificationPreferenceRequest req) {
        NotificationPreference p = notifPrefRepository.findByUserId(principal.userId())
                .orElseGet(() -> {
                    NotificationPreference np = new NotificationPreference();
                    np.setUser(userRepository.findById(principal.userId()).orElseThrow());
                    return np;
                });
        p.setInAppEnabled(req.inAppEnabled());
        p.setEmailEnabled(req.emailEnabled());
        p.setSmsEnabled(req.smsEnabled());
        p.setPushEnabled(req.pushEnabled());
        p.setBuyerInquiriesEnabled(req.buyerInquiriesEnabled());
        p.setNegotiationsEnabled(req.negotiationsEnabled());
        p.setOrdersEnabled(req.ordersEnabled());
        p.setDeliveryUpdatesEnabled(req.deliveryUpdatesEnabled());
        p.setPaymentUpdatesEnabled(req.paymentUpdatesEnabled());
        p.setSettlementUpdatesEnabled(req.settlementUpdatesEnabled());
        p.setSupplyVerificationEnabled(req.supplyVerificationEnabled());
        p.setSupportTicketsEnabled(req.supportTicketsEnabled());
        p.setAnnouncementsEnabled(req.announcementsEnabled());
        p = notifPrefRepository.save(p);
        return toNotifPrefDto(p);
    }

    // -------------------------------------------------------------------------
    // Module B: Shared Farmer <-> Buyer Messaging
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public List<ConversationDto> listConversations(AuthenticatedPrincipal principal, boolean includeArchived) {
        List<Conversation> list;
        if ("FARMER".equals(principal.activeRole())) {
            Farmer farmer = identityResolver.requireActiveFarmer(principal);
            list = conversationRepository.findByFarmerIdOrderByUpdatedAtDesc(farmer.getId());
        } else {
            Buyer buyer = identityResolver.requireActiveBuyer(principal);
            list = conversationRepository.findByBuyerIdOrderByUpdatedAtDesc(buyer.getId());
        }
        return list.stream()
                .filter(c -> includeArchived || c.getStatus() != ConversationStatus.ARCHIVED)
                .map(c -> toConversationDto(c, principal.userId(), false))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public ConversationDto startOrGetConversation(AuthenticatedPrincipal principal, StartConversationRequest req) {
        Farmer farmer;
        Buyer buyer;
        if ("FARMER".equals(principal.activeRole())) {
            farmer = identityResolver.requireActiveFarmer(principal);
            buyer = buyerRepository.findById(req.counterpartyId())
                    .orElseThrow(() -> new IllegalArgumentException("Buyer not found"));
        } else if ("BUYER".equals(principal.activeRole())) {
            buyer = identityResolver.requireActiveBuyer(principal);
            farmer = farmerRepository.findById(req.counterpartyId())
                    .orElseThrow(() -> new IllegalArgumentException("Farmer not found"));
        } else {
            throw new AccessDeniedException("Only active farmers or buyers can start conversations");
        }

        if (farmer.getRoleAccount().getRoleStatus() != RoleStatus.ACTIVE
                || farmer.getRoleAccount().getUser().getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new AccessDeniedException("Counterparty farmer account is not active");
        }
        if (buyer.getRoleAccount().getRoleStatus() != RoleStatus.ACTIVE
                || buyer.getRoleAccount().getUser().getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new AccessDeniedException("Counterparty buyer account is not active");
        }

        if ("BUYER".equals(principal.activeRole())) {
            boolean allowMessages = userPrefRepository.findByUserId(farmer.getRoleAccount().getUser().getId())
                    .map(pref -> pref.isAllowBuyerMessages())
                    .orElse(true);
            if (!allowMessages) {
                throw new AccessDeniedException("Farmer does not accept buyer messages");
            }
        }

        final Farmer fRef = farmer;
        final Buyer bRef = buyer;

        SupplyListing validatedSupply = null;
        if (req.supplyListingId() != null) {
            validatedSupply = supplyRepository.findById(req.supplyListingId())
                    .orElseThrow(() -> new IllegalArgumentException("Supply listing not found"));
            if (!Objects.equals(validatedSupply.getFarmer().getId(), fRef.getId())) {
                throw new AccessDeniedException("Supply listing does not belong to the conversation farmer");
            }
        }

        Order validatedOrder = null;
        if (req.orderId() != null) {
            validatedOrder = orderRepository.findById(req.orderId())
                    .orElseThrow(() -> new IllegalArgumentException("Order not found"));
            if (validatedOrder.getBuyer() == null || !Objects.equals(validatedOrder.getBuyer().getId(), bRef.getId())) {
                throw new AccessDeniedException("Order does not belong to the conversation buyer");
            }
            boolean orderBelongsToFarmer = validatedOrder.getItems().stream()
                    .anyMatch(item -> item.getSupplyListing() != null
                            && Objects.equals(item.getSupplyListing().getFarmer().getId(), fRef.getId()));
            if (!orderBelongsToFarmer) {
                throw new AccessDeniedException("Order does not involve the conversation farmer");
            }
            if (validatedSupply != null) {
                final Long supplyId = validatedSupply.getId();
                boolean supplyInOrder = validatedOrder.getItems().stream()
                        .anyMatch(item -> item.getSupplyListing() != null
                                && Objects.equals(item.getSupplyListing().getId(), supplyId));
                if (!supplyInOrder) {
                    throw new IllegalArgumentException("Supply listing does not belong to the specified order");
                }
            }
        }

        final SupplyListing supplyToAttach = validatedSupply;
        final Order orderToAttach = validatedOrder;
        Optional<Conversation> existingConv = conversationRepository.findByFarmerIdAndBuyerId(fRef.getId(), bRef.getId());
        Conversation conv;
        if (existingConv.isPresent()) {
            conv = existingConv.get();
            if (conv.getStatus() == ConversationStatus.BLOCKED) {
                throw new IllegalStateException("This conversation is blocked");
            }
            boolean changed = false;
            if (supplyToAttach != null && conv.getSupplyListing() == null) {
                conv.setSupplyListing(supplyToAttach);
                changed = true;
            }
            if (orderToAttach != null && conv.getOrder() == null) {
                conv.setOrder(orderToAttach);
                changed = true;
            }
            if (changed) {
                conv = conversationRepository.save(conv);
            }
        } else {
            Conversation c = new Conversation();
            c.setConversationReference("MSG-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            c.setFarmer(fRef);
            c.setBuyer(bRef);
            c.setSubject(trimToNull(req.subject()));
            c.setSupplyListing(supplyToAttach);
            c.setOrder(orderToAttach);
            c.setStatus(ConversationStatus.ACTIVE);
            conv = conversationRepository.save(c);
        }
        return toConversationDto(conv, principal.userId(), true);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public ConversationDto getConversationDetail(AuthenticatedPrincipal principal, Long conversationId) {
        Conversation c = requireParticipantConversation(principal, conversationId);
        // Mark incoming unread messages as read
        Instant now = Instant.now();
        for (ConversationMessage m : messageRepository.findByConversationIdOrderByCreatedAtAsc(c.getId())) {
            if (m.getReadAt() == null && !Objects.equals(m.getSenderUser().getId(), principal.userId())) {
                m.setReadAt(now);
                messageRepository.save(m);
            }
        }
        return toConversationDto(c, principal.userId(), true);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public ConversationMessageDto sendMessage(
            AuthenticatedPrincipal principal,
            Long conversationId,
            SendMessageRequest req,
            MultipartFile attachment
    ) {
        Conversation c = requireParticipantConversation(principal, conversationId);
        if (c.getStatus() == ConversationStatus.BLOCKED) {
            throw new IllegalStateException("This conversation is blocked");
        }
        if ("BUYER".equals(principal.activeRole())) {
            boolean allowMessages = userPrefRepository.findByUserId(c.getFarmer().getRoleAccount().getUser().getId())
                    .map(pref -> pref.isAllowBuyerMessages())
                    .orElse(true);
            if (!allowMessages) {
                throw new AccessDeniedException("Farmer does not accept buyer messages");
            }
        }
        if (req.idempotencyKey() != null && !req.idempotencyKey().isBlank()) {
            Optional<ConversationMessage> existing = messageRepository.findByIdempotencyKey(req.idempotencyKey().trim());
            if (existing.isPresent()) {
                return toMessageDto(existing.get());
            }
        }
        User sender = userRepository.findById(principal.userId()).orElseThrow();
        ConversationMessage m = new ConversationMessage();
        m.setConversation(c);
        m.setSenderUser(sender);
        m.setSenderRole(principal.activeRole());
        m.setIdempotencyKey(trimToNull(req.idempotencyKey()));
        m.setBody(req.body().trim());
        if (attachment != null && !attachment.isEmpty()) {
            PrivateStorageService.StoredHashedFileResult stored = storageService.storeHashedDocument(attachment, "chat-attachments");
            m.setAttachmentStorageKey(stored.storageKey());
            m.setAttachmentName(stored.originalFileName());
            m.setAttachmentContentType(stored.contentType());
        }
        m = messageRepository.save(m);

        String preview = m.getBody().length() > 140 ? m.getBody().substring(0, 140) : m.getBody();
        c.setLastMessagePreview(preview);
        c.setLastMessageAt(m.getCreatedAt());
        c.setStatus(ConversationStatus.ACTIVE);
        conversationRepository.save(c);

        User recipient = "FARMER".equals(principal.activeRole())
                ? c.getBuyer().getRoleAccount().getUser()
                : c.getFarmer().getRoleAccount().getUser();
        notifyUser(recipient, "NEW_MESSAGE", "MESSAGES",
                "New message from " + sender.getFullName(), preview,
                "FARMER".equals(principal.activeRole()) ? "/buyer/messages" : "/farmer/messages");

        return toMessageDto(m);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public ConversationDto archiveConversation(AuthenticatedPrincipal principal, Long conversationId) {
        Conversation c = requireParticipantConversation(principal, conversationId);
        c.setStatus(ConversationStatus.ARCHIVED);
        return toConversationDto(conversationRepository.save(c), principal.userId(), false);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public void reportMessage(AuthenticatedPrincipal principal, Long messageId, ReportMessageRequest req) {
        ConversationMessage m = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));
        requireParticipantConversation(principal, m.getConversation().getId());
        m.setReported(true);
        m.setReportReason(req.reason().trim());
        messageRepository.save(m);
        recordAudit(userRepository.findById(principal.userId()).orElseThrow(),
                "MESSAGE_REPORTED", "CONVERSATION_MESSAGE", m.getId());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('FARMER','BUYER')")
    public AttachmentContent loadConversationAttachment(AuthenticatedPrincipal principal, Long messageId) {
        ConversationMessage message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));
        requireParticipantConversation(principal, message.getConversation().getId());
        if (message.getAttachmentStorageKey() == null) {
            throw new IllegalArgumentException("Message has no attachment");
        }
        return new AttachmentContent(
                storageService.loadFileBytes(message.getAttachmentStorageKey()),
                message.getAttachmentContentType(),
                message.getAttachmentName()
        );
    }

    // -------------------------------------------------------------------------
    // Module C: Help Center & FAQs
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public List<FaqDto> listFaqs(String q, String category) {
        String query = q == null ? "" : q.trim().toLowerCase();
        return faqRepository.findByPublishedTrueOrderByCategoryAscIdAsc().stream()
                .filter(f -> category == null || category.isBlank() || "ALL".equalsIgnoreCase(category)
                        || category.equalsIgnoreCase(f.getCategory()))
                .filter(f -> query.isEmpty()
                        || f.getQuestion().toLowerCase().contains(query)
                        || f.getAnswer().toLowerCase().contains(query))
                .map(this::toFaqDto)
                .toList();
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public FaqDto markFaqFeedback(Long faqId, boolean helpful) {
        Faq f = faqRepository.findById(faqId).orElseThrow(() -> new IllegalArgumentException("FAQ not found"));
        f.setViewCount(f.getViewCount() + 1);
        if (helpful) f.setHelpfulCount(f.getHelpfulCount() + 1);
        else f.setNotHelpfulCount(f.getNotHelpfulCount() + 1);
        return toFaqDto(faqRepository.save(f));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public FaqDto createFaq(AuthenticatedPrincipal principal, AdminFaqRequest req) {
        Faq f = new Faq();
        f.setCategory(req.category().trim());
        f.setQuestion(req.question().trim());
        f.setAnswer(req.answer().trim());
        f.setPublished(req.published());
        f = faqRepository.save(f);
        recordAudit(userRepository.findById(principal.userId()).orElseThrow(), "FAQ_CREATED", "FAQ", f.getId());
        return toFaqDto(f);
    }

    // -------------------------------------------------------------------------
    // Module D & J: Support Tickets
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public List<SupportTicketDto> listMyTickets(AuthenticatedPrincipal principal) {
        return ticketRepository.findByUserIdOrderByUpdatedAtDesc(principal.userId()).stream()
                .map(this::toTicketDto)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('ADMIN')")
    public List<SupportTicketDto> listAllTicketsAdmin() {
        return ticketRepository.findAllByOrderByUpdatedAtDesc().stream()
                .map(this::toTicketDto)
                .toList();
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public SupportTicketDto createTicket(AuthenticatedPrincipal principal, CreateTicketRequest req) {
        User user = userRepository.findById(principal.userId()).orElseThrow();
        SupportTicket t = new SupportTicket();
        t.setTicketReference("TKT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        t.setUser(user);
        t.setUserRole(principal.activeRole());
        t.setCategory(req.category().trim());
        t.setRelatedModule(trimToNull(req.relatedModule()));
        if (req.relatedOrderId() != null) {
            Order relatedOrder = orderRepository.findById(req.relatedOrderId())
                    .orElseThrow(() -> new IllegalArgumentException("Related order not found"));
            if (!orderGuard.canAccess(relatedOrder.getId(), principal)) {
                throw new AccessDeniedException("Not authorized to link this order to a support ticket");
            }
            t.setRelatedOrder(relatedOrder);
        }
        t.setSubject(req.subject().trim());
        t.setDescription(req.description().trim());
        t.setStatus(SupportTicketStatus.OPEN);
        t = ticketRepository.save(t);

        notifyUser(user, "SUPPORT_TICKET_CREATED", "SUPPORT",
                "Support ticket created: " + t.getTicketReference(),
                t.getSubject(), "BUYER".equals(principal.activeRole()) ? "/buyer/support" : "/farmer/support");
        recordAudit(user, "SUPPORT_TICKET_CREATED", "SUPPORT_TICKET", t.getId());
        return toTicketDto(t);
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public SupportTicketDto replyToTicket(AuthenticatedPrincipal principal, Long ticketId, ReplyTicketRequest req) {
        return replyToTicket(principal, ticketId, req, null);
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public SupportTicketDto replyToTicket(
            AuthenticatedPrincipal principal,
            Long ticketId,
            ReplyTicketRequest req,
            MultipartFile attachment
    ) {
        SupportTicket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Support ticket not found"));
        if (!Objects.equals(t.getUser().getId(), principal.userId()) && !"ADMIN".equals(principal.activeRole())) {
            throw new AccessDeniedException("Not authorized to reply to this ticket");
        }
        User sender = userRepository.findById(principal.userId()).orElseThrow();
        SupportTicketMessage m = new SupportTicketMessage();
        m.setTicket(t);
        m.setSenderUser(sender);
        m.setSenderRole(principal.activeRole());
        m.setMessage(req.message().trim());
        if (attachment != null && !attachment.isEmpty()) {
            PrivateStorageService.StoredHashedFileResult stored = storageService.storeHashedDocument(attachment, "ticket-attachments");
            m.setAttachmentStorageKey(stored.storageKey());
            m.setAttachmentName(stored.originalFileName());
        }
        ticketMessageRepository.save(m);

        if (("FARMER".equals(principal.activeRole()) || "BUYER".equals(principal.activeRole()))
                && (t.getStatus() == SupportTicketStatus.RESOLVED
                || t.getStatus() == SupportTicketStatus.WAITING_FOR_FARMER
                || t.getStatus() == SupportTicketStatus.CLOSED)) {
            t.setStatus(SupportTicketStatus.REOPENED);
        }
        ticketRepository.save(t);
        return toTicketDto(t);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('FARMER','BUYER','ADMIN')")
    public StoredAttachmentPayload loadMessageAttachment(AuthenticatedPrincipal principal, Long messageId) {
        ConversationMessage m = messageRepository.findById(messageId)
                .orElseThrow(() -> new NoSuchElementException("Message not found"));
        requireParticipantConversation(principal, m.getConversation().getId());
        if (m.getAttachmentStorageKey() == null) {
            throw new NoSuchElementException("Message attachment not found");
        }
        byte[] bytes = storageService.loadFileBytes(m.getAttachmentStorageKey());
        String contentType = m.getAttachmentContentType() != null
                ? m.getAttachmentContentType()
                : inferContentTypeFromKey(m.getAttachmentStorageKey());
        String filename = trimToNull(m.getAttachmentName()) != null
                ? m.getAttachmentName().trim()
                : "message-attachment-" + m.getId();
        return new StoredAttachmentPayload(bytes, contentType, filename);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public StoredAttachmentPayload loadTicketAttachment(AuthenticatedPrincipal principal, Long messageId) {
        SupportTicketMessage m = ticketMessageRepository.findById(messageId)
                .orElseThrow(() -> new NoSuchElementException("Ticket message not found"));
        if (!Objects.equals(m.getTicket().getUser().getId(), principal.userId())
                && !"ADMIN".equals(principal.activeRole())) {
            throw new AccessDeniedException("Not authorized to access this ticket attachment");
        }
        if (m.getAttachmentStorageKey() == null) {
            throw new NoSuchElementException("Ticket attachment not found");
        }
        byte[] bytes = storageService.loadFileBytes(m.getAttachmentStorageKey());
        String contentType = inferContentTypeFromKey(m.getAttachmentStorageKey());
        String filename = trimToNull(m.getAttachmentName()) != null
                ? m.getAttachmentName().trim()
                : "ticket-attachment-" + m.getId();
        return new StoredAttachmentPayload(bytes, contentType, filename);
    }

    public record StoredAttachmentPayload(byte[] bytes, String contentType, String fileName) {}

    private static String inferContentTypeFromKey(String storageKey) {
        String lower = storageKey == null ? "" : storageKey.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) return "application/pdf";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        return "application/octet-stream";
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public SupportTicketDto adminUpdateTicket(AuthenticatedPrincipal principal, Long ticketId, AdminTicketUpdateRequest req) {
        SupportTicket t = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Support ticket not found"));
        User admin = userRepository.findById(principal.userId()).orElseThrow();
        t.setStatus(req.status());
        t.setAssignedAdminUser(admin);
        if (trimToNull(req.resolutionNotes()) != null) {
            t.setResolutionNotes(trimToNull(req.resolutionNotes()));
        }
        if (trimToNull(req.replyMessage()) != null) {
            SupportTicketMessage m = new SupportTicketMessage();
            m.setTicket(t);
            m.setSenderUser(admin);
            m.setSenderRole("ADMIN");
            m.setMessage(req.replyMessage().trim());
            ticketMessageRepository.save(m);
        }
        t = ticketRepository.save(t);
        notifyUser(t.getUser(), "SUPPORT_TICKET_UPDATED", "SUPPORT",
                "Ticket " + t.getTicketReference() + " updated",
                "Status: " + t.getStatus().name(),
                "BUYER".equals(t.getUserRole()) ? "/buyer/support" : "/farmer/support");
        recordAudit(admin, "SUPPORT_TICKET_" + req.status().name(), "SUPPORT_TICKET", t.getId());
        return toTicketDto(t);
    }

    // -------------------------------------------------------------------------
    // Module E: Unified Complaints (Reuses Stage 7 OrderIssues & Stage 8 FinancialDisputes)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('FARMER')")
    public List<UnifiedComplaintDto> listUnifiedFarmerComplaints(AuthenticatedPrincipal principal) {
        Farmer farmer = identityResolver.requireActiveFarmer(principal);
        List<UnifiedComplaintDto> out = new ArrayList<>();
        for (OrderIssue oi : orderIssueRepository.findByFarmerIdWithDetails(farmer.getId())) {
            out.add(new UnifiedComplaintDto(
                    "ORDER_ISSUE", oi.getId(), "ISS-" + oi.getId(),
                    oi.getOrder().getId(), oi.getOrder().getOrderNumber(),
                    oi.getCategory().name(), oi.getCategory().name(),
                    oi.getDescription(), oi.getStatus().name(),
                    oi.getResolutionRemarks(), oi.getCreatedAt()
            ));
        }
        for (FinancialDispute fd : financialDisputeRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId())) {
            out.add(new UnifiedComplaintDto(
                    "FINANCIAL_DISPUTE", fd.getId(), fd.getDisputeReference(),
                    fd.getOrder().getId(), fd.getOrder().getOrderNumber(),
                    "FINANCIAL_DISPUTE", fd.getSubject(),
                    fd.getDescription(), fd.getStatus().name(),
                    fd.getResolutionNote(), fd.getCreatedAt()
            ));
        }
        out.sort((a, b) -> b.createdAt().compareTo(a.createdAt()));
        return out;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public List<UnifiedComplaintDto> listUnifiedBuyerComplaints(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        List<UnifiedComplaintDto> out = new ArrayList<>();
        for (OrderIssue issue : orderIssueRepository.findByBuyerIdWithDetails(buyer.getId())) {
            out.add(new UnifiedComplaintDto(
                    "ORDER_ISSUE", issue.getId(), "ISS-" + issue.getId(),
                    issue.getOrder().getId(), issue.getOrder().getOrderNumber(),
                    issue.getCategory().name(), issue.getCategory().name(),
                    issue.getDescription(), issue.getStatus().name(),
                    issue.getResolutionRemarks(), issue.getCreatedAt()
            ));
        }
        for (FinancialDispute dispute : financialDisputeRepository.findByBuyerIdOrderByCreatedAtDesc(buyer.getId())) {
            out.add(new UnifiedComplaintDto(
                    "FINANCIAL_DISPUTE", dispute.getId(), dispute.getDisputeReference(),
                    dispute.getOrder().getId(), dispute.getOrder().getOrderNumber(),
                    "FINANCIAL_DISPUTE", dispute.getSubject(),
                    dispute.getDescription(), dispute.getStatus().name(),
                    dispute.getResolutionNote(), dispute.getCreatedAt()
            ));
        }
        out.sort((left, right) -> right.createdAt().compareTo(left.createdAt()));
        return out;
    }

    // -------------------------------------------------------------------------
    // Module H & I: Account Settings, Security, Sessions, Password & Deactivation
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public UserPreferenceDto getUserPreferences(AuthenticatedPrincipal principal) {
        User user = userRepository.findById(principal.userId()).orElseThrow();
        final User targetUser = user;
        UserPreference p = userPrefRepository.findByUserId(targetUser.getId())
                .orElseGet(() -> {
                    UserPreference up = new UserPreference();
                    up.setUser(targetUser);
                    return up;
                });
        return toUserPrefDto(targetUser, p);
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public UserPreferenceDto updateUserPreferences(AuthenticatedPrincipal principal, UpdateUserPreferenceRequest req) {
        User user = userRepository.findById(principal.userId()).orElseThrow();
        if (req.preferredLanguage() != null && !req.preferredLanguage().isBlank()) {
            String lang = LanguageSupport.normalizeOrNull(req.preferredLanguage());
            if (lang == null) {
                throw new IllegalArgumentException("Unsupported language: " + req.preferredLanguage());
            }
            user.setPreferredLanguage(lang);
            user.setLanguagePreferenceExplicit(true);
            user = userRepository.save(user);
        }
        final User targetUser = user;
        UserPreference p = userPrefRepository.findByUserId(targetUser.getId())
                .orElseGet(() -> {
                    UserPreference up = new UserPreference();
                    up.setUser(targetUser);
                    return up;
                });
        p.setDateFormat(req.dateFormat().trim());
        p.setNumberFormat(req.numberFormat().trim());
        p.setCurrencyDisplay(req.currencyDisplay().trim().toUpperCase());
        p.setTimezone(req.timezone().trim());
        p.setProfilePublic(req.profilePublic());
        p.setAllowBuyerMessages(req.allowBuyerMessages());
        p.setHighContrast(req.highContrast());
        p = userPrefRepository.save(p);
        return toUserPrefDto(targetUser, p);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public List<ActiveSessionDto> listActiveSessions(AuthenticatedPrincipal principal) {
        Instant now = Instant.now();
        return refreshTokenRepository.findByUserIdAndRevokedAtIsNull(principal.userId()).stream()
                .filter(rt -> rt.getExpiresAt().isAfter(now))
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(rt -> new ActiveSessionDto(
                        rt.getId(),
                        rt.getRoleAccount().getRole().name(),
                        rt.getUserAgent(),
                        rt.getIpAddress(),
                        rt.getCreatedAt(),
                        rt.getLastUsedAt(),
                        rt.getExpiresAt(),
                        true
                ))
                .toList();
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public void revokeSession(AuthenticatedPrincipal principal, Long sessionId) {
        RefreshToken rt = refreshTokenRepository.findById(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Session not found"));
        if (!Objects.equals(rt.getUser().getId(), principal.userId())) {
            throw new AccessDeniedException("Not authorized to revoke this session");
        }
        if (rt.getRevokedAt() == null) {
            rt.setRevokedAt(Instant.now());
            rt.setRevocationReason("USER_REVOKED");
            refreshTokenRepository.save(rt);
        }
        recordAudit(userRepository.findById(principal.userId()).orElseThrow(),
                "SESSION_REVOKED", "REFRESH_TOKEN", rt.getId());
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public void revokeAllSessions(AuthenticatedPrincipal principal) {
        Instant now = Instant.now();
        for (RefreshToken rt : refreshTokenRepository.findByUserIdAndRevokedAtIsNull(principal.userId())) {
            rt.setRevokedAt(now);
            rt.setRevocationReason("USER_REVOKED_ALL");
            refreshTokenRepository.save(rt);
        }
        User user = userRepository.findById(principal.userId()).orElseThrow();
        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0L) + 1L);
        userRepository.save(user);
        recordAudit(user, "ALL_SESSIONS_REVOKED", "USER", user.getId());
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public void changePassword(AuthenticatedPrincipal principal, ChangePasswordRequest req) {
        User user = userRepository.findById(principal.userId()).orElseThrow();
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new AccessDeniedException("Current password is incorrect");
        }
        passwordPolicyValidator.validate(req.newPassword());
        user.setPasswordHash(passwordEncoder.encode(req.newPassword()));
        user.setTokenVersion((user.getTokenVersion() != null ? user.getTokenVersion() : 0L) + 1L);
        user = userRepository.saveAndFlush(user);
        refreshTokenService.revokeAllUserSessions(
                user.getId(),
                RefreshTokenService.REASON_PASSWORD_RESET
        );
        user = userRepository.findById(principal.userId()).orElseThrow();
        notifyUser(user, "PASSWORD_CHANGED", "SECURITY",
                "Password changed", "Your account password was updated.", "/farmer/security");
        recordAudit(user, "PASSWORD_CHANGED", "USER", user.getId());
    }

    @Transactional(readOnly = true)
    @PreAuthorize("isAuthenticated()")
    public List<DeactivationRequestDto> listDeactivationRequests(AuthenticatedPrincipal principal) {
        return deactivationRepository.findByUserIdOrderByCreatedAtDesc(principal.userId()).stream()
                .map(d -> new DeactivationRequestDto(d.getId(), d.getReason(), d.getStatus(), d.getReviewNote(), d.getCreatedAt()))
                .toList();
    }

    @Transactional
    @PreAuthorize("isAuthenticated()")
    public DeactivationRequestDto requestDeactivation(AuthenticatedPrincipal principal, CreateDeactivationRequest req) {
        User user = userRepository.findById(principal.userId()).orElseThrow();
        if (!passwordEncoder.matches(req.currentPassword(), user.getPasswordHash())) {
            throw new AccessDeniedException("Password confirmation failed");
        }
        AccountDeactivationRequest d = new AccountDeactivationRequest();
        d.setUser(user);
        d.setReason(req.reason().trim());
        d.setStatus(DeactivationRequestStatus.PENDING);
        d = deactivationRepository.save(d);
        recordAudit(user, "DEACTIVATION_REQUESTED", "ACCOUNT_DEACTIVATION", d.getId());
        return new DeactivationRequestDto(d.getId(), d.getReason(), d.getStatus(), d.getReviewNote(), d.getCreatedAt());
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Conversation requireParticipantConversation(AuthenticatedPrincipal principal, Long conversationId) {
        Conversation c = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        if ("FARMER".equals(principal.activeRole())) {
            Farmer farmer = identityResolver.requireActiveFarmer(principal);
            if (!Objects.equals(c.getFarmer().getId(), farmer.getId())) {
                throw new AccessDeniedException("Conversation does not belong to this farmer");
            }
        } else if ("BUYER".equals(principal.activeRole())) {
            Buyer buyer = identityResolver.requireActiveBuyer(principal);
            if (!Objects.equals(c.getBuyer().getId(), buyer.getId())) {
                throw new AccessDeniedException("Conversation does not belong to this buyer");
            }
        } else if (!"ADMIN".equals(principal.activeRole())) {
            throw new AccessDeniedException("Not authorized");
        }
        return c;
    }

    private NotificationDto toNotificationDto(Notification n) {
        return new NotificationDto(
                n.getId(), n.getNotificationType(), n.getCategory(),
                n.getTitle(), n.getBody(), n.getRelatedRoute(),
                n.getReadAt(), n.getArchivedAt(), n.getCreatedAt()
        );
    }

    private NotificationPreferenceDto toNotifPrefDto(NotificationPreference p) {
        return new NotificationPreferenceDto(
                p.isInAppEnabled(), p.isEmailEnabled(), p.isSmsEnabled(), p.isPushEnabled(),
                p.isBuyerInquiriesEnabled(), p.isNegotiationsEnabled(), p.isOrdersEnabled(),
                p.isDeliveryUpdatesEnabled(), p.isPaymentUpdatesEnabled(), p.isSettlementUpdatesEnabled(),
                p.isSupplyVerificationEnabled(), p.isSupportTicketsEnabled(), p.isAnnouncementsEnabled(),
                false, false
        );
    }

    private ConversationDto toConversationDto(Conversation c, Long viewerUserId, boolean includeMessages) {
        long unread = messageRepository.countByConversationIdAndReadAtIsNullAndSenderUserIdNot(c.getId(), viewerUserId);
        List<ConversationMessageDto> msgs = includeMessages
                ? messageRepository.findByConversationIdOrderByCreatedAtAsc(c.getId()).stream().map(this::toMessageDto).toList()
                : List.of();
        String buyerName = c.getBuyer().getOrganizationName() != null
                ? c.getBuyer().getOrganizationName() : c.getBuyer().getName();
        return new ConversationDto(
                c.getId(), c.getConversationReference(),
                c.getFarmer().getId(), c.getFarmer().getRoleAccount().getUser().getFullName(),
                c.getBuyer().getId(), buyerName,
                c.getSupplyListing() != null ? c.getSupplyListing().getId() : null,
                c.getOrder() != null ? c.getOrder().getId() : null,
                c.getSubject(), c.getStatus(), c.getLastMessagePreview(),
                c.getLastMessageAt(), unread, msgs
        );
    }

    private ConversationMessageDto toMessageDto(ConversationMessage m) {
        return new ConversationMessageDto(
                m.getId(), m.getConversation().getId(),
                m.getSenderUser().getId(), m.getSenderUser().getFullName(), m.getSenderRole(),
                m.getBody(), m.getAttachmentName(), m.getAttachmentStorageKey() != null,
                m.getReadAt(), m.isReported(), m.getCreatedAt()
        );
    }

    private FaqDto toFaqDto(Faq f) {
        return new FaqDto(f.getId(), f.getCategory(), f.getQuestion(), f.getAnswer(),
                f.getHelpfulCount(), f.getNotHelpfulCount(), f.getViewCount());
    }

    private SupportTicketDto toTicketDto(SupportTicket t) {
        List<SupportTicketMessageDto> msgs = ticketMessageRepository.findByTicketIdOrderByCreatedAtAsc(t.getId()).stream()
                .map(m -> new SupportTicketMessageDto(
                        m.getId(), m.getSenderUser().getFullName(), m.getSenderRole(),
                        m.getMessage(), m.getAttachmentName(), m.getAttachmentStorageKey() != null, m.getCreatedAt()
                )).toList();
        return new SupportTicketDto(
                t.getId(), t.getTicketReference(), t.getUserRole(), t.getCategory(),
                t.getRelatedModule(), t.getRelatedOrder() != null ? t.getRelatedOrder().getId() : null,
                t.getSubject(), t.getDescription(), t.getStatus(), t.getResolutionNotes(),
                t.getCreatedAt(), t.getUpdatedAt(), msgs
        );
    }

    private UserPreferenceDto toUserPrefDto(User user, UserPreference p) {
        return new UserPreferenceDto(
                user.getPreferredLanguage(), p.getDateFormat(), p.getNumberFormat(),
                p.getCurrencyDisplay(), p.getTimezone(), p.isProfilePublic(),
                p.isAllowBuyerMessages(), p.isHighContrast(), p.getUpdatedAt()
        );
    }

    private void notifyUser(User user, String type, String category, String title, String body, String route) {
        Notification n = new Notification();
        n.setUser(user);
        n.setChannel(NotificationChannel.IN_APP);
        n.setNotificationType(type);
        n.setCategory(category);
        n.setTitle(title);
        n.setBody(body);
        n.setRelatedRoute(route);
        notificationRepository.save(n);
    }

    private void recordAudit(User actor, String action, String entityType, Long entityId) {
        AuditLog log = new AuditLog();
        log.setActorUser(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        auditLogRepository.save(log);
    }

    private static String trimToNull(String val) {
        if (val == null || val.isBlank()) return null;
        return val.trim();
    }
}
