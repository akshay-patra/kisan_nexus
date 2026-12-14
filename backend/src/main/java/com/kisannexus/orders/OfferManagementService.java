package com.kisannexus.orders;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.farmers.dto.FarmerStage7Dtos.*;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class OfferManagementService {

    private static final EnumSet<OfferStatus> ACTIVE_OFFER_STATUSES =
            EnumSet.of(OfferStatus.PENDING, OfferStatus.COUNTERED);
    private static final ZoneId MARKET_ZONE = ZoneId.of("Asia/Kolkata");

    private final DomainIdentityResolver domainIdentityResolver;
    private final BuyerOfferRepository offerRepository;
    private final OfferHistoryRepository historyRepository;
    private final SupplyRepository supplyRepository;
    private final RequirementRepository requirementRepository;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;
    private final AuditLogRepository auditLogRepository;
    private final OrderCreationService orderCreationService;

    public OfferManagementService(
            DomainIdentityResolver domainIdentityResolver,
            BuyerOfferRepository offerRepository,
            OfferHistoryRepository historyRepository,
            SupplyRepository supplyRepository,
            RequirementRepository requirementRepository,
            UserRepository userRepository,
            NotificationRepository notificationRepository,
            AuditLogRepository auditLogRepository,
            OrderCreationService orderCreationService
    ) {
        this.domainIdentityResolver = domainIdentityResolver;
        this.offerRepository = offerRepository;
        this.historyRepository = historyRepository;
        this.supplyRepository = supplyRepository;
        this.requirementRepository = requirementRepository;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogRepository = auditLogRepository;
        this.orderCreationService = orderCreationService;
    }

    // -------------------------------------------------------------------------
    // Buyer creates offer on a farmer's active supply listing
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public OfferDto submitBuyerOffer(AuthenticatedPrincipal principal, BuyerCreateOfferRequest request) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        SupplyListing supply = supplyRepository.findById(request.supplyListingId())
                .orElseThrow(() -> new IllegalArgumentException("Supply listing not found"));

        ensureOfferableSupply(supply);
        if (!UnitConverter.areCompatible(request.unit(), supply.getUnit())) {
            throw new IllegalArgumentException("Offer unit (" + request.unit() + ") is incompatible with supply unit (" + supply.getUnit() + ")");
        }
        BigDecimal requestedInSupplyUnit = UnitConverter.convert(request.offeredQuantity(), request.unit(), supply.getUnit());
        if (requestedInSupplyUnit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Offered quantity is too small after unit conversion");
        }
        if (requestedInSupplyUnit.compareTo(supply.getUnreservedQuantity()) > 0) {
            throw new IllegalArgumentException("Offered quantity exceeds remaining unreserved supply");
        }
        if (offerRepository.existsByBuyerIdAndSupplyListingIdAndStatusIn(buyer.getId(), supply.getId(), ACTIVE_OFFER_STATUSES)) {
            throw new IllegalStateException("An active offer already exists for this supply listing");
        }

        BuyerRequirement req = null;
        if (request.requirementId() != null) {
            req = requirementRepository.findById(request.requirementId())
                    .orElseThrow(() -> new IllegalArgumentException("Requirement not found"));
            if (!Objects.equals(req.getBuyer().getId(), buyer.getId())) {
                throw new AccessDeniedException("Requirement does not belong to current buyer");
            }
            if (req.getStatus() != RequirementStatus.OPEN
                    && req.getStatus() != RequirementStatus.PARTIALLY_FULFILLED) {
                throw new IllegalStateException("Purchase requirement is no longer open");
            }
            LocalDate today = LocalDate.now(MARKET_ZONE);
            if ((req.getExpiresAt() != null && req.getExpiresAt().isBefore(today))
                    || (req.getRequiredBy() != null && req.getRequiredBy().isBefore(today))) {
                throw new IllegalStateException("Purchase requirement has expired and can no longer receive offers");
            }
        }

        Instant expiresAt = request.expiresAt() != null ? request.expiresAt() : Instant.now().plus(7, ChronoUnit.DAYS);
        if (!expiresAt.isAfter(Instant.now())) {
            throw new IllegalArgumentException("Offer expiry must be in the future");
        }

        BuyerOffer offer = new BuyerOffer();
        offer.setBuyer(buyer);
        offer.setFarmer(supply.getFarmer());
        offer.setSupplyListing(supply);
        offer.setRequirement(req);
        offer.setInitiatedBy("BUYER");
        offer.setOfferedQuantity(request.offeredQuantity());
        offer.setCurrentProposedQuantity(request.offeredQuantity());
        offer.setUnit(request.unit());
        offer.setOriginalAskingPrice(supply.getExpectedPricePerUnit());
        offer.setOfferedPricePerUnit(request.offeredPricePerUnit());
        offer.setCurrentProposedPrice(request.offeredPricePerUnit());
        offer.setCurrency(supply.getCurrency());
        offer.setDeliveryTerms(trimToNull(request.deliveryTerms()));
        offer.setPickupLocation(trimToNull(request.pickupLocation()) != null
                ? trimToNull(request.pickupLocation())
                : supply.getLocation());
        offer.setBuyerMessage(trimToNull(request.message()));
        offer.setStatus(OfferStatus.PENDING);
        offer.setExpiresAt(expiresAt);
        offer.setBuyerAcceptedAt(Instant.now());
        offer = offerRepository.save(offer);

        User buyerUser = userRepository.findById(principal.userId()).orElseThrow();
        recordHistory(offer, buyerUser, "BUYER", OfferEventType.CREATED,
                offer.getOfferedPricePerUnit(), offer.getOfferedQuantity(), offer.getUnit(),
                offer.getDeliveryTerms(), offer.getBuyerMessage());

        notifyUser(supply.getFarmer().getRoleAccount().getUser(), "BUYER_OFFER_RECEIVED",
                "New buyer offer #" + offer.getId() + " for " + supply.getProduct().getName(),
                resolveBuyerName(buyer) + " offered ₹" + offer.getOfferedPricePerUnit() + "/" + offer.getUnit()
                        + " for " + offer.getOfferedQuantity() + " " + offer.getUnit(),
                offer.getId());

        recordAudit(buyerUser, "BUYER_OFFER_CREATED", offer.getId());
        return toDto(offer);
    }

    // -------------------------------------------------------------------------
    // Farmer submits offer against an active Buyer Requirement
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAuthority('supply:read:own')")
    public OfferDto submitFarmerOffer(AuthenticatedPrincipal principal, FarmerSubmitOfferRequest request) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        BuyerRequirement req = requirementRepository.findById(request.requirementId())
                .orElseThrow(() -> new IllegalArgumentException("Buyer requirement not found"));
        if (req.getStatus() != RequirementStatus.OPEN && req.getStatus() != RequirementStatus.PARTIALLY_FULFILLED) {
            throw new IllegalStateException("Requirement is no longer open for offers");
        }
        if ((req.getExpiresAt() != null && req.getExpiresAt().isBefore(today))
                || (req.getRequiredBy() != null && req.getRequiredBy().isBefore(today))) {
            throw new IllegalStateException("Requirement has expired and can no longer receive offers");
        }

        SupplyListing supply = supplyRepository
                .findByIdAndFarmerRoleAccountId(request.supplyListingId(), farmer.getRoleAccount().getId())
                .orElseThrow(() -> new AccessDeniedException("Supply listing is not accessible"));

        ensureOfferableSupply(supply);
        if (!Objects.equals(req.getProduct().getId(), supply.getProduct().getId())) {
            throw new IllegalArgumentException("Selected supply product does not match requirement product");
        }
        if (!UnitConverter.areCompatible(request.unit(), supply.getUnit())) {
            throw new IllegalArgumentException("Offer unit incompatible with supply unit");
        }
        if (!UnitConverter.areCompatible(request.unit(), req.getUnit())) {
            throw new IllegalArgumentException("Offer unit incompatible with requirement unit");
        }
        BigDecimal requestedInSupplyUnit = UnitConverter.convert(request.offeredQuantity(), request.unit(), supply.getUnit());
        if (requestedInSupplyUnit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Proposed offer quantity is too small after unit conversion");
        }
        if (requestedInSupplyUnit.compareTo(supply.getUnreservedQuantity()) > 0) {
            throw new IllegalArgumentException("Proposed offer quantity exceeds remaining unreserved supply");
        }
        if (offerRepository.existsByBuyerIdAndSupplyListingIdAndStatusIn(
                req.getBuyer().getId(), supply.getId(), ACTIVE_OFFER_STATUSES)) {
            throw new IllegalStateException("An active offer/negotiation already exists for this supply listing and buyer");
        }

        Instant expiresAt = request.expiresAt() != null ? request.expiresAt() : Instant.now().plus(7, ChronoUnit.DAYS);
        if (!expiresAt.isAfter(Instant.now())) {
            throw new IllegalArgumentException("Offer expiry must be in the future");
        }

        BuyerOffer offer = new BuyerOffer();
        offer.setBuyer(req.getBuyer());
        offer.setFarmer(farmer);
        offer.setSupplyListing(supply);
        offer.setRequirement(req);
        offer.setInitiatedBy("FARMER");
        offer.setOfferedQuantity(request.offeredQuantity());
        offer.setCurrentProposedQuantity(request.offeredQuantity());
        offer.setUnit(request.unit());
        offer.setOriginalAskingPrice(supply.getExpectedPricePerUnit());
        offer.setOfferedPricePerUnit(request.offeredPricePerUnit());
        offer.setCurrentProposedPrice(request.offeredPricePerUnit());
        offer.setCurrency(supply.getCurrency());
        offer.setDeliveryTerms(trimToNull(request.deliveryTerms()));
        offer.setPickupLocation(supply.getLocation());
        offer.setBuyerMessage(trimToNull(request.message()));
        offer.setStatus(OfferStatus.PENDING);
        offer.setExpiresAt(expiresAt);
        offer.setFarmerAcceptedAt(Instant.now());
        offer = offerRepository.save(offer);

        User farmerUser = userRepository.findById(principal.userId()).orElseThrow();
        recordHistory(offer, farmerUser, "FARMER", OfferEventType.CREATED,
                offer.getOfferedPricePerUnit(), offer.getOfferedQuantity(), offer.getUnit(),
                offer.getDeliveryTerms(), offer.getBuyerMessage());

        notifyUser(req.getBuyer().getRoleAccount().getUser(), "FARMER_OFFER_SUBMITTED",
                "New farmer offer #" + offer.getId() + " for " + req.getProduct().getName(),
                farmerUser.getFullName() + " offered " + offer.getOfferedQuantity() + " " + offer.getUnit()
                        + " @ ₹" + offer.getOfferedPricePerUnit() + "/" + offer.getUnit(),
                offer.getId());

        recordAudit(farmerUser, "FARMER_OFFER_SUBMITTED", offer.getId());
        return toDto(offer);
    }

    // -------------------------------------------------------------------------
    // Counter-Offer, Accept, Reject, Withdraw (Farmer & Buyer)
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAuthority('supply:read:own')")
    public OfferDto farmerCounterOffer(AuthenticatedPrincipal principal, Long offerId, CounterOfferRequest request) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerOffer offer = offerRepository.findByIdAndFarmerIdForUpdate(offerId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // Commented by agent, reason: Acquire pessimistic write lock on offer mutations
        // BuyerOffer offer = offerRepository.findByIdAndFarmerId(offerId, farmer.getId())
        //         .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // End commented by agent
        return applyCounterOffer(offer, userRepository.findById(principal.userId()).orElseThrow(), "FARMER", request);
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public OfferDto buyerCounterOffer(AuthenticatedPrincipal principal, Long offerId, CounterOfferRequest request) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        BuyerOffer offer = offerRepository.findByIdAndBuyerIdForUpdate(offerId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // Commented by agent, reason: Acquire pessimistic write lock on offer mutations
        // BuyerOffer offer = offerRepository.findByIdAndBuyerId(offerId, buyer.getId())
        //         .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // End commented by agent
        return applyCounterOffer(offer, userRepository.findById(principal.userId()).orElseThrow(), "BUYER", request);
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:read:own')")
    public OfferDto farmerAcceptOffer(AuthenticatedPrincipal principal, Long offerId, OfferDecisionRequest request) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerOffer offer = offerRepository.findByIdAndFarmerIdForUpdate(offerId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // Commented by agent, reason: Acquire pessimistic write lock on offer acceptance to prevent concurrent duplicate orders
        // BuyerOffer offer = offerRepository.findByIdAndFarmerId(offerId, farmer.getId())
        //         .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // End commented by agent
        return applyAccept(offer, userRepository.findById(principal.userId()).orElseThrow(), "FARMER", request);
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public OfferDto buyerAcceptOffer(AuthenticatedPrincipal principal, Long offerId, OfferDecisionRequest request) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        BuyerOffer offer = offerRepository.findByIdAndBuyerIdForUpdate(offerId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // Commented by agent, reason: Acquire pessimistic write lock on offer acceptance to prevent concurrent duplicate orders
        // BuyerOffer offer = offerRepository.findByIdAndBuyerId(offerId, buyer.getId())
        //         .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // End commented by agent
        return applyAccept(offer, userRepository.findById(principal.userId()).orElseThrow(), "BUYER", request);
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:read:own')")
    public OfferDto farmerRejectOffer(AuthenticatedPrincipal principal, Long offerId, OfferDecisionRequest request) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerOffer offer = offerRepository.findByIdAndFarmerIdForUpdate(offerId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // Commented by agent, reason: Acquire pessimistic write lock on offer mutations
        // BuyerOffer offer = offerRepository.findByIdAndFarmerId(offerId, farmer.getId())
        //         .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // End commented by agent
        return applyRejectOrWithdraw(offer, userRepository.findById(principal.userId()).orElseThrow(),
                "FARMER", OfferStatus.REJECTED, OfferEventType.REJECTED, request);
    }

    @Transactional
    @PreAuthorize("hasAuthority('supply:read:own')")
    public OfferDto farmerWithdrawOffer(AuthenticatedPrincipal principal, Long offerId, OfferDecisionRequest request) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerOffer offer = offerRepository.findByIdAndFarmerIdForUpdate(offerId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // Commented by agent, reason: Acquire pessimistic write lock on offer mutations
        // BuyerOffer offer = offerRepository.findByIdAndFarmerId(offerId, farmer.getId())
        //         .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // End commented by agent
        if (!"FARMER".equals(offer.getInitiatedBy())) {
            throw new AccessDeniedException("Only the initiating party can withdraw this offer");
        }
        return applyRejectOrWithdraw(offer, userRepository.findById(principal.userId()).orElseThrow(),
                "FARMER", OfferStatus.WITHDRAWN, OfferEventType.WITHDRAWN, request);
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public OfferDto buyerRejectOffer(AuthenticatedPrincipal principal, Long offerId, OfferDecisionRequest request) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        BuyerOffer offer = offerRepository.findByIdAndBuyerIdForUpdate(offerId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // Commented by agent, reason: Acquire pessimistic write lock on offer mutations
        // BuyerOffer offer = offerRepository.findByIdAndBuyerId(offerId, buyer.getId())
        //         .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // End commented by agent
        return applyRejectOrWithdraw(offer, userRepository.findById(principal.userId()).orElseThrow(),
                "BUYER", OfferStatus.REJECTED, OfferEventType.REJECTED, request);
    }

    @Transactional
    @PreAuthorize("hasRole('BUYER')")
    public OfferDto buyerWithdrawOffer(AuthenticatedPrincipal principal, Long offerId, OfferDecisionRequest request) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        BuyerOffer offer = offerRepository.findByIdAndBuyerIdForUpdate(offerId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // Commented by agent, reason: Acquire pessimistic write lock on offer mutations
        // BuyerOffer offer = offerRepository.findByIdAndBuyerId(offerId, buyer.getId())
        //         .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        // End commented by agent
        if (!"BUYER".equals(offer.getInitiatedBy())) {
            throw new AccessDeniedException("Only the initiating party can withdraw this offer");
        }
        return applyRejectOrWithdraw(offer, userRepository.findById(principal.userId()).orElseThrow(),
                "BUYER", OfferStatus.WITHDRAWN, OfferEventType.WITHDRAWN, request);
    }

    // -------------------------------------------------------------------------
    // Queries
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('supply:read:own')")
    public BidsOverviewResponse getFarmerBidsOverview(AuthenticatedPrincipal principal) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        List<BuyerOffer> all = offerRepository.findByFarmerIdWithDetails(farmer.getId());
        List<OfferDto> allDtos = all.stream().map(this::toDto).toList();

        List<OfferDto> received = allDtos.stream().filter(o -> "BUYER".equals(o.initiatedBy())).toList();
        List<OfferDto> sent = allDtos.stream().filter(o -> "FARMER".equals(o.initiatedBy())).toList();
        List<OfferDto> negotiations = allDtos.stream()
                .filter(o -> !o.expired() && (o.status() == OfferStatus.PENDING || o.status() == OfferStatus.COUNTERED))
                .toList();

        int pendingCount = (int) received.stream().filter(o -> o.status() == OfferStatus.PENDING && !o.expired()).count();
        int acceptedCount = (int) allDtos.stream().filter(o -> o.status() == OfferStatus.ACCEPTED || o.status() == OfferStatus.CONVERTED_TO_ORDER).count();
        int rejectedCount = (int) allDtos.stream().filter(o -> o.status() == OfferStatus.REJECTED).count();
        int expiredCount = (int) allDtos.stream().filter(o -> o.expired() || o.status() == OfferStatus.EXPIRED).count();

        List<OfferHistoryEventDto> recentActivity = allDtos.stream()
                .flatMap(o -> o.history().stream())
                .sorted(Comparator.<OfferHistoryEventDto, Instant>comparing(ev -> ev.createdAt()).reversed())
                .limit(10)
                .toList();

        return new BidsOverviewResponse(
                new BidsOverviewSummaryDto(
                        received.size(), pendingCount, acceptedCount, rejectedCount,
                        negotiations.size(), expiredCount, sent.size()),
                received,
                sent,
                negotiations,
                recentActivity
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('supply:read:own')")
    public OfferDto getOfferDetailForFarmer(AuthenticatedPrincipal principal, Long offerId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerOffer offer = offerRepository.findByIdAndFarmerId(offerId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        return toDto(offer);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public List<OfferDto> listBuyerOffers(AuthenticatedPrincipal principal) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        return offerRepository.findByBuyerIdWithDetails(buyer.getId()).stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public OfferDto getBuyerOfferDetail(AuthenticatedPrincipal principal, Long offerId) {
        Buyer buyer = domainIdentityResolver.requireActiveBuyer(principal);
        BuyerOffer offer = offerRepository.findByIdAndBuyerId(offerId, buyer.getId())
                .orElseThrow(() -> new AccessDeniedException("Offer is not accessible"));
        return toDto(offer);
    }

    // -------------------------------------------------------------------------
    // Internal Helpers
    // -------------------------------------------------------------------------

    private OfferDto applyCounterOffer(
            BuyerOffer offer, User actorUser, String actorRole, CounterOfferRequest request
    ) {
        ensureMutableAndNotExpired(offer);
        ensureOfferableSupply(offer.getSupplyListing());
        ensureLinkedRequirementEligible(offer.getRequirement());
        BigDecimal nextQty = request.proposedQuantity() != null
                ? request.proposedQuantity()
                : offer.getCurrentProposedQuantity();

        BigDecimal qtyInSupplyUnit = UnitConverter.convert(nextQty, offer.getUnit(), offer.getSupplyListing().getUnit());
        if (qtyInSupplyUnit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Counter-offer quantity is too small after unit conversion");
        }
        if (qtyInSupplyUnit.compareTo(offer.getSupplyListing().getUnreservedQuantity()) > 0) {
            throw new IllegalArgumentException("Counter-offer quantity exceeds remaining unreserved supply");
        }

        offer.setCurrentProposedPrice(request.proposedPricePerUnit());
        offer.setCurrentProposedQuantity(nextQty);
        if (request.deliveryTerms() != null && !request.deliveryTerms().isBlank()) {
            offer.setDeliveryTerms(request.deliveryTerms().trim());
        }
        offer.setStatus(OfferStatus.COUNTERED);
        // Accepting party becomes the proposer of the new counter terms; counterparty must explicitly accept
        if ("FARMER".equals(actorRole)) {
            offer.setFarmerAcceptedAt(Instant.now());
            offer.setBuyerAcceptedAt(null);
        } else {
            offer.setBuyerAcceptedAt(Instant.now());
            offer.setFarmerAcceptedAt(null);
        }
        offer = offerRepository.save(offer);

        recordHistory(offer, actorUser, actorRole, OfferEventType.COUNTER_OFFER,
                offer.getCurrentProposedPrice(), offer.getCurrentProposedQuantity(), offer.getUnit(),
                offer.getDeliveryTerms(), request.message().trim());

        User counterparty = "FARMER".equals(actorRole)
                ? offer.getBuyer().getRoleAccount().getUser()
                : offer.getFarmer().getRoleAccount().getUser();
        notifyUser(counterparty, "OFFER_COUNTERED",
                "Counter-offer on #" + offer.getId() + " (" + offer.getSupplyListing().getProduct().getName() + ")",
                actorUser.getFullName() + " proposed ₹" + offer.getCurrentProposedPrice() + "/" + offer.getUnit()
                        + " for " + offer.getCurrentProposedQuantity() + " " + offer.getUnit(),
                offer.getId());

        recordAudit(actorUser, actorRole + "_COUNTER_OFFER", offer.getId());
        return toDto(offer);
    }

    private OfferDto applyAccept(
            BuyerOffer offer, User actorUser, String actorRole, OfferDecisionRequest request
    ) {
        ensureMutableAndNotExpired(offer);
        ensureOfferableSupply(offer.getSupplyListing());
        ensureLinkedRequirementEligible(offer.getRequirement());
        BigDecimal quantityInSupplyUnit = UnitConverter.convert(
                offer.getCurrentProposedQuantity(), offer.getUnit(), offer.getSupplyListing().getUnit());
        if (quantityInSupplyUnit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("Offer quantity is too small after unit conversion");
        }
        if (quantityInSupplyUnit.compareTo(offer.getSupplyListing().getUnreservedQuantity()) > 0) {
            throw new IllegalStateException("Offer quantity exceeds remaining unreserved supply");
        }

        Instant now = Instant.now();
        if ("FARMER".equals(actorRole)) {
            if (offer.getFarmerAcceptedAt() != null && offer.getBuyerAcceptedAt() == null) {
                throw new IllegalStateException("Waiting for buyer acceptance of your proposed terms");
            }
            offer.setFarmerAcceptedAt(now);
        } else {
            if (offer.getBuyerAcceptedAt() != null && offer.getFarmerAcceptedAt() == null) {
                throw new IllegalStateException("Waiting for farmer acceptance of your proposed terms");
            }
            offer.setBuyerAcceptedAt(now);
        }

        offer.setStatus(OfferStatus.ACCEPTED);
        offer = offerRepository.save(offer);

        recordHistory(offer, actorUser, actorRole, OfferEventType.ACCEPTED,
                offer.getCurrentProposedPrice(), offer.getCurrentProposedQuantity(), offer.getUnit(),
                offer.getDeliveryTerms(), request != null ? trimToNull(request.note()) : "Accepted terms");

        if (offer.getFarmerAcceptedAt() != null && offer.getBuyerAcceptedAt() != null) {
            Long acceptedOfferId = offer.getId();
            Long actorUserId = actorUser.getId();
            orderCreationService.createConfirmedOrderFromOffer(offer, actorUser);
            offer = offerRepository.findByIdWithOrderCreationDetails(acceptedOfferId).orElseThrow();
            actorUser = userRepository.findById(actorUserId).orElseThrow();
            // Commented by agent, reason: Reload managed offer and actorUser after createConfirmedOrderFromOffer because reserveSupply clears the persistence context
            // orderCreationService.createConfirmedOrderFromOffer(offer, actorUser);
            // offer = offerRepository.save(offer);
            // End commented by agent
        }

        recordAudit(actorUser, actorRole + "_ACCEPTED_OFFER", offer.getId());
        return toDto(offer);
    }

    private OfferDto applyRejectOrWithdraw(
            BuyerOffer offer, User actorUser, String actorRole,
            OfferStatus targetStatus, OfferEventType eventType, OfferDecisionRequest request
    ) {
        ensureMutableAndNotExpired(offer);
        offer.setStatus(targetStatus);
        offer = offerRepository.save(offer);

        String note = request != null ? trimToNull(request.note()) : null;
        recordHistory(offer, actorUser, actorRole, eventType,
                offer.getCurrentProposedPrice(), offer.getCurrentProposedQuantity(), offer.getUnit(),
                offer.getDeliveryTerms(), note);

        User counterparty = "FARMER".equals(actorRole)
                ? offer.getBuyer().getRoleAccount().getUser()
                : offer.getFarmer().getRoleAccount().getUser();
        notifyUser(counterparty, "OFFER_" + targetStatus.name(),
                "Offer #" + offer.getId() + " " + targetStatus.name().toLowerCase(),
                note != null ? note : "Offer #" + offer.getId() + " was " + targetStatus.name().toLowerCase(),
                offer.getId());

        recordAudit(actorUser, actorRole + "_" + targetStatus.name() + "_OFFER", offer.getId());
        return toDto(offer);
    }

    private void ensureMutableAndNotExpired(BuyerOffer offer) {
        if (offer.getStatus() == OfferStatus.CONVERTED_TO_ORDER || offer.getCreatedOrderId() != null) {
            throw new IllegalStateException("Offer has already been converted to an order");
        }
        if (offer.getStatus() == OfferStatus.REJECTED
                || offer.getStatus() == OfferStatus.WITHDRAWN
                || offer.getStatus() == OfferStatus.EXPIRED) {
            throw new IllegalStateException("Offer is already " + offer.getStatus().name().toLowerCase());
        }
        if (offer.getExpiresAt().isBefore(Instant.now())) {
            offer.setStatus(OfferStatus.EXPIRED);
            offerRepository.save(offer);
            throw new IllegalStateException("Offer has expired and cannot be modified or accepted");
        }
    }

    private void ensureLinkedRequirementEligible(BuyerRequirement requirement) {
        if (requirement == null) return;
        if (requirement.getStatus() != RequirementStatus.OPEN
                && requirement.getStatus() != RequirementStatus.PARTIALLY_FULFILLED) {
            throw new IllegalStateException("Linked purchase requirement is no longer open");
        }
        LocalDate today = LocalDate.now(MARKET_ZONE);
        if ((requirement.getExpiresAt() != null && requirement.getExpiresAt().isBefore(today))
                || (requirement.getRequiredBy() != null && requirement.getRequiredBy().isBefore(today))) {
            throw new IllegalStateException("Linked purchase requirement has expired");
        }
    }

    private void ensureOfferableSupply(SupplyListing supply) {
        LocalDate today = LocalDate.now(MARKET_ZONE);
        if ((supply.getStatus() != SupplyStatus.AVAILABLE
                && supply.getStatus() != SupplyStatus.PARTIALLY_ALLOCATED)
                || supply.getVerificationStatus() != SupplyEvidenceStatus.EVIDENCE_ACCEPTED
                || supply.getInspectionStatus() == InspectionStatus.FAILED
                || supply.getUnreservedQuantity().compareTo(BigDecimal.ZERO) <= 0
                || supply.getAvailableFrom() == null
                || supply.getAvailableFrom().isAfter(today)
                || (supply.getAvailableUntil() != null && supply.getAvailableUntil().isBefore(today))
                || !Boolean.TRUE.equals(supply.getProduct().getActive())) {
            throw new IllegalStateException("Supply listing is not currently available for offers");
        }
        if (supply.getFarmer().getRoleAccount().getRoleStatus() != RoleStatus.ACTIVE
                || supply.getFarmer().getRoleAccount().getUser().getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new IllegalStateException("Supplier account is not eligible to receive offers");
        }
    }

    private void recordHistory(
            BuyerOffer offer, User actor, String role, OfferEventType type,
            BigDecimal price, BigDecimal qty, QuantityUnit unit, String terms, String msg
    ) {
        OfferHistory h = new OfferHistory();
        h.setOffer(offer);
        h.setActorUser(actor);
        h.setActorRole(role);
        h.setEventType(type);
        h.setProposedPricePerUnit(price);
        h.setProposedQuantity(qty);
        h.setUnit(unit);
        h.setDeliveryTerms(terms);
        h.setMessage(msg);
        historyRepository.save(h);
    }

    private void notifyUser(User user, String type, String title, String body, Long offerId) {
        Notification n = new Notification();
        n.setUser(user);
        n.setChannel(NotificationChannel.IN_APP);
        n.setNotificationType(type);
        n.setTitle(title);
        n.setBody(body);
        n.setPayloadJson("{\"offerId\":" + offerId + "}");
        n.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(n);
    }

    private void recordAudit(User actor, String action, Long offerId) {
        AuditLog log = new AuditLog();
        log.setActorUser(actor);
        log.setAction(action);
        log.setEntityType("BUYER_OFFER");
        log.setEntityId(offerId);
        auditLogRepository.save(log);
    }

    public OfferDto toDto(BuyerOffer o) {
        boolean expired = o.getStatus() == OfferStatus.EXPIRED
                || (ACTIVE_OFFER_STATUSES.contains(o.getStatus()) && o.getExpiresAt().isBefore(Instant.now()));
        OfferStatus effectiveStatus = expired ? OfferStatus.EXPIRED : o.getStatus();
        List<OfferHistoryEventDto> hist = historyRepository
                .findByOfferIdWithActorOrderByCreatedAtAsc(o.getId())
                .stream()
                .map(h -> new OfferHistoryEventDto(
                        h.getId(),
                        h.getActorRole(),
                        h.getActorUser() != null ? h.getActorUser().getFullName() : "System",
                        h.getEventType(),
                        h.getProposedPricePerUnit(),
                        h.getProposedQuantity(),
                        h.getUnit(),
                        h.getDeliveryTerms(),
                        h.getMessage(),
                        h.getCreatedAt()
                ))
                .toList();

        BigDecimal totalVal = o.getCurrentProposedPrice()
                .multiply(o.getCurrentProposedQuantity())
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal remainingInSupplyUnit = o.getSupplyListing().getUnreservedQuantity().max(BigDecimal.ZERO);
        BigDecimal remainingInOfferUnit = UnitConverter.areCompatible(o.getSupplyListing().getUnit(), o.getUnit())
                ? UnitConverter.convert(remainingInSupplyUnit, o.getSupplyListing().getUnit(), o.getUnit())
                : remainingInSupplyUnit;

        return new OfferDto(
                o.getId(),
                o.getInitiatedBy(),
                o.getBuyer().getId(),
                resolveBuyerName(o.getBuyer()),
                o.getBuyer().getBuyerType(),
                o.getFarmer().getId(),
                o.getFarmer().getRoleAccount().getUser().getFullName(),
                o.getSupplyListing().getId(),
                o.getSupplyListing().getProduct().getName(),
                o.getSupplyListing().getCropVariety(),
                o.getRequirement() != null ? o.getRequirement().getId() : null,
                remainingInOfferUnit,
                // Commented by agent, reason: Express remaining supply quantity in offer unit when units are compatible
                // o.getSupplyListing().getUnreservedQuantity().max(BigDecimal.ZERO),
                // End commented by agent
                o.getUnit(),
                o.getOriginalAskingPrice(),
                o.getOfferedPricePerUnit(),
                o.getOfferedQuantity(),
                o.getCurrentProposedPrice(),
                o.getCurrentProposedQuantity(),
                totalVal,
                o.getCurrency(),
                o.getDeliveryTerms(),
                o.getPickupLocation(),
                o.getBuyerMessage(),
                effectiveStatus,
                expired,
                o.getExpiresAt(),
                o.getFarmerAcceptedAt(),
                o.getBuyerAcceptedAt(),
                o.getCreatedOrderId(),
                o.getCreatedAt(),
                o.getUpdatedAt(),
                hist
        );
    }

    private String resolveBuyerName(Buyer b) {
        return b.getOrganizationName() != null && !b.getOrganizationName().isBlank()
                ? b.getOrganizationName().trim()
                : b.getName();
    }

    private String trimToNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
