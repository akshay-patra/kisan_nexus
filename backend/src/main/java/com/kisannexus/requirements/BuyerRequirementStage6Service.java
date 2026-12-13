package com.kisannexus.requirements;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.Buyer;
import com.kisannexus.buyers.BuyerInquiry;
import com.kisannexus.buyers.BuyerInquiryRepository;
import com.kisannexus.common.enums.*;
import com.kisannexus.farmers.Farmer;
import com.kisannexus.matching.MatchExplanationService;
import com.kisannexus.products.Product;
import com.kisannexus.products.ProductRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyRepository;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BuyerRequirementStage6Service {

    private static final ZoneId MARKET_ZONE = ZoneId.of("Asia/Kolkata");
    private static final List<SupplyStatus> ACTIVE_SUPPLY_STATUSES = List.of(SupplyStatus.AVAILABLE,
            SupplyStatus.PARTIALLY_ALLOCATED);
    private static final List<InquiryStatus> ACCEPTED_RESPONSE_STATUSES = List.of(InquiryStatus.ACCEPTED);

    private final RequirementRepository requirementRepository;
    private final ProductRepository productRepository;
    private final BuyerInquiryRepository inquiryRepository;
    private final SupplyRepository supplyRepository;
    private final AuditLogRepository auditLogRepository;
    private final DomainIdentityResolver identityResolver;
    private final MatchExplanationService matchExplanationService;

    public BuyerRequirementStage6Service(
            RequirementRepository requirementRepository,
            ProductRepository productRepository,
            BuyerInquiryRepository inquiryRepository,
            SupplyRepository supplyRepository,
            AuditLogRepository auditLogRepository,
            DomainIdentityResolver identityResolver,
            MatchExplanationService matchExplanationService) {
        this.requirementRepository = requirementRepository;
        this.productRepository = productRepository;
        this.inquiryRepository = inquiryRepository;
        this.supplyRepository = supplyRepository;
        this.auditLogRepository = auditLogRepository;
        this.identityResolver = identityResolver;
        this.matchExplanationService = matchExplanationService;
    }

    public record RequirementDraftRequest(
            Long productId,
            @DecimalMin("0.001") BigDecimal requestedQuantity,
            QuantityUnit unit,
            @DecimalMin("0.01") BigDecimal targetPricePerUnit,
            @DecimalMin("0.01") BigDecimal targetPriceMinPerUnit,
            @DecimalMin("0.01") BigDecimal targetPriceMaxPerUnit,
            QualityGrade minQuality,
            QualityGrade maxQuality,
            @Size(max = 120) String varietyPreference,
            @Size(max = 1000) String qualitySpecifications,
            @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal moistureMaxPercent,
            @Size(max = 300) String packagingRequirements,
            Boolean qualityInspectionRequired,
            @DecimalMin("0.001") BigDecimal minimumAcceptableQuantity,
            String pricePreference,
            @Size(max = 500) String deliveryLocation,
            @Size(max = 1000) String deliveryAddress,
            LocalDate deliveryFrom,
            LocalDate requiredBy,
            String deliveryOrPickupMode,
            @Size(max = 1000) String deliveryInstructions,
            @Size(max = 100) String deliveryWindow,
            @Size(max = 4000) String buyerNotes,
            LocalDate expiresAt) {
    }

    public enum RequirementAction {
        PAUSE,
        REOPEN,
        CLOSE,
        CANCEL
    }

    public record StatusUpdateRequest(RequirementAction action) {
    }

    public record ProductOptionDto(
            Long id,
            String name,
            String category,
            String variety,
            QuantityUnit baseUnit,
            QualityGrade defaultGrade) {
    }

    public record RequirementListItemDto(
            Long id,
            Long productId,
            String cropCategory,
            String cropName,
            String variety,
            BigDecimal requestedQuantity,
            QuantityUnit unit,
            QualityGrade minQuality,
            QualityGrade maxQuality,
            BigDecimal targetPricePerUnit,
            BigDecimal targetPriceMinPerUnit,
            BigDecimal targetPriceMaxPerUnit,
            String currency,
            String deliveryLocation,
            LocalDate deliveryFrom,
            LocalDate requiredBy,
            LocalDate expiresAt,
            long responsesReceived,
            RequirementStatus status,
            Instant createdAt) {
    }

    public record RequirementDetailsDto(
            RequirementListItemDto overview,
            BigDecimal minimumAcceptableQuantity,
            String pricePreference,
            String qualitySpecifications,
            BigDecimal moistureMaxPercent,
            String packagingRequirements,
            Boolean qualityInspectionRequired,
            String deliveryAddress,
            String deliveryOrPickupMode,
            String deliveryInstructions,
            String deliveryWindow,
            String buyerNotes,
            List<RequirementHistoryEventDto> timeline) {
    }

    public record RequirementHistoryEventDto(
            String action,
            String actorName,
            String metadata,
            Instant occurredAt) {
    }

    public record PageResult<T>(
            List<T> items,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }

    public record RequirementPerformanceRowDto(
            Long requirementId,
            String cropName,
            RequirementStatus status,
            LocalDate requiredBy,
            long responsesReceived,
            long suitableMatches) {
    }

    public record RequirementPerformanceDto(
            long totalRequirements,
            long activeRequirements,
            long responsesReceived,
            long requirementsWithSuitableMatches,
            long unmatchedRequirements,
            long closedOrExpiredRequirements,
            List<RequirementPerformanceRowDto> requirements) {
    }

    public record MatchFactorDto(
            String factor,
            double weight,
            double score,
            String status,
            String explanation) {
    }

    public record RequirementMatchDto(
            Long supplyListingId,
            String supplierName,
            String supplierType,
            String cropName,
            String variety,
            BigDecimal availableQuantity,
            QuantityUnit unit,
            BigDecimal listedPricePerUnit,
            String currency,
            QualityGrade quality,
            String approximateLocation,
            LocalDate availableFrom,
            LocalDate availableUntil,
            VerificationStatus supplierVerification,
            SupplyEvidenceStatus evidenceStatus,
            InspectionStatus inspectionStatus,
            BigDecimal matchedQuantity,
            QuantityUnit matchedUnit,
            BigDecimal ruleBasedFitScore,
            MatchTier tier,
            String summary,
            List<MatchFactorDto> reasons,
            String logisticsNote) {
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('requirement:read:own')")
    public List<ProductOptionDto> productCatalog(AuthenticatedPrincipal principal) {
        identityResolver.requireActiveBuyer(principal);
        return productRepository.findByActiveTrueOrderByCategoryAscNameAsc().stream()
                .map(product -> new ProductOptionDto(
                        product.getId(),
                        product.getName(),
                        product.getCategory(),
                        product.getVariety(),
                        product.getBaseUnit(),
                        product.getDefaultGrade()))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAuthority('requirement:create')")
    public RequirementDetailsDto createDraft(
            AuthenticatedPrincipal principal,
            RequirementDraftRequest request) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        BuyerRequirement requirement = new BuyerRequirement();
        requirement.setBuyer(buyer);
        applyRequest(requirement, request);
        requirement.setStatus(RequirementStatus.DRAFT);
        requirement = requirementRepository.save(requirement);
        recordAudit(buyer, requirement, "BUYER_REQUIREMENT_CREATED", "\"status\":\"DRAFT\"");
        return detail(buyer, requirement);
    }

    @Transactional
    @PreAuthorize("hasAuthority('requirement:update:own')")
    public RequirementDetailsDto updateStage6(
            AuthenticatedPrincipal principal,
            Long requirementId,
            RequirementDraftRequest request) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        BuyerRequirement requirement = findOwnedRequirement(requirementId, principal);
        RequirementStatus status = effectiveStatus(requirement);
        if (status != RequirementStatus.DRAFT
                && status != RequirementStatus.OPEN
                && status != RequirementStatus.PAUSED) {
            throw new IllegalStateException("This requirement cannot be edited in its current status");
        }
        ensureNoAcceptedResponse(buyer, requirement);
        applyRequest(requirement, request);
        requirement = requirementRepository.save(requirement);
        recordAudit(buyer, requirement, "BUYER_REQUIREMENT_UPDATED",
                "\"status\":\"" + requirement.getStatus().name() + "\"");
        return detail(buyer, requirement);
    }

    @Transactional
    @PreAuthorize("hasAuthority('requirement:update:own')")
    public RequirementDetailsDto publish(
            AuthenticatedPrincipal principal,
            Long requirementId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        BuyerRequirement requirement = findOwnedRequirement(requirementId, principal);
        if (requirement.getStatus() != RequirementStatus.DRAFT) {
            throw new IllegalStateException("Only a draft requirement can be published");
        }
        validateForPublish(requirement);
        requirement.setStatus(RequirementStatus.OPEN);
        requirement = requirementRepository.save(requirement);
        recordAudit(buyer, requirement, "BUYER_REQUIREMENT_PUBLISHED", "\"status\":\"OPEN\"");
        return detail(buyer, requirement);
    }

    @Transactional
    @PreAuthorize("hasAuthority('requirement:update:own')")
    public RequirementDetailsDto updateStatus(
            AuthenticatedPrincipal principal,
            Long requirementId,
            StatusUpdateRequest request) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        BuyerRequirement requirement = findOwnedRequirement(requirementId, principal);
        if (request == null || request.action() == null) {
            throw new IllegalArgumentException("A requirement action is required");
        }
        RequirementStatus oldStatus = effectiveStatus(requirement);
        RequirementStatus nextStatus = switch (request.action()) {
            case PAUSE -> {
                if (!isActive(oldStatus)) {
                    throw new IllegalStateException("Only an active requirement can be paused");
                }
                yield RequirementStatus.PAUSED;
            }
            case REOPEN -> {
                if (oldStatus != RequirementStatus.PAUSED && oldStatus != RequirementStatus.CLOSED) {
                    throw new IllegalStateException("Only a paused or closed requirement can be reopened");
                }
                validateForPublish(requirement);
                yield RequirementStatus.OPEN;
            }
            case CLOSE -> {
                if (oldStatus != RequirementStatus.DRAFT
                        && oldStatus != RequirementStatus.PAUSED
                        && !isActive(oldStatus)) {
                    throw new IllegalStateException("This requirement cannot be closed in its current status");
                }
                yield RequirementStatus.CLOSED;
            }
            case CANCEL -> {
                if (oldStatus != RequirementStatus.DRAFT
                        && oldStatus != RequirementStatus.OPEN
                        && oldStatus != RequirementStatus.MATCHED
                        && oldStatus != RequirementStatus.PARTIALLY_FULFILLED
                        && oldStatus != RequirementStatus.PAUSED) {
                    throw new IllegalStateException("This requirement cannot be cancelled in its current status");
                }
                ensureNoAcceptedResponse(buyer, requirement);
                yield RequirementStatus.CANCELLED;
            }
        };
        requirement.setStatus(nextStatus);
        requirement = requirementRepository.save(requirement);
        recordAudit(
                buyer,
                requirement,
                "BUYER_REQUIREMENT_STATUS_CHANGED",
                "\"from\":\"" + oldStatus.name() + "\",\"to\":\"" + nextStatus.name() + "\"");
        return detail(buyer, requirement);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('requirement:read:own')")
    public PageResult<RequirementListItemDto> search(
            AuthenticatedPrincipal principal,
            String query,
            String statusFilter,
            String sort,
            int page,
            int size) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        if (page < 0 || size < 1) {
            throw new IllegalArgumentException("Page must be zero or greater and size must be positive");
        }
        int pageSize = Math.min(size, 50);
        Map<Long, Long> responseCounts = responseCounts(buyer);
        String normalizedQuery = normalize(query);
        String normalizedStatus = normalize(statusFilter);
        List<RequirementListItemDto> filtered = requirementRepository
                .findByBuyerRoleAccountId(principal.roleAccountId())
                .stream()
                .map(requirement -> toListItem(
                        requirement,
                        responseCounts.getOrDefault(requirement.getId(), 0L)))
                .filter(item -> matchesStatusFilter(item, normalizedStatus))
                .filter(item -> matchesQuery(item, normalizedQuery))
                .sorted(comparatorFor(sort))
                .toList();
        long start = (long) page * pageSize;
        List<RequirementListItemDto> items = start >= filtered.size()
                ? List.of()
                : filtered.subList((int) start, Math.min(filtered.size(), (int) start + pageSize));
        int totalPages = (int) Math.ceil((double) filtered.size() / pageSize);
        return new PageResult<>(items, page, pageSize, filtered.size(), totalPages);
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('requirement:read:own')")
    public RequirementDetailsDto getDetails(
            AuthenticatedPrincipal principal,
            Long requirementId) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        return detail(buyer, findOwnedRequirement(requirementId, principal));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('requirement:read:own')")
    public List<RequirementMatchDto> findMatches(
            AuthenticatedPrincipal principal,
            Long requirementId) {
        identityResolver.requireActiveBuyer(principal);
        BuyerRequirement requirement = findOwnedRequirement(requirementId, principal);
        if (!isActive(effectiveStatus(requirement)) || requirement.getProduct() == null) {
            return List.of();
        }
        return evaluateMatches(requirement, currentSupplyFor(requirement));
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('requirement:read:own')")
    public RequirementPerformanceDto performance(AuthenticatedPrincipal principal) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        List<BuyerRequirement> requirements = requirementRepository
                .findByBuyerRoleAccountId(principal.roleAccountId());
        Map<Long, Long> responseCounts = responseCounts(buyer);
        Map<Long, List<SupplyListing>> suppliesByProduct = new HashMap<>();
        for (BuyerRequirement requirement : requirements) {
            if (isActive(effectiveStatus(requirement)) && requirement.getProduct() != null) {
                suppliesByProduct.computeIfAbsent(
                        requirement.getProduct().getId(),
                        productId -> supplyRepository.findMarketplaceListingsByProductId(
                                productId,
                                ACTIVE_SUPPLY_STATUSES,
                                LocalDate.now(MARKET_ZONE),
                                RoleStatus.ACTIVE,
                                IdentityStatus.ACTIVE));
            }
        }

        List<RequirementPerformanceRowDto> rows = new ArrayList<>();
        long activeCount = 0;
        long receivedCount = 0;
        long matchedCount = 0;
        long closedOrExpiredCount = 0;
        for (BuyerRequirement requirement : requirements) {
            RequirementStatus status = effectiveStatus(requirement);
            long responses = responseCounts.getOrDefault(requirement.getId(), 0L);
            receivedCount += responses;
            long suitableMatches = 0;
            if (isActive(status)) {
                activeCount++;
                if (requirement.getProduct() != null) {
                    suitableMatches = countSuitableMatches(
                            requirement,
                            suppliesByProduct.getOrDefault(requirement.getProduct().getId(), List.of()));
                }
                if (suitableMatches > 0) {
                    matchedCount++;
                }
            }
            if (status == RequirementStatus.CLOSED
                    || status == RequirementStatus.CANCELLED
                    || status == RequirementStatus.FULFILLED
                    || status == RequirementStatus.EXPIRED) {
                closedOrExpiredCount++;
            }
            rows.add(new RequirementPerformanceRowDto(
                    requirement.getId(),
                    requirement.getProduct() != null ? requirement.getProduct().getName() : null,
                    status,
                    requirement.getRequiredBy(),
                    responses,
                    suitableMatches));
        }

        rows.sort(Comparator.comparing((RequirementPerformanceRowDto r) -> r.requirementId()).reversed());
        return new RequirementPerformanceDto(
                requirements.size(),
                activeCount,
                receivedCount,
                matchedCount,
                activeCount - matchedCount,
                closedOrExpiredCount,
                rows);
    }

    private RequirementDetailsDto detail(Buyer buyer, BuyerRequirement requirement) {
        long responses = inquiryRepository
                .findByBuyerIdAndRequirementIdWithDetails(buyer.getId(), requirement.getId())
                .stream()
                .filter(inquiry -> inquiry.getStatus() != InquiryStatus.WITHDRAWN)
                .count();
        return new RequirementDetailsDto(
                toListItem(requirement, responses),
                requirement.getMinimumAcceptableQuantity(),
                requirement.getPricePreference(),
                requirement.getQualitySpecifications(),
                requirement.getMoistureMaxPercent(),
                requirement.getPackagingRequirements(),
                requirement.getQualityInspectionRequired(),
                requirement.getDeliveryAddress(),
                requirement.getDeliveryOrPickupMode(),
                requirement.getDeliveryInstructions(),
                requirement.getDeliveryWindow(),
                requirement.getBuyerNotes(),
                history(buyer, requirement));
    }

    private List<RequirementHistoryEventDto> history(Buyer buyer, BuyerRequirement requirement) {
        List<AuditLog> entries = auditLogRepository.findByEntityTypeAndEntityIdOrderByOccurredAtDesc(
                "BUYER_REQUIREMENT",
                requirement.getId());
        List<RequirementHistoryEventDto> events = entries.stream()
                .map(entry -> new RequirementHistoryEventDto(
                        entry.getAction(),
                        entry.getActorUser() != null ? entry.getActorUser().getFullName() : "System",
                        entry.getMetadataJson(),
                        entry.getOccurredAt()))
                .sorted(Comparator.comparing((RequirementHistoryEventDto e) -> e.occurredAt()))
                .collect(Collectors.toCollection(ArrayList::new));
        if (entries.stream().noneMatch(entry -> "BUYER_REQUIREMENT_CREATED".equals(entry.getAction()))) {
            events.add(0, new RequirementHistoryEventDto(
                    "BUYER_REQUIREMENT_CREATED",
                    buyer.getOrganizationName() != null ? buyer.getOrganizationName() : buyer.getName(),
                    "\"status\":\"" + requirement.getStatus().name() + "\"",
                    requirement.getCreatedAt()));
        }
        return List.copyOf(events);
    }

    private void applyRequest(BuyerRequirement requirement, RequirementDraftRequest request) {
        if (request.productId() == null) {
            requirement.setProduct(null);
        } else {
            Product product = productRepository.findById(request.productId())
                    .filter(candidate -> Boolean.TRUE.equals(candidate.getActive()))
                    .orElseThrow(() -> new IllegalArgumentException("An active crop product must be selected"));
            requirement.setProduct(product);
        }
        requirement.setRequestedQuantity(request.requestedQuantity());
        requirement.setUnit(request.unit());
        requirement.setTargetPricePerUnit(request.targetPricePerUnit());
        requirement.setTargetPriceMinPerUnit(request.targetPriceMinPerUnit());
        requirement.setTargetPriceMaxPerUnit(request.targetPriceMaxPerUnit());
        requirement.setMinQuality(request.minQuality());
        requirement.setMaxQuality(request.maxQuality());
        requirement.setVarietyPreference(clean(request.varietyPreference()));
        requirement.setQualitySpecifications(clean(request.qualitySpecifications()));
        requirement.setMoistureMaxPercent(request.moistureMaxPercent());
        requirement.setPackagingRequirements(clean(request.packagingRequirements()));
        requirement.setQualityInspectionRequired(Boolean.TRUE.equals(request.qualityInspectionRequired()));
        requirement.setMinimumAcceptableQuantity(request.minimumAcceptableQuantity());
        requirement.setPricePreference(normalizeChoice(request.pricePreference()));
        requirement.setDeliveryLocation(clean(request.deliveryLocation()));
        requirement.setDeliveryAddress(clean(request.deliveryAddress()));
        requirement.setDeliveryFrom(request.deliveryFrom());
        requirement.setRequiredBy(request.requiredBy());
        requirement.setDeliveryOrPickupMode(normalizeChoice(request.deliveryOrPickupMode()));
        requirement.setDeliveryInstructions(clean(request.deliveryInstructions()));
        requirement.setDeliveryWindow(clean(request.deliveryWindow()));
        requirement.setBuyerNotes(clean(request.buyerNotes()));
        requirement.setExpiresAt(request.expiresAt());
        requirement.setCurrency("INR");
        validateOptionalFields(requirement);
    }

    private void validateOptionalFields(BuyerRequirement requirement) {
        BigDecimal minPrice = requirement.getTargetPriceMinPerUnit();
        BigDecimal maxPrice = requirement.getTargetPriceMaxPerUnit();
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("Minimum price cannot be greater than maximum price");
        }
        if (requirement.getMinimumAcceptableQuantity() != null
                && requirement.getRequestedQuantity() != null
                && requirement.getMinimumAcceptableQuantity().compareTo(requirement.getRequestedQuantity()) > 0) {
            throw new IllegalArgumentException("Minimum acceptable quantity cannot exceed required quantity");
        }
        if (requirement.getPricePreference() != null
                && !Set.of("FIXED", "NEGOTIABLE").contains(requirement.getPricePreference())) {
            throw new IllegalArgumentException("Price preference must be FIXED or NEGOTIABLE");
        }
        if (requirement.getDeliveryOrPickupMode() != null
                && !Set.of("PICKUP", "DELIVERY", "FLEXIBLE").contains(requirement.getDeliveryOrPickupMode())) {
            throw new IllegalArgumentException("Delivery preference must be PICKUP, DELIVERY, or FLEXIBLE");
        }
        if (requirement.getDeliveryFrom() != null
                && requirement.getRequiredBy() != null
                && requirement.getDeliveryFrom().isAfter(requirement.getRequiredBy())) {
            throw new IllegalArgumentException("Delivery start date cannot be after the required delivery date");
        }
    }

    private void validateForPublish(BuyerRequirement requirement) {
        validateOptionalFields(requirement);
        LocalDate today = LocalDate.now(MARKET_ZONE);
        if (requirement.getProduct() == null) {
            throw new IllegalArgumentException("Select a crop before publishing");
        }
        if (requirement.getRequestedQuantity() == null
                || requirement.getRequestedQuantity().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Required quantity must be greater than zero");
        }
        if (requirement.getUnit() == null) {
            throw new IllegalArgumentException("Select a measurement unit before publishing");
        }
        if (requirement.getMinQuality() == null) {
            throw new IllegalArgumentException("Select a minimum quality grade before publishing");
        }
        if (requirement.getMaxQuality() != null
                && gradeRank(requirement.getMinQuality()) > gradeRank(requirement.getMaxQuality())) {
            throw new IllegalArgumentException("Maximum quality grade cannot be below the minimum grade");
        }
        if (requirement.getDeliveryLocation() == null) {
            throw new IllegalArgumentException("Enter a delivery district or region before publishing");
        }
        if (requirement.getRequiredBy() == null || requirement.getRequiredBy().isBefore(today)) {
            throw new IllegalArgumentException("Required delivery date must be today or later");
        }
        if (requirement.getExpiresAt() != null && requirement.getExpiresAt().isBefore(today)) {
            throw new IllegalArgumentException("Requirement expiry date must be today or later");
        }
    }

    private List<RequirementMatchDto> evaluateMatches(
            BuyerRequirement requirement,
            List<SupplyListing> listings) {
        return listings.stream()
                .map(listing -> Map.entry(
                        listing,
                        matchExplanationService.evaluate(listing, requirement, LocalDate.now(MARKET_ZONE))))
                .filter(entry -> entry.getValue().tier() != MatchTier.NOT_SUITABLE)
                .map(entry -> toMatchDto(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing((RequirementMatchDto m) -> m.ruleBasedFitScore()).reversed())
                .toList();
    }

    private long countSuitableMatches(BuyerRequirement requirement, List<SupplyListing> listings) {
        if (requirement.getProduct() == null || requirement.getRequestedQuantity() == null
                || requirement.getUnit() == null || requirement.getMinQuality() == null
                || requirement.getRequiredBy() == null) {
            return 0;
        }
        return listings.stream()
                .map(listing -> matchExplanationService.evaluate(listing, requirement, LocalDate.now(MARKET_ZONE)))
                .filter(evaluation -> evaluation.tier() != MatchTier.NOT_SUITABLE)
                .count();
    }

    private RequirementMatchDto toMatchDto(
            SupplyListing listing,
            MatchExplanationService.EvaluatedMatch evaluation) {
        Farmer farmer = listing.getFarmer();
        String district = clean(farmer.getDistrict());
        String state = clean(farmer.getState());
        String approximateLocation = district != null && state != null
                ? district + ", " + state
                : district != null ? district : state;
        List<MatchFactorDto> factors = evaluation.factors().stream()
                .map(factor -> new MatchFactorDto(
                        factor.factor(),
                        factor.weight(),
                        factor.earnedScore(),
                        factor.status(),
                        "LOCATION".equals(factor.factor())
                                ? "Regional alignment only; no route distance or delivery feasibility is evaluated."
                                : factor.detail()))
                .toList();
        return new RequirementMatchDto(
                listing.getId(),
                farmer.getRoleAccount().getUser().getFullName(),
                "FARMER",
                listing.getProduct().getName(),
                clean(listing.getCropVariety()) != null
                        ? clean(listing.getCropVariety())
                        : listing.getProduct().getVariety(),
                listing.getUnreservedQuantity(),
                listing.getUnit(),
                listing.getExpectedPricePerUnit(),
                listing.getCurrency(),
                listing.getQuality(),
                approximateLocation,
                listing.getAvailableFrom(),
                listing.getAvailableUntil(),
                farmer.getVerificationStatus(),
                listing.getVerificationStatus(),
                listing.getInspectionStatus(),
                evaluation.matchedQuantity(),
                evaluation.matchedUnit(),
                evaluation.score(),
                evaluation.tier(),
                evaluation.summary(),
                factors,
                "Approximate regional alignment only; logistics and delivery feasibility are not assessed.");
    }

    private List<SupplyListing> currentSupplyFor(BuyerRequirement requirement) {
        return supplyRepository.findMarketplaceListingsByProductId(
                requirement.getProduct().getId(),
                ACTIVE_SUPPLY_STATUSES,
                LocalDate.now(MARKET_ZONE),
                RoleStatus.ACTIVE,
                IdentityStatus.ACTIVE);
    }

    private Map<Long, Long> responseCounts(Buyer buyer) {
        Map<Long, Long> counts = new HashMap<>();
        for (BuyerInquiry inquiry : inquiryRepository.findByBuyerIdWithDetails(buyer.getId())) {
            if (inquiry.getRequirement() != null && inquiry.getStatus() != InquiryStatus.WITHDRAWN) {
                Long requirementId = inquiry.getRequirement().getId();
                Long currentCount = counts.get(requirementId);
                counts.put(requirementId, currentCount == null ? 1L : currentCount + 1L);
            }
        }
        return counts;
    }

    private RequirementListItemDto toListItem(BuyerRequirement requirement, long responses) {
        Product product = requirement.getProduct();
        return new RequirementListItemDto(
                requirement.getId(),
                product != null ? product.getId() : null,
                product != null ? product.getCategory() : null,
                product != null ? product.getName() : null,
                requirement.getVarietyPreference(),
                requirement.getRequestedQuantity(),
                requirement.getUnit(),
                requirement.getMinQuality(),
                requirement.getMaxQuality(),
                requirement.getTargetPricePerUnit(),
                requirement.getTargetPriceMinPerUnit(),
                requirement.getTargetPriceMaxPerUnit(),
                requirement.getCurrency(),
                requirement.getDeliveryLocation(),
                requirement.getDeliveryFrom(),
                requirement.getRequiredBy(),
                requirement.getExpiresAt(),
                responses,
                effectiveStatus(requirement),
                requirement.getCreatedAt());
    }

    private BuyerRequirement findOwnedRequirement(Long requirementId, AuthenticatedPrincipal principal) {
        return requirementRepository.findByIdAndBuyerRoleAccountId(requirementId, principal.roleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Buyer requirement is not accessible"));
    }

    private void ensureNoAcceptedResponse(Buyer buyer, BuyerRequirement requirement) {
        if (inquiryRepository.existsByBuyerIdAndRequirementIdAndStatusIn(
                buyer.getId(),
                requirement.getId(),
                ACCEPTED_RESPONSE_STATUSES)) {
            throw new IllegalStateException("This requirement cannot be changed after a supplier response is accepted");
        }
    }

    private void recordAudit(Buyer buyer, BuyerRequirement requirement, String action, String metadata) {
        AuditLog audit = new AuditLog();
        audit.setActorUser(buyer.getRoleAccount().getUser());
        audit.setAction(action);
        audit.setEntityType("BUYER_REQUIREMENT");
        audit.setEntityId(requirement.getId());
        audit.setMetadataJson("{" + metadata + "}");
        auditLogRepository.save(audit);
    }

    private RequirementStatus effectiveStatus(BuyerRequirement requirement) {
        RequirementStatus status = requirement.getStatus();
        if ((status == RequirementStatus.OPEN
                || status == RequirementStatus.MATCHED
                || status == RequirementStatus.PARTIALLY_FULFILLED
                || status == RequirementStatus.PAUSED)
                && requirement.getExpiresAt() != null
                && requirement.getExpiresAt().isBefore(LocalDate.now(MARKET_ZONE))) {
            return RequirementStatus.EXPIRED;
        }
        return status;
    }

    private boolean isActive(RequirementStatus status) {
        return status == RequirementStatus.OPEN
                || status == RequirementStatus.MATCHED
                || status == RequirementStatus.PARTIALLY_FULFILLED;
    }

    private boolean matchesStatusFilter(RequirementListItemDto item, String filter) {
        if (filter.isEmpty() || "ALL".equals(filter)) {
            return true;
        }
        return switch (filter) {
            case "ACTIVE" -> isActive(item.status());
            case "DRAFT" -> item.status() == RequirementStatus.DRAFT;
            case "RESPONSES" -> item.responsesReceived() > 0;
            case "EXPIRED" -> item.status() == RequirementStatus.EXPIRED;
            case "CLOSED" -> item.status() == RequirementStatus.CLOSED
                    || item.status() == RequirementStatus.CANCELLED
                    || item.status() == RequirementStatus.FULFILLED;
            case "PAUSED" -> item.status() == RequirementStatus.PAUSED;
            default -> item.status().name().equals(filter);
        };
    }

    private boolean matchesQuery(RequirementListItemDto item, String query) {
        if (query.isEmpty()) {
            return true;
        }
        return (item.id() != null && item.id().toString().contains(query))
                || contains(item.cropName(), query)
                || contains(item.cropCategory(), query)
                || contains(item.variety(), query)
                || contains(item.deliveryLocation(), query);
    }

    private Comparator<RequirementListItemDto> comparatorFor(String sort) {
        String value = normalize(sort);
        return switch (value.isEmpty() ? "NEWEST" : value) {
            // Commented by agent, reason: Replace unbound method references with lambdas to
            // satisfy null type safety checks
            // case "OLDEST" -> Comparator.comparing(
            // RequirementListItemDto::createdAt,
            // Comparator.nullsLast(Comparator.naturalOrder())
            // );
            // case "DELIVERY_SOON" -> Comparator.comparing(
            // RequirementListItemDto::requiredBy,
            // Comparator.nullsLast(Comparator.naturalOrder())
            // );
            // case "QUANTITY_HIGH" -> Comparator.comparing(
            // RequirementListItemDto::requestedQuantity,
            // Comparator.nullsLast(Comparator.reverseOrder())
            // );
            // case "NEWEST" -> Comparator.comparing(
            // RequirementListItemDto::createdAt,
            // Comparator.nullsLast(Comparator.reverseOrder())
            // );
            // End commented by agent
            case "OLDEST" -> Comparator.comparing(
                    (RequirementListItemDto item) -> item.createdAt(),
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "DELIVERY_SOON" -> Comparator.comparing(
                    (RequirementListItemDto item) -> item.requiredBy(),
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "QUANTITY_HIGH" -> Comparator.comparing(
                    (RequirementListItemDto item) -> item.requestedQuantity(),
                    Comparator.nullsLast(Comparator.reverseOrder()));
            case "NEWEST" -> Comparator.comparing(
                    (RequirementListItemDto item) -> item.createdAt(),
                    Comparator.nullsLast(Comparator.reverseOrder()));
            default -> throw new IllegalArgumentException("Unsupported requirement sort order");
        };
    }

    private int gradeRank(QualityGrade grade) {
        return switch (grade) {
            case A -> 3;
            case B -> 2;
            case C -> 1;
        };
    }

    private String normalizeChoice(String value) {
        String cleaned = clean(value);
        return cleaned == null ? null : cleaned.toUpperCase(Locale.ROOT);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private boolean contains(String value, String query) {
        return value != null && value.toUpperCase(Locale.ROOT).contains(query);
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
