package com.kisannexus.farmers;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.*;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.farmers.dto.FarmerStage6Dtos.*;
import com.kisannexus.matching.Match;
import com.kisannexus.matching.MatchExplanationService;
import com.kisannexus.matching.MatchRepository;
import com.kisannexus.matching.SupplyMatchingService;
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
import java.util.*;

@Service
public class FarmerMarketplaceService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final EnumSet<InquiryStatus> ACTIVE_INQUIRY_STATUSES = EnumSet.of(
            InquiryStatus.SENT,
            InquiryStatus.VIEWED,
            InquiryStatus.RESPONDED,
            InquiryStatus.ACCEPTED
    );

    private final DomainIdentityResolver domainIdentityResolver;
    private final BuyerRepository buyerRepository;
    private final BuyerCropPreferenceRepository cropPrefRepository;
    private final RequirementRepository requirementRepository;
    private final SupplyRepository supplyRepository;
    private final FarmerCropRepository farmerCropRepository;
    private final MatchRepository matchRepository;
    private final BuyerInquiryRepository inquiryRepository;
    private final InquiryMessageRepository messageRepository;
    private final BuyerConnectionRepository connectionRepository;
    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final AuditLogRepository auditLogRepository;
    private final SupplyMatchingService matchingService;
    private final MatchExplanationService explanationService;

    public FarmerMarketplaceService(
            DomainIdentityResolver domainIdentityResolver,
            BuyerRepository buyerRepository,
            BuyerCropPreferenceRepository cropPrefRepository,
            RequirementRepository requirementRepository,
            SupplyRepository supplyRepository,
            FarmerCropRepository farmerCropRepository,
            MatchRepository matchRepository,
            BuyerInquiryRepository inquiryRepository,
            InquiryMessageRepository messageRepository,
            BuyerConnectionRepository connectionRepository,
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            AuditLogRepository auditLogRepository,
            SupplyMatchingService matchingService,
            MatchExplanationService explanationService
    ) {
        this.domainIdentityResolver = domainIdentityResolver;
        this.buyerRepository = buyerRepository;
        this.cropPrefRepository = cropPrefRepository;
        this.requirementRepository = requirementRepository;
        this.supplyRepository = supplyRepository;
        this.farmerCropRepository = farmerCropRepository;
        this.matchRepository = matchRepository;
        this.inquiryRepository = inquiryRepository;
        this.messageRepository = messageRepository;
        this.connectionRepository = connectionRepository;
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.auditLogRepository = auditLogRepository;
        this.matchingService = matchingService;
        this.explanationService = explanationService;
    }

    // -------------------------------------------------------------------------
    // Discover Buyers & Buyer Profile Detail
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public DiscoverBuyersResponse discoverBuyers(
            AuthenticatedPrincipal principal,
            String q,
            BuyerType buyerCategory,
            String crop,
            String variety,
            String location,
            boolean verifiedOnly,
            String sort,
            int page,
            int size
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        LocalDate today = LocalDate.now(IST);

        List<Buyer> allBuyers = buyerRepository.findDiscoverableBuyers(RoleStatus.ACTIVE, IdentityStatus.ACTIVE);
        List<Long> buyerIds = allBuyers.stream().map(b -> b.getId()).toList();

        Map<Long, List<BuyerCropPreference>> prefsByBuyer = new HashMap<>();
        if (!buyerIds.isEmpty()) {
            for (BuyerCropPreference pref : cropPrefRepository.findByBuyerIdIn(buyerIds)) {
                prefsByBuyer.computeIfAbsent(pref.getBuyer().getId(), k -> new ArrayList<>()).add(pref);
            }
        }

        Map<Long, List<BuyerRequirement>> openReqsByBuyer = new HashMap<>();
        for (BuyerRequirement req : requirementRepository.findAllWithProductAndBuyer()) {
            if (matchingService.isRequirementEligible(req, today)) {
                openReqsByBuyer.computeIfAbsent(req.getBuyer().getId(), k -> new ArrayList<>()).add(req);
            }
        }

        Map<Long, BuyerConnection> connByBuyer = mapConnectionByBuyer(farmer.getId());

        List<PublicBuyerCardDto> cards = new ArrayList<>();
        int verifiedCount = 0;
        int connectedCount = 0;
        Set<String> categories = new TreeSet<>();

        for (Buyer b : allBuyers) {
            if (b.getVerificationStatus() == VerificationStatus.VERIFIED) verifiedCount++;
            BuyerConnection conn = connByBuyer.get(b.getId());
            String connStatus = conn != null ? conn.getStatus().name() : "NONE";
            if (conn != null && conn.getStatus() == ConnectionStatus.ACCEPTED) connectedCount++;
            if (b.getBuyerType() != null) categories.add(b.getBuyerType().name());

            List<BuyerCropPreference> prefs = prefsByBuyer.getOrDefault(b.getId(), List.of());
            List<BuyerRequirement> activeReqs = openReqsByBuyer.getOrDefault(b.getId(), List.of());

            LinkedHashSet<String> requiredCrops = new LinkedHashSet<>();
            for (BuyerCropPreference p : prefs) requiredCrops.add(p.getCropName());
            for (BuyerRequirement r : activeReqs) requiredCrops.add(r.getProduct().getName());

            List<BuyerCropPrefDto> prefDtos = prefs.stream().map(this::toPrefDto).toList();
            String regLoc = hasText(b.getRegisteredLocation()) ? b.getRegisteredLocation() : b.getDeliveryLocation();

            cards.add(new PublicBuyerCardDto(
                    b.getId(),
                    matchingService.resolveBuyerDisplayName(b),
                    b.getBuyerType(),
                    b.getVerificationStatus(),
                    regLoc,
                    b.getBusinessDescription(),
                    new ArrayList<>(requiredCrops),
                    b.getPreferredVarieties(),
                    activeReqs.size(),
                    connStatus,
                    conn != null ? conn.getId() : null,
                    prefDtos
            ));
        }

        List<PublicBuyerCardDto> filtered = cards.stream().filter(c -> {
            if (verifiedOnly && c.verificationStatus() != VerificationStatus.VERIFIED) return false;
            if (buyerCategory != null && c.buyerCategory() != buyerCategory) return false;
            if (hasText(location)) {
                String locQ = location.trim().toLowerCase(Locale.ROOT);
                if (c.registeredLocation() == null || !c.registeredLocation().toLowerCase(Locale.ROOT).contains(locQ)) {
                    return false;
                }
            }
            if (hasText(crop)) {
                String cropQ = crop.trim().toLowerCase(Locale.ROOT);
                boolean cropMatch = c.requiredCrops().stream().anyMatch(rc -> rc.toLowerCase(Locale.ROOT).contains(cropQ));
                if (!cropMatch) return false;
            }
            if (hasText(variety)) {
                String varQ = variety.trim().toLowerCase(Locale.ROOT);
                boolean pv = c.preferredVarieties() != null && c.preferredVarieties().toLowerCase(Locale.ROOT).contains(varQ);
                boolean prefVar = c.cropPreferences().stream().anyMatch(
                        p -> p.preferredVariety() != null && p.preferredVariety().toLowerCase(Locale.ROOT).contains(varQ));
                if (!pv && !prefVar) return false;
            }
            if (hasText(q)) {
                String qq = q.trim().toLowerCase(Locale.ROOT);
                boolean nameHit = c.displayName().toLowerCase(Locale.ROOT).contains(qq);
                boolean locHit = c.registeredLocation() != null && c.registeredLocation().toLowerCase(Locale.ROOT).contains(qq);
                boolean cropHit = c.requiredCrops().stream().anyMatch(rc -> rc.toLowerCase(Locale.ROOT).contains(qq));
                boolean descHit = c.businessDescription() != null && c.businessDescription().toLowerCase(Locale.ROOT).contains(qq);
                if (!nameHit && !locHit && !cropHit && !descHit) return false;
            }
            return true;
        }).toList();

        List<PublicBuyerCardDto> sorted = new ArrayList<>(filtered);
        if ("requirementsDesc".equalsIgnoreCase(sort)) {
            sorted.sort(Comparator.comparingInt((PublicBuyerCardDto c) -> c.activeRequirementsCount()).reversed());
        } else if ("verifiedFirst".equalsIgnoreCase(sort)) {
            sorted.sort(Comparator
                    .comparing((PublicBuyerCardDto c) -> c.verificationStatus() == VerificationStatus.VERIFIED)
                    .reversed()
                    .thenComparing(Comparator.comparingInt((PublicBuyerCardDto c) -> c.activeRequirementsCount()).reversed())
                    .thenComparing((PublicBuyerCardDto c) -> c.displayName(), Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        } else {
            sorted.sort(Comparator.comparing((PublicBuyerCardDto c) -> c.displayName(), String.CASE_INSENSITIVE_ORDER));
        }

        int safePageSize = Math.max(1, Math.min(size, 50));
        int safePage = Math.max(1, page);
        int totalCount = sorted.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalCount / safePageSize));
        int fromIdx = Math.min((safePage - 1) * safePageSize, totalCount);
        int toIdx = Math.min(fromIdx + safePageSize, totalCount);

        return new DiscoverBuyersResponse(
                new BuyerDirectorySummaryDto(allBuyers.size(), verifiedCount, connectedCount, new ArrayList<>(categories)),
                sorted.subList(fromIdx, toIdx),
                totalCount,
                Math.min(safePage, totalPages),
                safePageSize,
                totalPages
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public PublicBuyerDetailDto getBuyerProfile(AuthenticatedPrincipal principal, Long buyerId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        Buyer buyer = requireDiscoverableBuyer(buyerId);
        return buildBuyerDetailDto(buyer, farmer, LocalDate.now(IST));
    }

    // -------------------------------------------------------------------------
    // Buyer Requirements Exploration & Details
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public ExploreRequirementsResponse exploreRequirements(
            AuthenticatedPrincipal principal,
            String q,
            String cropCategory,
            String variety,
            BuyerType buyerCategory,
            String location,
            RequirementStatus status,
            BigDecimal minQty,
            BigDecimal maxQty,
            LocalDate requiredBefore,
            String sort,
            int page,
            int size
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        LocalDate today = LocalDate.now(IST);

        Set<String> farmerCropNames = new HashSet<>();
        for (FarmerCrop crop : farmerCropRepository.findWithFarmByFarmerIdOrderByCreatedAtDesc(farmer.getId())) {
            if (hasText(crop.getCropName())) farmerCropNames.add(crop.getCropName().trim().toLowerCase(Locale.ROOT));
        }

        List<SupplyListing> eligibleSupplies = supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc(farmer.getId())
                .stream()
                .filter(s -> matchingService.isSupplyEligibleForMatching(s, today))
                .toList();
        for (SupplyListing s : eligibleSupplies) {
            farmerCropNames.add(s.getProduct().getName().trim().toLowerCase(Locale.ROOT));
        }

        Map<Long, BuyerConnection> connByBuyer = mapConnectionByBuyer(farmer.getId());
        Map<Long, Match> storedByReqId = new HashMap<>();
        for (Match m : matchRepository.findDirectFarmerMatches(farmer.getId())) {
            storedByReqId.merge(m.getRequirement().getId(), m,
                    (a, b) -> a.getScore().compareTo(b.getScore()) >= 0 ? a : b);
        }

        List<BuyerRequirement> allReqs = requirementRepository.findAllWithProductAndBuyer()
                .stream()
                .filter(r -> r.getBuyer() != null
                        && Boolean.TRUE.equals(r.getBuyer().getProfilePublic())
                        && r.getBuyer().getRoleAccount().getRoleStatus() == RoleStatus.ACTIVE
                        && r.getBuyer().getRoleAccount().getUser().getIdentityStatus() == IdentityStatus.ACTIVE)
                .toList();

        int openCount = 0;
        int matchingCropCount = 0;
        BigDecimal totalOpenKg = BigDecimal.ZERO;
        int upcoming7Days = 0;

        List<PublicRequirementSummaryItemDto> items = new ArrayList<>();
        for (BuyerRequirement r : allReqs) {
            boolean expired = isRequirementExpired(r, today);
            boolean active = (r.getStatus() == RequirementStatus.OPEN || r.getStatus() == RequirementStatus.PARTIALLY_FULFILLED)
                    && !expired;
            if (active) {
                openCount++;
                if (farmerCropNames.contains(r.getProduct().getName().trim().toLowerCase(Locale.ROOT))) {
                    matchingCropCount++;
                }
                if (UnitConverter.areCompatible(r.getUnit(), QuantityUnit.KG)) {
                    totalOpenKg = totalOpenKg.add(UnitConverter.convert(r.getRequestedQuantity(), r.getUnit(), QuantityUnit.KG));
                }
                if (r.getRequiredBy() != null && !r.getRequiredBy().isAfter(today.plusDays(7))) {
                    upcoming7Days++;
                }
            }
            items.add(toRequirementItemDto(r, farmer, today, connByBuyer, storedByReqId));
        }

        List<PublicRequirementSummaryItemDto> filtered = items.stream().filter(item -> {
            if (status != null) {
                if (!item.effectiveStatus().equals(status.name())) return false;
            } else {
                // Default view shows active open/partially fulfilled non-expired requirements
                if (item.expired() || (item.status() != RequirementStatus.OPEN && item.status() != RequirementStatus.PARTIALLY_FULFILLED)) {
                    return false;
                }
            }
            if (hasText(cropCategory)) {
                String cc = cropCategory.trim().toLowerCase(Locale.ROOT);
                if (item.cropCategory() == null || !item.cropCategory().toLowerCase(Locale.ROOT).contains(cc)) {
                    return false;
                }
            }
            if (hasText(variety)) {
                String vq = variety.trim().toLowerCase(Locale.ROOT);
                if (item.varietyPreference() == null || !item.varietyPreference().toLowerCase(Locale.ROOT).contains(vq)) {
                    return false;
                }
            }
            if (buyerCategory != null && item.buyerCategory() != buyerCategory) return false;
            if (hasText(location)) {
                String lq = location.trim().toLowerCase(Locale.ROOT);
                if (item.deliveryLocation() == null || !item.deliveryLocation().toLowerCase(Locale.ROOT).contains(lq)) {
                    return false;
                }
            }
            if (minQty != null && item.requestedQuantity().compareTo(minQty) < 0) return false;
            if (maxQty != null && item.requestedQuantity().compareTo(maxQty) > 0) return false;
            if (requiredBefore != null && item.requiredBy() != null && item.requiredBy().isAfter(requiredBefore)) {
                return false;
            }
            if (hasText(q)) {
                String qq = q.trim().toLowerCase(Locale.ROOT);
                boolean hitCrop = item.cropName().toLowerCase(Locale.ROOT).contains(qq);
                boolean hitBuyer = item.buyerDisplayName().toLowerCase(Locale.ROOT).contains(qq);
                boolean hitLoc = item.deliveryLocation() != null && item.deliveryLocation().toLowerCase(Locale.ROOT).contains(qq);
                boolean hitVar = item.varietyPreference() != null && item.varietyPreference().toLowerCase(Locale.ROOT).contains(qq);
                if (!hitCrop && !hitBuyer && !hitLoc && !hitVar) return false;
            }
            return true;
        }).toList();

        List<PublicRequirementSummaryItemDto> sorted = new ArrayList<>(filtered);
        if ("qtyDesc".equalsIgnoreCase(sort)) {
            sorted.sort(Comparator.comparing((PublicRequirementSummaryItemDto r) -> r.requestedQuantity()).reversed());
        } else if ("priceDesc".equalsIgnoreCase(sort)) {
            sorted.sort(Comparator.comparing((PublicRequirementSummaryItemDto r) -> r.targetPricePerUnit(),
                    Comparator.nullsLast(Comparator.reverseOrder())));
        } else {
            sorted.sort(Comparator.comparing((PublicRequirementSummaryItemDto r) -> r.requiredBy(),
                    Comparator.nullsLast(Comparator.naturalOrder())));
        }

        int safePageSize = Math.max(1, Math.min(size, 50));
        int safePage = Math.max(1, page);
        int totalCount = sorted.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalCount / safePageSize));
        int fromIdx = Math.min((safePage - 1) * safePageSize, totalCount);
        int toIdx = Math.min(fromIdx + safePageSize, totalCount);

        return new ExploreRequirementsResponse(
                new RequirementsOverviewSummaryDto(openCount, matchingCropCount,
                        totalOpenKg.setScale(2, RoundingMode.HALF_UP), upcoming7Days),
                sorted.subList(fromIdx, toIdx),
                totalCount,
                Math.min(safePage, totalPages),
                safePageSize,
                totalPages
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public RequirementDetailResponse getRequirementDetail(AuthenticatedPrincipal principal, Long requirementId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        LocalDate today = LocalDate.now(IST);

        BuyerRequirement req = requirementRepository.findById(requirementId)
                .orElseThrow(() -> new IllegalArgumentException("Buyer requirement not found"));
        Buyer buyer = requireDiscoverableBuyer(req.getBuyer().getId());

        Map<Long, BuyerConnection> connByBuyer = mapConnectionByBuyer(farmer.getId());
        Map<Long, Match> storedByReqId = new HashMap<>();
        List<Match> matchingPairs = new ArrayList<>();
        for (Match m : matchRepository.findDirectFarmerMatches(farmer.getId())) {
            if (Objects.equals(m.getRequirement().getId(), req.getId())) {
                matchingPairs.add(m);
                storedByReqId.merge(req.getId(), m, (a, b) -> a.getScore().compareTo(b.getScore()) >= 0 ? a : b);
            }
        }

        List<EligibleSupplyOptionDto> eligible = getEligibleSupplyOptions(farmer, today);
        Map<Long, String> connStatusMap = matchingService.mapConnectionStatuses(farmer.getId());
        Map<String, Long> inquiryMap = matchingService.mapActiveInquiries(farmer.getId());

        List<SmartMatchDto> matchDtos = matchingPairs.stream()
                .map(m -> matchingService.toDto(m, today, connStatusMap, inquiryMap))
                .toList();

        return new RequirementDetailResponse(
                toRequirementItemDto(req, farmer, today, connByBuyer, storedByReqId),
                buildBuyerDetailDto(buyer, farmer, today),
                eligible,
                matchDtos
        );
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('supply:read:own')")
    public List<EligibleSupplyOptionDto> listEligibleSupplies(AuthenticatedPrincipal principal) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return getEligibleSupplyOptions(farmer, LocalDate.now(IST));
    }

    // -------------------------------------------------------------------------
    // Smart Matching Dashboard & Match Details
    // -------------------------------------------------------------------------

    @Transactional
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public SmartMatchingDashboardResponse getSmartMatchesDashboard(
            AuthenticatedPrincipal principal,
            String cropFilter,
            String locationFilter,
            String tierFilter,
            BigDecimal minQtyFilter,
            boolean refresh
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        if (refresh || matchRepository.findDirectFarmerMatches(farmer.getId()).isEmpty()) {
            matchingService.evaluateAndPersistFarmerMatches(farmer);
        }
        return matchingService.getDashboard(farmer, cropFilter, locationFilter, tierFilter, minQtyFilter);
    }

    @Transactional
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public MatchDetailResponse getMatchDetail(AuthenticatedPrincipal principal, Long matchId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        LocalDate today = LocalDate.now(IST);

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new IllegalArgumentException("Match record not found"));
        if (match.getSupplyListing() == null || !Objects.equals(match.getSupplyListing().getFarmer().getId(), farmer.getId())) {
            throw new AccessDeniedException("Match record is not accessible");
        }

        Instant now = Instant.now();
        if (!matchingService.isMatchActionable(match, today, now)) {
            if (match.getMatchStatus() == MatchStatus.SUGGESTED || match.getMatchStatus() == MatchStatus.VIEWED) {
                match.setMatchStatus(MatchStatus.EXPIRED);
                match = matchRepository.save(match);
            }
        } else if (match.getMatchStatus() == MatchStatus.SUGGESTED) {
            match.setMatchStatus(MatchStatus.VIEWED);
            match = matchRepository.save(match);
        }

        Buyer buyer = requireDiscoverableBuyer(match.getRequirement().getBuyer().getId());
        Map<Long, String> connStatusMap = matchingService.mapConnectionStatuses(farmer.getId());
        Map<String, Long> inquiryMap = matchingService.mapActiveInquiries(farmer.getId());
        Map<Long, BuyerConnection> connByBuyer = mapConnectionByBuyer(farmer.getId());

        SmartMatchDto matchDto = matchingService.toDto(match, today, connStatusMap, inquiryMap);
        PublicBuyerDetailDto buyerDto = buildBuyerDetailDto(buyer, farmer, today);
        PublicRequirementSummaryItemDto reqDto = toRequirementItemDto(
                match.getRequirement(), farmer, today, connByBuyer, Map.of(match.getRequirement().getId(), match));

        SupplyListing s = match.getSupplyListing();
        EligibleSupplyOptionDto supplyDto = new EligibleSupplyOptionDto(
                s.getId(),
                s.getProduct().getId(),
                s.getProduct().getName(),
                s.getCrop() != null ? s.getCrop().getCropName() : s.getProduct().getName(),
                s.getCropVariety(),
                s.getUnreservedQuantity().max(BigDecimal.ZERO),
                s.getUnit(),
                s.getExpectedPricePerUnit(),
                s.getCurrency(),
                s.getQuality(),
                s.getLocation(),
                s.getVerificationStatus(),
                s.getAvailableFrom(),
                s.getAvailableUntil()
        );

        return new MatchDetailResponse(matchDto, buyerDto, reqDto, supplyDto);
    }

    // -------------------------------------------------------------------------
    // Buyer Inquiries & Thread Messaging
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public List<BuyerInquiryDto> listMyInquiries(AuthenticatedPrincipal principal) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return inquiryRepository.findByFarmerIdWithDetails(farmer.getId())
                .stream()
                .map(this::toInquiryDto)
                .toList();
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public BuyerInquiryDto getInquiryDetail(AuthenticatedPrincipal principal, Long inquiryId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerInquiry inquiry = inquiryRepository.findByIdAndFarmerId(inquiryId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Inquiry is not accessible"));
        return toInquiryDto(inquiry);
    }

    @Transactional
    @PreAuthorize("hasAuthority('marketplace:browse') and hasAuthority('supply:read:own')")
    public BuyerInquiryDto submitInquiry(
            AuthenticatedPrincipal principal,
            BuyerInquiryCreateRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        LocalDate today = LocalDate.now(IST);

        Buyer buyer = requireDiscoverableBuyer(request.buyerId());

        SupplyListing supply = supplyRepository
                .findByIdAndFarmerRoleAccountId(request.supplyListingId(), farmer.getRoleAccount().getId())
                .orElseThrow(() -> new AccessDeniedException("Supply listing is not accessible"));

        if (!matchingService.isSupplyEligibleForMatching(supply, today)) {
            throw new IllegalStateException("Selected supply listing must be active, non-expired, and have available unreserved quantity");
        }

        if (!UnitConverter.areCompatible(request.unit(), supply.getUnit())) {
            throw new IllegalArgumentException("Proposed inquiry unit (" + request.unit() + ") is incompatible with supply unit (" + supply.getUnit() + ")");
        }

        BigDecimal proposedInSupplyUnit = UnitConverter.convert(request.proposedQuantity(), request.unit(), supply.getUnit());
        if (proposedInSupplyUnit.compareTo(supply.getUnreservedQuantity()) > 0) {
            throw new IllegalArgumentException("Proposed inquiry quantity exceeds available remaining supply ("
                    + supply.getUnreservedQuantity() + " " + supply.getUnit() + ")");
        }

        BuyerRequirement requirement = null;
        if (request.requirementId() != null) {
            requirement = requirementRepository.findById(request.requirementId())
                    .orElseThrow(() -> new IllegalArgumentException("Buyer requirement not found"));
            if (!Objects.equals(requirement.getBuyer().getId(), buyer.getId())) {
                throw new IllegalArgumentException("Selected requirement does not belong to the selected buyer");
            }
            if (requirement.getStatus() != RequirementStatus.OPEN
                    && requirement.getStatus() != RequirementStatus.PARTIALLY_FULFILLED) {
                throw new IllegalStateException("Inquiries are only permitted for OPEN or PARTIALLY_FULFILLED requirements");
            }
            if (!matchingService.isRequirementEligible(requirement, today)) {
                throw new IllegalStateException("Selected buyer requirement is closed or expired");
            }
            if (!UnitConverter.areCompatible(request.unit(), requirement.getUnit())) {
                throw new IllegalArgumentException("Inquiry unit (" + request.unit() + ") is incompatible with requirement unit (" + requirement.getUnit() + ")");
            }
            boolean dup = inquiryRepository.existsByFarmerIdAndBuyerIdAndSupplyListingIdAndRequirementIdAndStatusIn(
                    farmer.getId(), buyer.getId(), supply.getId(), requirement.getId(), ACTIVE_INQUIRY_STATUSES);
            if (dup) {
                throw new IllegalStateException("An active inquiry already exists for this supply listing and requirement");
            }
        } else {
            boolean dup = inquiryRepository.existsByFarmerIdAndBuyerIdAndSupplyListingIdAndRequirementIsNullAndStatusIn(
                    farmer.getId(), buyer.getId(), supply.getId(), ACTIVE_INQUIRY_STATUSES);
            if (dup) {
                throw new IllegalStateException("An active general inquiry already exists for this supply listing and buyer");
            }
        }

        BigDecimal resolvedPricePerUnit;
        if (request.proposedPricePerUnit() != null) {
            if (request.proposedPricePerUnit().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Proposed price per unit must be greater than zero");
            }
            resolvedPricePerUnit = request.proposedPricePerUnit();
        } else {
            resolvedPricePerUnit = UnitConverter.convertPricePerUnit(
                    supply.getExpectedPricePerUnit(),
                    supply.getUnit(),
                    request.unit()
            );
        }

        BuyerInquiry inquiry = new BuyerInquiry();
        inquiry.setFarmer(farmer);
        inquiry.setBuyer(buyer);
        inquiry.setRequirement(requirement);
        inquiry.setSupplyListing(supply);
        inquiry.setProposedQuantity(request.proposedQuantity());
        inquiry.setUnit(request.unit());
        inquiry.setProposedPricePerUnit(resolvedPricePerUnit);
        inquiry.setCurrency(supply.getCurrency());
        inquiry.setMessage(request.message().trim());
        inquiry.setStatus(InquiryStatus.SENT);
        inquiry = inquiryRepository.save(inquiry);

        User farmerUser = userRepository.findById(principal.userId())
                .orElseThrow(() -> new AccessDeniedException("User account unavailable"));

        InquiryMessage firstMsg = new InquiryMessage();
        firstMsg.setInquiry(inquiry);
        firstMsg.setSenderUser(farmerUser);
        firstMsg.setSenderRole("FARMER");
        firstMsg.setBody(request.message().trim());
        messageRepository.save(firstMsg);

        // Notify buyer user directly (never fake buyer response or auto-create a connection)
        Notification notif = new Notification();
        notif.setUser(buyer.getRoleAccount().getUser());
        notif.setChannel(NotificationChannel.IN_APP);
        notif.setNotificationType("FARMER_SUPPLY_INQUIRY");
        notif.setTitle("New produce inquiry from " + farmerUser.getFullName());
        notif.setBody(supply.getProduct().getName() + " · " + request.proposedQuantity() + " " + request.unit()
                + " — " + request.message().trim());
        notif.setPayloadJson("{\"inquiryId\":" + inquiry.getId() + ",\"supplyListingId\":" + supply.getId() + "}");
        notif.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(notif);

        AuditLog audit = new AuditLog();
        audit.setActorUser(farmerUser);
        audit.setAction("FARMER_INQUIRY_SENT");
        audit.setEntityType("BUYER_INQUIRY");
        audit.setEntityId(inquiry.getId());
        audit.setMetadataJson("{\"buyerId\":" + buyer.getId() + ",\"supplyId\":" + supply.getId() + "}");
        auditLogRepository.save(audit);

        return toInquiryDto(inquiry);
    }

    @Transactional
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public BuyerInquiryDto sendInquiryMessage(
            AuthenticatedPrincipal principal,
            Long inquiryId,
            InquiryMessageSendRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerInquiry inquiry = inquiryRepository.findByIdAndFarmerId(inquiryId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Inquiry is not accessible"));

        if (inquiry.getStatus() == InquiryStatus.WITHDRAWN || inquiry.getStatus() == InquiryStatus.CLOSED) {
            throw new IllegalStateException("Cannot send messages on a withdrawn or closed inquiry");
        }

        User farmerUser = userRepository.findById(principal.userId())
                .orElseThrow(() -> new AccessDeniedException("User unavailable"));

        InquiryMessage msg = new InquiryMessage();
        msg.setInquiry(inquiry);
        msg.setSenderUser(farmerUser);
        msg.setSenderRole("FARMER");
        msg.setBody(request.body().trim());
        messageRepository.save(msg);

        Notification notif = new Notification();
        notif.setUser(inquiry.getBuyer().getRoleAccount().getUser());
        notif.setChannel(NotificationChannel.IN_APP);
        notif.setNotificationType("FARMER_INQUIRY_MESSAGE");
        notif.setTitle("New message from " + farmerUser.getFullName() + " (Inquiry #" + inquiry.getId() + ")");
        notif.setBody(request.body().trim());
        notif.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(notif);

        return toInquiryDto(inquiry);
    }

    @Transactional
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public BuyerInquiryDto withdrawInquiry(AuthenticatedPrincipal principal, Long inquiryId) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerInquiry inquiry = inquiryRepository.findByIdAndFarmerId(inquiryId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Inquiry is not accessible"));

        if (inquiry.getStatus() == InquiryStatus.ACCEPTED || inquiry.getStatus() == InquiryStatus.CLOSED) {
            throw new IllegalStateException("Accepted or closed inquiries cannot be withdrawn");
        }
        inquiry.setStatus(InquiryStatus.WITHDRAWN);
        inquiry = inquiryRepository.save(inquiry);

        AuditLog audit = new AuditLog();
        audit.setActorUser(farmer.getRoleAccount().getUser());
        audit.setAction("FARMER_INQUIRY_WITHDRAWN");
        audit.setEntityType("BUYER_INQUIRY");
        audit.setEntityId(inquiry.getId());
        auditLogRepository.save(audit);

        return toInquiryDto(inquiry);
    }

    // -------------------------------------------------------------------------
    // Buyer Connections
    // -------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public List<BuyerConnectionDto> listMyConnections(AuthenticatedPrincipal principal) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        return connectionRepository.findByFarmerIdWithBuyer(farmer.getId())
                .stream()
                .map(c -> toConnectionDto(c, farmer))
                .toList();
    }

    @Transactional
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public BuyerConnectionDto requestConnection(
            AuthenticatedPrincipal principal,
            BuyerConnectionCreateRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        Buyer buyer = requireDiscoverableBuyer(request.buyerId());

        Optional<BuyerConnection> existingOpt = connectionRepository.findByFarmerIdAndBuyerId(farmer.getId(), buyer.getId());
        if (existingOpt.isPresent()) {
            BuyerConnection existing = existingOpt.get();
            if (existing.getStatus() == ConnectionStatus.PENDING || existing.getStatus() == ConnectionStatus.ACCEPTED) {
                throw new IllegalStateException("Connection is already " + existing.getStatus().name().toLowerCase());
            }
            existing.setStatus(ConnectionStatus.PENDING);
            existing.setInitiatedBy("FARMER");
            existing.setRequestNote(trimToNull(request.requestNote()));
            existing.setResponseNote(null);
            existing.setRespondedAt(null);
            existing.setClosedAt(null);
            BuyerConnection saved = connectionRepository.save(existing);
            notifyBuyerConnectionRequest(buyer, farmer, saved);
            return toConnectionDto(saved, farmer);
        }

        BuyerConnection conn = new BuyerConnection();
        conn.setFarmer(farmer);
        conn.setBuyer(buyer);
        conn.setStatus(ConnectionStatus.PENDING);
        conn.setInitiatedBy("FARMER");
        conn.setRequestNote(trimToNull(request.requestNote()));
        conn = connectionRepository.save(conn);

        notifyBuyerConnectionRequest(buyer, farmer, conn);

        AuditLog audit = new AuditLog();
        audit.setActorUser(farmer.getRoleAccount().getUser());
        audit.setAction("FARMER_CONNECTION_REQUESTED");
        audit.setEntityType("BUYER_CONNECTION");
        audit.setEntityId(conn.getId());
        auditLogRepository.save(audit);

        return toConnectionDto(conn, farmer);
    }

    @Transactional
    @PreAuthorize("hasAuthority('marketplace:browse')")
    public BuyerConnectionDto updateConnectionStatusByFarmer(
            AuthenticatedPrincipal principal,
            Long connectionId,
            BuyerConnectionStatusUpdateRequest request
    ) {
        Farmer farmer = domainIdentityResolver.requireActiveFarmer(principal);
        BuyerConnection conn = connectionRepository.findByIdAndFarmerId(connectionId, farmer.getId())
                .orElseThrow(() -> new AccessDeniedException("Buyer connection is not accessible"));

        // Farmers can only close connections; never self-accept on behalf of a buyer
        if (request.status() != ConnectionStatus.CLOSED) {
            throw new AccessDeniedException("Only buyers can accept or decline connection requests");
        }
        conn.setStatus(ConnectionStatus.CLOSED);
        conn.setClosedAt(Instant.now());
        if (hasText(request.note())) {
            conn.setRequestNote(request.note().trim());
        }
        conn = connectionRepository.save(conn);

        AuditLog audit = new AuditLog();
        audit.setActorUser(farmer.getRoleAccount().getUser());
        audit.setAction("FARMER_CONNECTION_CLOSED");
        audit.setEntityType("BUYER_CONNECTION");
        audit.setEntityId(conn.getId());
        auditLogRepository.save(audit);

        return toConnectionDto(conn, farmer);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private Buyer requireDiscoverableBuyer(Long buyerId) {
        Buyer buyer = buyerRepository.findById(buyerId)
                .orElseThrow(() -> new IllegalArgumentException("Buyer not found"));
        if (!Boolean.TRUE.equals(buyer.getProfilePublic())
                || buyer.getRoleAccount().getRoleStatus() != RoleStatus.ACTIVE
                || buyer.getRoleAccount().getUser().getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new AccessDeniedException("Buyer profile is private or inactive");
        }
        return buyer;
    }

    private PublicBuyerDetailDto buildBuyerDetailDto(Buyer b, Farmer farmer, LocalDate today) {
        List<BuyerCropPrefDto> prefs = cropPrefRepository.findByBuyerIdOrderByCropNameAsc(b.getId())
                .stream().map(this::toPrefDto).toList();
        BuyerConnection conn = connectionRepository.findByFarmerIdAndBuyerId(farmer.getId(), b.getId()).orElse(null);
        String connStatus = conn != null ? conn.getStatus().name() : "NONE";

        List<BuyerRequirement> activeReqs = requirementRepository.findByBuyerId(b.getId()).stream()
                .filter(r -> (r.getStatus() == RequirementStatus.OPEN || r.getStatus() == RequirementStatus.PARTIALLY_FULFILLED)
                        && !isRequirementExpired(r, today))
                .toList();

        Map<Long, BuyerConnection> connMap = conn != null ? Map.of(b.getId(), conn) : Map.of();
        List<PublicRequirementSummaryItemDto> reqDtos = activeReqs.stream()
                .map(r -> toRequirementItemDto(r, farmer, today, connMap, Map.of()))
                .toList();

        String regLoc = hasText(b.getRegisteredLocation()) ? b.getRegisteredLocation() : b.getDeliveryLocation();

        return new PublicBuyerDetailDto(
                b.getId(),
                matchingService.resolveBuyerDisplayName(b),
                b.getBuyerType(),
                b.getVerificationStatus(),
                regLoc,
                b.getBusinessDescription(),
                b.getPreferredVarieties(),
                b.getMinOrderQuantity(),
                b.getMaxOrderQuantity(),
                b.getQuantityUnit(),
                b.getExpectedQuality(),
                b.getPurchasingFrequency(),
                b.getDeliveryPreference(),
                connStatus,
                conn != null ? conn.getId() : null,
                prefs,
                reqDtos
        );
    }

    private PublicRequirementSummaryItemDto toRequirementItemDto(
            BuyerRequirement r,
            Farmer farmer,
            LocalDate today,
            Map<Long, BuyerConnection> connByBuyer,
            Map<Long, Match> storedByReqId
    ) {
        Buyer b = r.getBuyer();
        boolean expired = isRequirementExpired(r, today);
        String effectiveStatus = expired ? RequirementStatus.EXPIRED.name() : r.getStatus().name();
        BuyerConnection conn = connByBuyer.get(b.getId());
        String connStatus = conn != null ? conn.getStatus().name() : "NONE";

        Match best = storedByReqId.get(r.getId());
        Double bestScore = best != null ? best.getScore().doubleValue() : null;
        Long bestMatchId = best != null ? best.getId() : null;
        MatchTier bestTier = best != null ? best.getMatchTier() : null;

        // If no persisted match exists yet, compute live best score across eligible supplies (never fake)
        if (bestScore == null) {
            for (SupplyListing s : supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc(farmer.getId())) {
                if (!matchingService.isSupplyEligibleForMatching(s, today)) continue;
                MatchExplanationService.EvaluatedMatch ev = explanationService.evaluate(s, r, today);
                if (ev.sameProduct() && (bestScore == null || ev.score().doubleValue() > bestScore)) {
                    bestScore = ev.score().doubleValue();
                    bestTier = ev.tier();
                }
            }
        }

        return new PublicRequirementSummaryItemDto(
                r.getId(),
                b.getId(),
                matchingService.resolveBuyerDisplayName(b),
                b.getBuyerType(),
                b.getVerificationStatus(),
                r.getProduct().getId(),
                r.getProduct().getName(),
                r.getProduct().getCategory(),
                r.getVarietyPreference(),
                r.getRequestedQuantity(),
                r.getUnit(),
                r.getTargetPricePerUnit(),
                r.getCurrency(),
                r.getMinQuality(),
                r.getMaxQuality(),
                r.getPackagingRequirements(),
                hasText(r.getDeliveryLocation()) ? r.getDeliveryLocation() : b.getRegisteredLocation(),
                hasText(r.getDeliveryOrPickupMode()) ? r.getDeliveryOrPickupMode() : b.getDeliveryPreference(),
                r.getRequiredBy(),
                r.getDeliveryWindow(),
                r.getExpiresAt(),
                r.getStatus(),
                effectiveStatus,
                expired,
                connStatus,
                bestScore,
                bestMatchId,
                bestTier
        );
    }

    private List<EligibleSupplyOptionDto> getEligibleSupplyOptions(Farmer farmer, LocalDate today) {
        return supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc(farmer.getId()).stream()
                .filter(s -> matchingService.isSupplyEligibleForMatching(s, today))
                .map(s -> new EligibleSupplyOptionDto(
                        s.getId(),
                        s.getProduct().getId(),
                        s.getProduct().getName(),
                        s.getCrop() != null ? s.getCrop().getCropName() : s.getProduct().getName(),
                        s.getCropVariety(),
                        s.getUnreservedQuantity().max(BigDecimal.ZERO),
                        s.getUnit(),
                        s.getExpectedPricePerUnit(),
                        s.getCurrency(),
                        s.getQuality(),
                        s.getLocation(),
                        s.getVerificationStatus(),
                        s.getAvailableFrom(),
                        s.getAvailableUntil()
                ))
                .toList();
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
                matchingService.resolveBuyerDisplayName(b),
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
                null
        );
    }

    private BuyerConnectionDto toConnectionDto(BuyerConnection c, Farmer farmer) {
        Buyer b = c.getBuyer();
        return new BuyerConnectionDto(
                c.getId(),
                b.getId(),
                matchingService.resolveBuyerDisplayName(b),
                b.getBuyerType(),
                b.getVerificationStatus(),
                hasText(b.getRegisteredLocation()) ? b.getRegisteredLocation() : b.getDeliveryLocation(),
                farmer.getId(),
                farmer.getRoleAccount().getUser().getFullName(),
                c.getStatus(),
                c.getInitiatedBy(),
                c.getRequestNote(),
                c.getResponseNote(),
                c.getRequestedAt(),
                c.getRespondedAt(),
                c.getClosedAt(),
                c.getUpdatedAt()
        );
    }

    private BuyerCropPrefDto toPrefDto(BuyerCropPreference p) {
        return new BuyerCropPrefDto(
                p.getId(),
                p.getProduct() != null ? p.getProduct().getId() : null,
                p.getCropName(),
                p.getPreferredVariety(),
                p.getPreferredQuality(),
                p.getMinQuantity(),
                p.getMaxQuantity(),
                p.getUnit()
        );
    }

    private void notifyBuyerConnectionRequest(Buyer buyer, Farmer farmer, BuyerConnection conn) {
        Notification notif = new Notification();
        notif.setUser(buyer.getRoleAccount().getUser());
        notif.setChannel(NotificationChannel.IN_APP);
        notif.setNotificationType("FARMER_CONNECTION_REQUEST");
        notif.setTitle("New farmer connection request from " + farmer.getRoleAccount().getUser().getFullName());
        notif.setBody(conn.getRequestNote() != null ? conn.getRequestNote() : "A farmer requested to connect with your buying organization.");
        notif.setDeliveryStatus(NotificationDeliveryStatus.SENT);
        notificationRepository.save(notif);
    }

    private Map<Long, BuyerConnection> mapConnectionByBuyer(Long farmerId) {
        Map<Long, BuyerConnection> map = new HashMap<>();
        for (BuyerConnection c : connectionRepository.findByFarmerIdWithBuyer(farmerId)) {
            map.put(c.getBuyer().getId(), c);
        }
        return map;
    }

    private boolean isRequirementExpired(BuyerRequirement r, LocalDate today) {
        if (r.getExpiresAt() != null && r.getExpiresAt().isBefore(today)) return true;
        return r.getRequiredBy() != null && r.getRequiredBy().isBefore(today)
                && (r.getStatus() == RequirementStatus.OPEN || r.getStatus() == RequirementStatus.PARTIALLY_FULFILLED);
    }

    private boolean hasText(String v) {
        return v != null && !v.isBlank();
    }

    private String trimToNull(String v) {
        if (v == null) return null;
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }
}
