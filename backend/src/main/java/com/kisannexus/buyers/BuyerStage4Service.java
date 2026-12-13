package com.kisannexus.buyers;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.dto.BuyerStage4Dtos.*;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.common.storage.PrivateStorageService;
import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.orders.OrderRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import com.kisannexus.verification.VerificationDocument;
import com.kisannexus.verification.VerificationDocumentRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class BuyerStage4Service {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private final DomainIdentityResolver identityResolver;
    private final BuyerRepository buyerRepository;
    private final BuyerDeliveryAddressRepository addressRepository;
    private final VerificationDocumentRepository documentRepository;
    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final RoleAccountRepository roleAccountRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationRepository notificationRepository;
    private final PrivateStorageService storageService;

    public record BinaryPayload(byte[] bytes, String contentType, String filename) {
    }

    public BuyerStage4Service(
            DomainIdentityResolver identityResolver,
            BuyerRepository buyerRepository,
            BuyerDeliveryAddressRepository addressRepository,
            VerificationDocumentRepository documentRepository,
            OrderRepository orderRepository,
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository,
            AuditLogRepository auditLogRepository,
            NotificationRepository notificationRepository,
            PrivateStorageService storageService
    ) {
        this.identityResolver = identityResolver;
        this.buyerRepository = buyerRepository;
        this.addressRepository = addressRepository;
        this.documentRepository = documentRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationRepository = notificationRepository;
        this.storageService = storageService;
    }

    // -------------------------------------------------------------------------
    // Business Profile Overview, Business Info, Contact & Location
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('buyer:profile:read')")
    public BuyerFullProfileDto getFullProfile(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        return toFullProfileDto(buyer);
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerFullProfileDto updateBusinessInfo(
            AuthenticatedPrincipal principal,
            UpdateBuyerBusinessInfoRequest req
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        if (req.minOrderQuantity() != null
                && req.maxOrderQuantity() != null
                && req.maxOrderQuantity().compareTo(req.minOrderQuantity()) < 0) {
            throw new IllegalArgumentException("Maximum order quantity cannot be less than minimum order quantity");
        }
        String web = trimToNull(req.websiteUrl());
        if (web != null && !web.matches("^https?://.+")) {
            throw new IllegalArgumentException("Website URL must start with http:// or https://");
        }

        buyer.setOrganizationName(req.organizationName().trim());
        buyer.setTradeName(trimToNull(req.tradeName()));
        buyer.setBuyerType(req.buyerType());
        buyer.setBusinessCategory(trimToNull(req.businessCategory()));
        buyer.setBusinessDescription(trimToNull(req.businessDescription()));
        buyer.setYearEstablished(req.yearEstablished());
        buyer.setWebsiteUrl(web);
        buyer.setRegistrationNumber(trimToNull(req.registrationNumber()));
        buyer.setTaxId(trimToNull(req.taxId()));
        buyer.setPreferredVarieties(trimToNull(req.preferredVarieties()));
        buyer.setMinOrderQuantity(req.minOrderQuantity());
        buyer.setMaxOrderQuantity(req.maxOrderQuantity());
        buyer.setQuantityUnit(req.quantityUnit());
        buyer.setExpectedQuality(req.expectedQuality());
        buyer.setPurchasingFrequency(trimToNull(req.purchasingFrequency()));
        buyer.setDeliveryPreference(trimToNull(req.deliveryPreference()));
        if (req.profilePublic() != null) {
            buyer.setProfilePublic(req.profilePublic());
        }
        buyer = buyerRepository.save(buyer);

        recordAudit(buyer.getRoleAccount().getUser(), "BUYER_BUSINESS_INFO_UPDATED", "BUYER", buyer.getId(), "{}");
        return toFullProfileDto(buyer);
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerFullProfileDto updateContactInfo(
            AuthenticatedPrincipal principal,
            UpdateBuyerContactRequest req
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        RoleAccount roleAccount = buyer.getRoleAccount();
        User user = roleAccount.getUser();

        buyer.setPrimaryContactName(req.primaryContactName().trim());
        buyer.setContactDesignation(trimToNull(req.contactDesignation()));
        buyer.setBusinessPhone(trimToNull(req.businessPhone()));
        buyer.setAlternateContact(trimToNull(req.alternateContact()));
        buyer.setCommunicationPreference(trimToNull(req.communicationPreference()));

        if (req.email() != null && !req.email().isBlank()) {
            String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(req.email());
            String currentEmail = roleAccount.getEmail() != null ? roleAccount.getEmail() : user.getEmail();
            if (normalizedEmail != null && !normalizedEmail.equalsIgnoreCase(currentEmail)) {
                boolean usedByOtherUser = userRepository.findByEmailIgnoreCase(normalizedEmail)
                        .map(other -> !Objects.equals(other.getId(), user.getId()))
                        .orElse(false);
                boolean usedByOtherRole = roleAccountRepository.findByEmailIgnoreCase(normalizedEmail)
                        .map(other -> !Objects.equals(other.getUser().getId(), user.getId()))
                        .orElse(false);
                if (usedByOtherUser || usedByOtherRole) {
                    throw new IllegalArgumentException("Email address is already registered to another account");
                }
                user.setEmail(normalizedEmail);
                user.setEmailVerified(false);
                roleAccount.setEmail(normalizedEmail);
                roleAccount.setEmailVerified(false);
                userRepository.save(user);
                roleAccountRepository.save(roleAccount);
            }
        }

        if (req.preferredLanguage() != null && !req.preferredLanguage().isBlank()) {
            String normalizedLang = LanguageSupport.normalizeOrNull(req.preferredLanguage());
            if (normalizedLang == null) {
                throw new IllegalArgumentException("Unsupported language preference. Supported: en, hi, mr");
            }
            user.setPreferredLanguage(normalizedLang);
            user.setLanguagePreferenceExplicit(true);
            userRepository.save(user);
        }

        buyer = buyerRepository.save(buyer);
        recordAudit(user, "BUYER_CONTACT_UPDATED", "BUYER", buyer.getId(), "{}");
        return toFullProfileDto(buyer);
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerFullProfileDto updateLocationInfo(
            AuthenticatedPrincipal principal,
            UpdateBuyerLocationRequest req
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        buyer.setRegisteredLocation(trimToNull(req.registeredLocation()));
        buyer.setOperationalLocation(trimToNull(req.operationalLocation()));
        buyer.setDeliveryLocation(trimToNull(req.deliveryLocation()));
        buyer.setBillingAddress(trimToNull(req.billingAddress()));
        buyer = buyerRepository.save(buyer);

        recordAudit(buyer.getRoleAccount().getUser(), "BUYER_LOCATION_UPDATED", "BUYER", buyer.getId(), "{}");
        return toFullProfileDto(buyer);
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerFullProfileDto uploadLogo(AuthenticatedPrincipal principal, MultipartFile file) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        String oldKey = buyer.getLogoStorageKey();
        PrivateStorageService.StoredFileResult stored = storageService.storeImage(file, "buyer-" + buyer.getId() + "/logo");
        buyer.setLogoStorageKey(stored.storageKey());
        buyer = buyerRepository.save(buyer);
        if (oldKey != null && !oldKey.equals(stored.storageKey())) {
            storageService.deleteIfExists(oldKey);
        }
        recordAudit(buyer.getRoleAccount().getUser(), "BUYER_LOGO_UPDATED", "BUYER", buyer.getId(), "{}");
        return toFullProfileDto(buyer);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('buyer:profile:read')")
    public BinaryPayload loadLogo(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        if (!hasText(buyer.getLogoStorageKey())) {
            throw new IllegalArgumentException("Buyer logo not uploaded");
        }
        byte[] bytes = storageService.loadFileBytes(buyer.getLogoStorageKey());
        String key = buyer.getLogoStorageKey().toLowerCase(Locale.ROOT);
        String ct = key.endsWith(".png") ? "image/png" : key.endsWith(".webp") ? "image/webp" : "image/jpeg";
        return new BinaryPayload(bytes, ct, "buyer-logo-" + buyer.getId());
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerFullProfileDto deleteLogo(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        String oldKey = buyer.getLogoStorageKey();
        buyer.setLogoStorageKey(null);
        buyer = buyerRepository.save(buyer);
        storageService.deleteIfExists(oldKey);
        recordAudit(buyer.getRoleAccount().getUser(), "BUYER_LOGO_DELETED", "BUYER", buyer.getId(), "{}");
        return toFullProfileDto(buyer);
    }

    // -------------------------------------------------------------------------
    // Business Verification & Document Management
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('buyer:profile:read')")
    public BuyerVerificationOverviewDto getVerificationOverview(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        List<VerificationDocument> docs = documentRepository.findByBuyerIdOrderByUploadedAtDesc(buyer.getId());
        LocalDate today = LocalDate.now(IST);

        List<BuyerDocumentDto> docDtos = docs.stream()
                .map(d -> toDocumentDto(d, today))
                .toList();

        List<VerificationDocumentType> checklistTypes = checklistTypesForBuyer(buyer.getBuyerType());
        List<VerificationChecklistItemDto> checklist = checklistTypes.stream().map(type -> {
            List<BuyerDocumentDto> matching = docDtos.stream()
                    .filter(d -> d.documentType() == type && d.replacedById() == null)
                    .toList();
            BuyerDocumentDto latest = matching.isEmpty() ? null : matching.get(0);
            String uiStatus = latest == null ? "NOT_SUBMITTED" : toUiVerificationStatus(latest.reviewStatus());
            boolean recommended = type == VerificationDocumentType.PAN || type == VerificationDocumentType.GST_CERT
                    || (type == VerificationDocumentType.FSSAI_LICENSE
                    && (buyer.getBuyerType() == BuyerType.PROCESSOR || buyer.getBuyerType() == BuyerType.RESTAURANT_HOTEL || buyer.getBuyerType() == BuyerType.GROCERY));
            return new VerificationChecklistItemDto(
                    type,
                    type.name(),
                    recommended,
                    latest != null,
                    uiStatus,
                    latest != null ? latest.id() : null,
                    latest != null ? latest.rejectionReason() : null
            );
        }).toList();

        int verifiedDocs = (int) docDtos.stream().filter(d -> d.reviewStatus() == VerificationStatus.VERIFIED && d.replacedById() == null).count();
        int rejectedOrResubmit = (int) docDtos.stream().filter(d -> (d.reviewStatus() == VerificationStatus.REJECTED || d.reviewStatus() == VerificationStatus.RESUBMISSION_REQUIRED) && d.replacedById() == null).count();

        String overallUi = toUiVerificationStatus(buyer.getVerificationStatus(), docDtos.size());

        List<VerificationHistoryEventDto> history = auditLogRepository
                .findByEntityTypeAndEntityIdOrderByOccurredAtDesc("BUYER", buyer.getId())
                .stream()
                .filter(a -> a.getAction().contains("VERIFICATION") || a.getAction().contains("DOC"))
                .limit(20)
                .map(a -> new VerificationHistoryEventDto(
                        a.getId(),
                        a.getAction(),
                        a.getActorUser() != null ? a.getActorUser().getFullName() : "System",
                        a.getMetadataJson(),
                        a.getOccurredAt()
                ))
                .toList();

        return new BuyerVerificationOverviewDto(
                buyer.getVerificationStatus(),
                buyer.getBuyerType(),
                overallUi,
                docDtos.size(),
                verifiedDocs,
                rejectedOrResubmit,
                checklist,
                docDtos,
                history
        );
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerDocumentDto uploadDocument(
            AuthenticatedPrincipal principal,
            VerificationDocumentType documentType,
            String documentName,
            LocalDate expiryDate,
            MultipartFile file
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        if (expiryDate != null && expiryDate.isBefore(LocalDate.now(IST))) {
            throw new IllegalArgumentException("Document expiry date cannot be in the past");
        }
        String cleanName = hasText(documentName) ? documentName.trim() : documentType.name();
        if (cleanName.length() > 180) {
            throw new IllegalArgumentException("Document name must not exceed 180 characters");
        }

        PrivateStorageService.StoredFileResult stored = storageService.storeDocument(file, "buyer-" + buyer.getId() + "/docs");

        VerificationDocument doc = new VerificationDocument();
        doc.setOwnerType(VerificationOwnerType.BUYER);
        doc.setBuyer(buyer);
        doc.setRoleAccount(buyer.getRoleAccount());
        doc.setDocumentType(documentType);
        doc.setDocumentCategory(normalizeCategory(documentType));
        doc.setDocumentName(cleanName);
        doc.setStorageKey(stored.storageKey());
        doc.setOriginalFileName(stored.originalFileName());
        doc.setContentType(stored.contentType());
        doc.setFileSizeBytes(stored.fileSizeBytes());
        doc.setExpiryDate(expiryDate);
        // Never self-verify upon upload; always awaits admin review
        doc.setReviewStatus(VerificationStatus.PENDING);
        doc = documentRepository.save(doc);

        recordAudit(
                buyer.getRoleAccount().getUser(),
                "BUYER_DOC_UPLOADED",
                "BUYER",
                buyer.getId(),
                "{\"documentId\":" + doc.getId() + ",\"type\":\"" + documentType.name() + "\"}"
        );
        return toDocumentDto(doc, LocalDate.now(IST));
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerDocumentDto replaceDocument(
            AuthenticatedPrincipal principal,
            Long docId,
            String documentName,
            LocalDate expiryDate,
            MultipartFile file
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        VerificationDocument previous = documentRepository.findByIdAndBuyerId(docId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Document not found or access denied"));

        BuyerDocumentDto created = uploadDocument(
                principal,
                previous.getDocumentType(),
                hasText(documentName) ? documentName : previous.getDocumentName(),
                expiryDate != null ? expiryDate : previous.getExpiryDate(),
                file
        );

        previous.setReplacedById(created.id());
        documentRepository.save(previous);
        recordAudit(
                buyer.getRoleAccount().getUser(),
                "BUYER_DOC_REPLACED",
                "BUYER",
                buyer.getId(),
                "{\"previousDocId\":" + docId + ",\"newDocId\":" + created.id() + "}"
        );
        return created;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('buyer:profile:read')")
    public BinaryPayload loadDocumentFile(AuthenticatedPrincipal principal, Long docId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        VerificationDocument doc = documentRepository.findByIdAndBuyerId(docId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Document not found or access denied"));
        byte[] bytes = storageService.loadFileBytes(doc.getStorageKey());
        String ct = hasText(doc.getContentType()) ? doc.getContentType() : "application/pdf";
        String fn = hasText(doc.getOriginalFileName()) ? doc.getOriginalFileName() : "document-" + docId;
        return new BinaryPayload(bytes, ct, fn);
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public void deleteDocument(AuthenticatedPrincipal principal, Long docId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        VerificationDocument doc = documentRepository.findByIdAndBuyerId(docId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Document not found or access denied"));
        if (doc.getReviewStatus() == VerificationStatus.VERIFIED) {
            throw new IllegalStateException("Verified compliance documents cannot be deleted; upload a replacement instead");
        }
        String key = doc.getStorageKey();
        documentRepository.delete(doc);
        storageService.deleteIfExists(key);
        recordAudit(
                buyer.getRoleAccount().getUser(),
                "BUYER_DOC_DELETED",
                "BUYER",
                buyer.getId(),
                "{\"documentId\":" + docId + "}"
        );
    }

    // -------------------------------------------------------------------------
    // Admin Verification Decisions (Never callable by Buyers)
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAuthority('admin:users:manage')")
    public BuyerFullProfileDto adminDecideBuyerVerification(
            AuthenticatedPrincipal adminPrincipal,
            Long buyerId,
            AdminBuyerVerificationDecisionRequest req
    ) {
        Buyer buyer = buyerRepository.findById(buyerId)
                .orElseThrow(() -> new IllegalArgumentException("Buyer not found"));
        User adminUser = userRepository.findById(adminPrincipal.userId()).orElseThrow();

        buyer.setVerificationStatus(req.decision());
        buyer = buyerRepository.save(buyer);

        recordAudit(
                adminUser,
                "ADMIN_BUYER_VERIFICATION_" + req.decision().name(),
                "BUYER",
                buyer.getId(),
                "{\"reason\":" + jsonString(req.reason()) + "}"
        );

        Notification notif = new Notification();
        notif.setUser(buyer.getRoleAccount().getUser());
        notif.setChannel(NotificationChannel.IN_APP);
        notif.setNotificationType("BUYER_VERIFICATION_" + req.decision().name());
        notif.setTitle("Business verification status: " + req.decision().name());
        notif.setBody(hasText(req.reason())
                ? req.reason().trim()
                : "Your buyer account verification status was updated to " + req.decision().name());
        notif.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(notif);

        return toFullProfileDto(buyer);
    }

    @Transactional
    @PreAuthorize("hasAuthority('admin:users:manage')")
    public BuyerDocumentDto adminReviewBuyerDocument(
            AuthenticatedPrincipal adminPrincipal,
            Long docId,
            AdminBuyerVerificationDecisionRequest req
    ) {
        VerificationDocument doc = documentRepository.findById(docId)
                .orElseThrow(() -> new IllegalArgumentException("Document not found"));
        if (doc.getOwnerType() != VerificationOwnerType.BUYER || doc.getBuyer() == null) {
            throw new IllegalArgumentException("Document is not a buyer verification document");
        }
        User adminUser = userRepository.findById(adminPrincipal.userId()).orElseThrow();

        doc.setReviewStatus(req.decision());
        doc.setReviewedByUser(adminUser);
        doc.setReviewedAt(Instant.now());
        doc.setRejectionReason(trimToNull(req.reason()));
        doc = documentRepository.save(doc);

        recordAudit(
                adminUser,
                "ADMIN_BUYER_DOC_" + req.decision().name(),
                "BUYER",
                doc.getBuyer().getId(),
                "{\"documentId\":" + doc.getId() + ",\"reason\":" + jsonString(req.reason()) + "}"
        );
        return toDocumentDto(doc, LocalDate.now(IST));
    }

    // -------------------------------------------------------------------------
    // Delivery Address Management (Snapshots in orders table remain immutable)
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('buyer:profile:read')")
    public List<BuyerDeliveryAddressDto> listAddresses(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        List<BuyerDeliveryAddress> addresses = addressRepository.findByBuyerIdOrderByIsDefaultDescUpdatedAtDesc(buyer.getId());
        Set<String> orderSnapshots = orderAddressSnapshotsForBuyer(buyer.getId());
        return addresses.stream()
                .map(a -> toAddressDto(a, orderSnapshots))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerDeliveryAddressDto createAddress(
            AuthenticatedPrincipal principal,
            DeliveryAddressUpsertRequest req
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        List<BuyerDeliveryAddress> existing = addressRepository.findByBuyerIdOrderByIsDefaultDescUpdatedAtDesc(buyer.getId());
        boolean makeDefault = req.isDefault() || existing.isEmpty();

        if (makeDefault) {
            clearExistingDefaultFlag(existing);
        }

        BuyerDeliveryAddress addr = new BuyerDeliveryAddress();
        addr.setBuyer(buyer);
        applyAddressFields(addr, req, makeDefault);
        addr = addressRepository.save(addr);

        if (makeDefault) {
            syncDefaultDeliveryLocation(buyer, addr);
        }
        recordAudit(buyer.getRoleAccount().getUser(), "BUYER_ADDRESS_CREATED", "BUYER", buyer.getId(), "{\"addressId\":" + addr.getId() + "}");
        return toAddressDto(addr, orderAddressSnapshotsForBuyer(buyer.getId()));
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerDeliveryAddressDto updateAddress(
            AuthenticatedPrincipal principal,
            Long addressId,
            DeliveryAddressUpsertRequest req
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        BuyerDeliveryAddress addr = addressRepository.findByIdAndBuyerId(addressId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Delivery address not found or access denied"));

        List<BuyerDeliveryAddress> existing = addressRepository.findByBuyerIdOrderByIsDefaultDescUpdatedAtDesc(buyer.getId());
        if (req.isDefault()) {
            clearExistingDefaultFlag(existing);
        }
        boolean defaultState = req.isDefault() || Boolean.TRUE.equals(addr.getIsDefault());
        applyAddressFields(addr, req, defaultState);
        addr = addressRepository.save(addr);

        if (defaultState) {
            syncDefaultDeliveryLocation(buyer, addr);
        }
        recordAudit(buyer.getRoleAccount().getUser(), "BUYER_ADDRESS_UPDATED", "BUYER", buyer.getId(), "{\"addressId\":" + addr.getId() + "}");
        return toAddressDto(addr, orderAddressSnapshotsForBuyer(buyer.getId()));
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public BuyerDeliveryAddressDto setDefaultAddress(AuthenticatedPrincipal principal, Long addressId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        BuyerDeliveryAddress addr = addressRepository.findByIdAndBuyerId(addressId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Delivery address not found or access denied"));

        List<BuyerDeliveryAddress> existing = addressRepository.findByBuyerIdOrderByIsDefaultDescUpdatedAtDesc(buyer.getId());
        clearExistingDefaultFlag(existing);
        addr.setIsDefault(true);
        addr = addressRepository.save(addr);
        syncDefaultDeliveryLocation(buyer, addr);

        recordAudit(buyer.getRoleAccount().getUser(), "BUYER_ADDRESS_DEFAULT_SET", "BUYER", buyer.getId(), "{\"addressId\":" + addressId + "}");
        return toAddressDto(addr, orderAddressSnapshotsForBuyer(buyer.getId()));
    }

    @Transactional
    @PreAuthorize("hasAuthority('buyer:profile:update')")
    public void deleteAddress(AuthenticatedPrincipal principal, Long addressId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        BuyerDeliveryAddress addr = addressRepository.findByIdAndBuyerId(addressId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Delivery address not found or access denied"));

        Set<String> snapshots = orderAddressSnapshotsForBuyer(buyer.getId());
        String formatted = formatAddressLine(addr);
        if (snapshots.contains(formatted)) {
            boolean hasActiveOrderWithAddress = orderRepository.findByBuyerId(buyer.getId()).stream()
                    .filter(o -> o.getStatus() != OrderStatus.CANCELLED && o.getStatus() != OrderStatus.COMPLETED)
                    .anyMatch(o -> formatted.equals(o.getDeliveryAddressSnapshot()));
            if (hasActiveOrderWithAddress) {
                throw new IllegalStateException("Cannot delete an address actively referenced by an uncompleted order");
            }
        }

        boolean wasDefault = Boolean.TRUE.equals(addr.getIsDefault());
        addressRepository.delete(addr);

        if (wasDefault) {
            List<BuyerDeliveryAddress> remaining = addressRepository.findByBuyerIdOrderByIsDefaultDescUpdatedAtDesc(buyer.getId());
            if (!remaining.isEmpty()) {
                BuyerDeliveryAddress next = remaining.get(0);
                next.setIsDefault(true);
                addressRepository.save(next);
                syncDefaultDeliveryLocation(buyer, next);
            }
        }
        recordAudit(buyer.getRoleAccount().getUser(), "BUYER_ADDRESS_DELETED", "BUYER", buyer.getId(), "{\"addressId\":" + addressId + "}");
    }

    // -------------------------------------------------------------------------
    // Helpers & Completion Computation
    // -------------------------------------------------------------------------

    private BuyerFullProfileDto toFullProfileDto(Buyer b) {
        RoleAccount ra = b.getRoleAccount();
        User u = ra.getUser();
        String email = hasText(ra.getEmail()) ? ra.getEmail() : u.getEmail();

        boolean bizDone = hasText(b.getOrganizationName()) && b.getBuyerType() != null;
        boolean contactDone = hasText(b.getPrimaryContactName()) && hasText(email) && (hasText(b.getBusinessPhone()) || hasText(u.getMobileNumber()));
        boolean addressDone = hasText(b.getRegisteredLocation()) || hasText(b.getDeliveryLocation()) || addressRepository.countByBuyerId(b.getId()) > 0;
        long docCount = documentRepository.findByBuyerIdOrderByUploadedAtDesc(b.getId()).size();
        boolean docsSubmitted = docCount > 0;
        boolean verified = b.getVerificationStatus() == VerificationStatus.VERIFIED;

        List<ProfileSectionCompletion> breakdown = List.of(
                new ProfileSectionCompletion("business", "Business Information", bizDone ? 25 : 0, 25, bizDone),
                new ProfileSectionCompletion("contact", "Contact Details", contactDone ? 25 : 0, 25, contactDone),
                new ProfileSectionCompletion("address", "Business & Delivery Location", addressDone ? 25 : 0, 25, addressDone),
                new ProfileSectionCompletion("documents", "Compliance Documents Submitted", docsSubmitted ? 25 : 0, 25, docsSubmitted)
        );

        int pct = breakdown.stream().mapToInt(s -> s.earnedPoints()).sum();
        List<String> missing = new ArrayList<>();
        if (!bizDone) missing.add("Business name and buyer category");
        if (!contactDone) missing.add("Primary contact person and business phone");
        if (!addressDone) missing.add("Registered or delivery address");
        if (!docsSubmitted) missing.add("Compliance document upload");
        if (!verified) missing.add("Official admin verification approval");

        return new BuyerFullProfileDto(
                b.getId(),
                ra.getId(),
                u.getId(),
                u.getFullName(),
                b.getOrganizationName(),
                b.getTradeName(),
                b.getBuyerType(),
                b.getBusinessCategory(),
                b.getBusinessDescription(),
                b.getYearEstablished(),
                b.getWebsiteUrl(),
                b.getRegistrationNumber(),
                b.getTaxId(),
                b.getPrimaryContactName(),
                b.getContactDesignation(),
                email,
                Boolean.TRUE.equals(u.getEmailVerified()) || Boolean.TRUE.equals(ra.getEmailVerified()),
                u.getMobileNumber(),
                Boolean.TRUE.equals(u.getMobileVerified()),
                b.getBusinessPhone(),
                b.getAlternateContact(),
                b.getCommunicationPreference(),
                LanguageSupport.normalizeOrDefault(u.getPreferredLanguage()),
                b.getRegisteredLocation(),
                b.getOperationalLocation(),
                b.getDeliveryLocation(),
                b.getBillingAddress(),
                b.getPreferredVarieties(),
                b.getMinOrderQuantity(),
                b.getMaxOrderQuantity(),
                b.getQuantityUnit(),
                b.getExpectedQuality(),
                b.getPurchasingFrequency(),
                b.getDeliveryPreference(),
                Boolean.TRUE.equals(b.getProfilePublic()),
                hasText(b.getLogoStorageKey()),
                b.getVerificationStatus(),
                u.getIdentityStatus(),
                ra.getRoleStatus(),
                b.getCreatedAt(),
                b.getUpdatedAt(),
                pct == 100,
                pct,
                missing,
                breakdown,
                false,
                "Multi-user business staff accounts require multi-seat buyer RBAC extensions and are deferred as a future dependency."
        );
    }

    private List<VerificationDocumentType> checklistTypesForBuyer(BuyerType type) {
        List<VerificationDocumentType> list = new ArrayList<>();
        list.add(VerificationDocumentType.PAN);
        list.add(VerificationDocumentType.GST_CERT);
        list.add(VerificationDocumentType.INCORPORATION_CERT);
        list.add(VerificationDocumentType.UDYAM_REGISTRATION);
        list.add(VerificationDocumentType.FSSAI_LICENSE);
        if (type == BuyerType.FPO_ORG) {
            list.add(VerificationDocumentType.FPO_REGISTRATION_CERT);
        }
        list.add(VerificationDocumentType.OTHER);
        return list;
    }

    private String normalizeCategory(VerificationDocumentType type) {
        return switch (type) {
            case GST_CERT, PAN -> "TAX_IDENTITY";
            case INCORPORATION_CERT, UDYAM_REGISTRATION, FPO_REGISTRATION_CERT -> "BUSINESS_REGISTRATION";
            case FSSAI_LICENSE -> "FOOD_SAFETY";
            default -> "SUPPORTING";
        };
    }

    private String toUiVerificationStatus(VerificationStatus status) {
        if (status == null) return "NOT_SUBMITTED";
        return switch (status) {
            case PENDING -> "SUBMITTED";
            case UNDER_REVIEW -> "UNDER_REVIEW";
            case VERIFIED -> "VERIFIED";
            case REJECTED -> "REJECTED";
            case RESUBMISSION_REQUIRED -> "RESUBMISSION_REQUIRED";
        };
    }

    private String toUiVerificationStatus(VerificationStatus buyerStatus, int docCount) {
        if (buyerStatus == VerificationStatus.VERIFIED) return "VERIFIED";
        if (buyerStatus == VerificationStatus.REJECTED) return "REJECTED";
        if (buyerStatus == VerificationStatus.RESUBMISSION_REQUIRED) return "RESUBMISSION_REQUIRED";
        if (buyerStatus == VerificationStatus.UNDER_REVIEW) return "UNDER_REVIEW";
        return docCount > 0 ? "SUBMITTED" : "NOT_SUBMITTED";
    }

    private BuyerDocumentDto toDocumentDto(VerificationDocument d, LocalDate today) {
        boolean expired = d.getExpiryDate() != null && d.getExpiryDate().isBefore(today);
        return new BuyerDocumentDto(
                d.getId(),
                d.getDocumentType(),
                d.getDocumentCategory(),
                d.getDocumentName(),
                d.getOriginalFileName(),
                d.getContentType(),
                d.getFileSizeBytes(),
                d.getReviewStatus(),
                d.getRejectionReason(),
                d.getExpiryDate(),
                expired,
                d.getReplacedById(),
                d.getUploadedAt(),
                d.getUpdatedAt()
        );
    }

    private void applyAddressFields(BuyerDeliveryAddress a, DeliveryAddressUpsertRequest req, boolean makeDefault) {
        a.setLabel(req.label().trim());
        a.setContactPerson(req.contactPerson().trim());
        a.setPhoneNumber(req.phoneNumber().trim());
        a.setBuildingPremises(trimToNull(req.buildingPremises()));
        a.setStreetLocality(trimToNull(req.streetLocality()));
        a.setCityTownVillage(req.cityTownVillage().trim());
        a.setDistrict(trimToNull(req.district()));
        a.setState(req.state().trim());
        a.setPinCode(req.pinCode().trim());
        a.setCountry(hasText(req.country()) ? req.country().trim() : "India");
        a.setDeliveryInstructions(trimToNull(req.deliveryInstructions()));
        a.setIsDefault(makeDefault);
    }

    private void clearExistingDefaultFlag(List<BuyerDeliveryAddress> existing) {
        for (BuyerDeliveryAddress item : existing) {
            if (Boolean.TRUE.equals(item.getIsDefault())) {
                item.setIsDefault(false);
                addressRepository.save(item);
            }
        }
    }

    private void syncDefaultDeliveryLocation(Buyer buyer, BuyerDeliveryAddress addr) {
        buyer.setDeliveryLocation(formatAddressLine(addr));
        buyerRepository.save(buyer);
    }

    private String formatAddressLine(BuyerDeliveryAddress a) {
        List<String> parts = new ArrayList<>();
        if (hasText(a.getBuildingPremises())) parts.add(a.getBuildingPremises());
        if (hasText(a.getStreetLocality())) parts.add(a.getStreetLocality());
        parts.add(a.getCityTownVillage());
        if (hasText(a.getDistrict())) parts.add(a.getDistrict());
        parts.add(a.getState() + " - " + a.getPinCode());
        return String.join(", ", parts);
    }

    private Set<String> orderAddressSnapshotsForBuyer(Long buyerId) {
        return orderRepository.findByBuyerId(buyerId).stream()
                .map(o -> o.getDeliveryAddressSnapshot())
                .filter(s -> hasText(s))
                .collect(java.util.stream.Collectors.toSet());
    }

    private BuyerDeliveryAddressDto toAddressDto(BuyerDeliveryAddress a, Set<String> orderSnapshots) {
        boolean referenced = orderSnapshots.contains(formatAddressLine(a));
        return new BuyerDeliveryAddressDto(
                a.getId(),
                a.getLabel(),
                a.getContactPerson(),
                a.getPhoneNumber(),
                a.getBuildingPremises(),
                a.getStreetLocality(),
                a.getCityTownVillage(),
                a.getDistrict(),
                a.getState(),
                a.getPinCode(),
                a.getCountry(),
                a.getDeliveryInstructions(),
                Boolean.TRUE.equals(a.getIsDefault()),
                referenced,
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }

    private void recordAudit(User actor, String action, String entityType, Long entityId, String metadataJson) {
        AuditLog log = new AuditLog();
        log.setActorUser(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setMetadataJson(metadataJson);
        auditLogRepository.save(log);
    }

    private String jsonString(String v) {
        return v == null ? "null" : "\"" + v.replace("\"", "\\\"") + "\"";
    }

    private String trimToNull(String val) {
        if (val == null) return null;
        String t = val.trim();
        return t.isEmpty() ? null : t;
    }

    private boolean hasText(String val) {
        return val != null && !val.trim().isEmpty();
    }
}
