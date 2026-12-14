package com.kisannexus.farmers;

import com.kisannexus.authentication.AuthenticationFailedException;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.InspectionStatus;
import com.kisannexus.common.enums.MatchStatus;
import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.RequirementStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.SettlementStatus;
import com.kisannexus.common.enums.SupplyEvidenceStatus;
import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.common.enums.VerificationStatus;
import com.kisannexus.common.util.UnitConverter;
import com.kisannexus.farmers.dto.FarmerIntelligenceResponse;
import com.kisannexus.farmers.dto.FarmerPortalOverviewResponse;
import com.kisannexus.finance.SettlementRepository;
import com.kisannexus.forecasting.DemandForecast;
import com.kisannexus.forecasting.DemandForecastRepository;
import com.kisannexus.matching.Match;
import com.kisannexus.matching.MatchRepository;
import com.kisannexus.orders.Order;
import com.kisannexus.orders.OrderItem;
import com.kisannexus.orders.OrderItemRepository;
import com.kisannexus.orders.OrderStatusHistory;
import com.kisannexus.orders.OrderStatusHistoryRepository;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyListingImageRepository;
import com.kisannexus.supply.SupplyRepository;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.User;
import com.kisannexus.verification.VerificationDocument;
import com.kisannexus.verification.VerificationDocumentRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.*;

@Service
public class FarmerPortalService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private static final Set<SupplyStatus> ACTIVE_SUPPLY_STATUSES = EnumSet.of(
            SupplyStatus.AVAILABLE,
            SupplyStatus.RESERVED,
            SupplyStatus.PARTIALLY_ALLOCATED
    );

    private static final Set<OrderStatus> RECEIVABLE_ORDER_STATUSES = EnumSet.of(
            OrderStatus.CONFIRMED,
            OrderStatus.AGGREGATING,
            OrderStatus.DISPATCHED,
            OrderStatus.PREPARING,
            OrderStatus.READY_FOR_PICKUP,
            OrderStatus.PICKUP_SCHEDULED,
            OrderStatus.PICKED_UP,
            OrderStatus.IN_TRANSIT,
            OrderStatus.CANCELLATION_REQUESTED,
            OrderStatus.DISPUTED,
            OrderStatus.ON_HOLD
    );

    private static final Set<OrderStatus> REALIZED_ORDER_STATUSES = EnumSet.of(
            OrderStatus.DELIVERED,
            OrderStatus.COMPLETED
    );

    private static final Set<OrderStatus> CONFIRMED_VALUE_ORDER_STATUSES = EnumSet.of(
            OrderStatus.CONFIRMED,
            OrderStatus.AGGREGATING,
            OrderStatus.DISPATCHED,
            OrderStatus.PREPARING,
            OrderStatus.READY_FOR_PICKUP,
            OrderStatus.PICKUP_SCHEDULED,
            OrderStatus.PICKED_UP,
            OrderStatus.IN_TRANSIT,
            OrderStatus.CANCELLATION_REQUESTED,
            OrderStatus.DISPUTED,
            OrderStatus.ON_HOLD,
            OrderStatus.DELIVERED,
            OrderStatus.COMPLETED
    );

    private static final Set<MatchStatus> VISIBLE_MATCH_STATUSES = EnumSet.of(
            MatchStatus.SUGGESTED,
            MatchStatus.VIEWED,
            MatchStatus.ACCEPTED,
            MatchStatus.CONVERTED
    );

    private final FarmerRepository farmerRepository;
    private final SupplyRepository supplyRepository;
    private final SupplyListingImageRepository imageRepository;
    private final MatchRepository matchRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final RequirementRepository requirementRepository;
    private final DemandForecastRepository forecastRepository;
    private final VerificationDocumentRepository verificationDocumentRepository;
    private final SettlementRepository settlementRepository;

    public FarmerPortalService(
            FarmerRepository farmerRepository,
            SupplyRepository supplyRepository,
            SupplyListingImageRepository imageRepository,
            MatchRepository matchRepository,
            OrderItemRepository orderItemRepository,
            OrderStatusHistoryRepository historyRepository,
            RequirementRepository requirementRepository,
            DemandForecastRepository forecastRepository,
            VerificationDocumentRepository verificationDocumentRepository,
            SettlementRepository settlementRepository
    ) {
        this.farmerRepository = farmerRepository;
        this.supplyRepository = supplyRepository;
        this.imageRepository = imageRepository;
        this.matchRepository = matchRepository;
        this.orderItemRepository = orderItemRepository;
        this.historyRepository = historyRepository;
        this.requirementRepository = requirementRepository;
        this.forecastRepository = forecastRepository;
        this.verificationDocumentRepository = verificationDocumentRepository;
        this.settlementRepository = settlementRepository;
    }

    public Farmer requireAuthenticatedFarmer(Authentication authentication) {
        Long userId = null;
        Object principal = authentication != null ? authentication.getPrincipal() : null;
        if (principal instanceof AuthenticatedPrincipal ap) {
            userId = ap.userId();
        } else if (principal instanceof Long id) {
            userId = id;
        }
        if (userId == null) {
            throw new AuthenticationFailedException("Not authenticated");
        }
        Farmer farmer = farmerRepository.findWithIdentityByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Farmer profile not found"));

        RoleAccount roleAccount = farmer.getRoleAccount();
        User user = roleAccount.getUser();
        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new AuthenticationFailedException("Account is inactive");
        }
        if (roleAccount.getRole() != UserRole.FARMER || roleAccount.getRoleStatus() != RoleStatus.ACTIVE) {
            throw new AccessDeniedException("Active FARMER role required");
        }
        return farmer;
    }

    @Transactional(readOnly = true)
    public FarmerPortalOverviewResponse getDashboardOverview(Authentication authentication) {
        Farmer farmer = requireAuthenticatedFarmer(authentication);
        LocalDate today = LocalDate.now(IST);

        List<SupplyListing> listings = supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<OrderItem> orderItems = orderItemRepository.findFarmerOrderItems(farmer.getId());
        List<Match> matches = matchRepository.findDirectFarmerMatches(farmer.getId());
        List<VerificationDocument> documents = verificationDocumentRepository.findByFarmerId(farmer.getId());
        Map<Long, Integer> imageCounts = loadImageCounts(listings);

        FarmerPortalOverviewResponse.FarmerProfileSummary profileSummary = toProfileSummary(farmer);

        BigDecimal activeSupplyKg = BigDecimal.ZERO;
        int activeListingsCount = 0;
        int activeStatusCount = 0;
        int reservedStatusCount = 0;
        int partialStatusCount = 0;
        int soldStatusCount = 0;
        int cancelledStatusCount = 0;
        int expiredListingsCount = 0;
        int missingPhotoListingsCount = 0;

        for (SupplyListing s : listings) {
            boolean expired = isListingExpired(s, today);
            if (expired) {
                expiredListingsCount++;
            }
            if (imageCounts.getOrDefault(s.getId(), 0) == 0 && ACTIVE_SUPPLY_STATUSES.contains(s.getStatus())) {
                missingPhotoListingsCount++;
            }
            switch (s.getStatus()) {
                case AVAILABLE -> activeStatusCount++;
                case RESERVED -> reservedStatusCount++;
                case PARTIALLY_ALLOCATED -> partialStatusCount++;
                case SOLD -> soldStatusCount++;
                case CANCELLED -> cancelledStatusCount++;
                case DRAFT, PENDING_VERIFICATION, PAUSED, REJECTED, EXPIRED -> {
                }
            }
            if (ACTIVE_SUPPLY_STATUSES.contains(s.getStatus()) && !expired) {
                activeListingsCount++;
                activeSupplyKg = activeSupplyKg.add(toKg(s.getUnreservedQuantity().max(BigDecimal.ZERO), s.getUnit()));
            }
        }

        int pendingVerificationCount = (int) listings.stream()
                .filter(this::isListingPendingVerification)
                .count();

        Set<Long> allOrderIds = new LinkedHashSet<>();
        Set<Long> pendingOrderIds = new HashSet<>();
        Set<Long> confirmedOrderIds = new HashSet<>();
        Set<Long> inProgressOrderIds = new HashSet<>();
        Set<Long> deliveredOrderIds = new HashSet<>();
        Set<Long> cancelledOrderIds = new HashSet<>();

        BigDecimal realizedEarnings = BigDecimal.ZERO;
        BigDecimal pendingReceivables = BigDecimal.ZERO;
        BigDecimal deliveredQtyKg = BigDecimal.ZERO;

        for (OrderItem oi : orderItems) {
            Order o = oi.getOrder();
            allOrderIds.add(o.getId());
            switch (o.getStatus()) {
                case PENDING -> pendingOrderIds.add(o.getId());
                case CONFIRMED -> {
                    confirmedOrderIds.add(o.getId());
                    pendingReceivables = pendingReceivables.add(oi.getLineTotal());
                }
                case AGGREGATING, DISPATCHED, PREPARING, READY_FOR_PICKUP,
                     PICKUP_SCHEDULED, PICKED_UP, IN_TRANSIT,
                     CANCELLATION_REQUESTED, DISPUTED, ON_HOLD -> {
                    inProgressOrderIds.add(o.getId());
                    pendingReceivables = pendingReceivables.add(oi.getLineTotal());
                }
                case DELIVERED, COMPLETED -> {
                    deliveredOrderIds.add(o.getId());
                    realizedEarnings = realizedEarnings.add(oi.getLineTotal());
                    deliveredQtyKg = deliveredQtyKg.add(toKg(oi.getQuantity(), oi.getUnit()));
                }
                case CANCELLED, DELIVERY_FAILED -> cancelledOrderIds.add(o.getId());
            }
        }

        BigDecimal confirmedOrderValue = realizedEarnings.add(pendingReceivables);
        List<FarmerPortalOverviewResponse.EarningsTrendPoint> overviewTrend = buildOverviewEarningsTrend(orderItems);

        FarmerPortalOverviewResponse.KpiSummary kpis = new FarmerPortalOverviewResponse.KpiSummary(
                activeSupplyKg.setScale(2, RoundingMode.HALF_UP),
                activeListingsCount,
                pendingOrderIds.size(),
                allOrderIds.size(),
                deliveredQtyKg.setScale(2, RoundingMode.HALF_UP),
                realizedEarnings.setScale(2, RoundingMode.HALF_UP),
                pendingReceivables.setScale(2, RoundingMode.HALF_UP),
                confirmedOrderValue.setScale(2, RoundingMode.HALF_UP),
                "INR"
        );

        FarmerPortalOverviewResponse.SupplyPerformanceSummary supplySummary =
                new FarmerPortalOverviewResponse.SupplyPerformanceSummary(
                        listings.size(),
                        activeStatusCount,
                        reservedStatusCount,
                        partialStatusCount,
                        soldStatusCount,
                        cancelledStatusCount,
                        expiredListingsCount,
                        pendingVerificationCount,
                        missingPhotoListingsCount
                );

        FarmerPortalOverviewResponse.OrderPerformanceSummary orderSummary =
                new FarmerPortalOverviewResponse.OrderPerformanceSummary(
                        allOrderIds.size(),
                        pendingOrderIds.size(),
                        confirmedOrderIds.size(),
                        inProgressOrderIds.size(),
                        deliveredOrderIds.size(),
                        cancelledOrderIds.size()
                );

        BigDecimal completedSettlementsAmount = settlementRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId())
                .stream()
                .filter(s -> s.getStatus() == SettlementStatus.COMPLETED && s.getNetPayableAmount() != null)
                .map(s -> s.getNetPayableAmount())
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        FarmerPortalOverviewResponse.EarningsOverviewSummary earningsSummary =
                new FarmerPortalOverviewResponse.EarningsOverviewSummary(
                        realizedEarnings.setScale(2, RoundingMode.HALF_UP),
                        pendingReceivables.setScale(2, RoundingMode.HALF_UP),
                        confirmedOrderValue.setScale(2, RoundingMode.HALF_UP),
                        completedSettlementsAmount.setScale(2, RoundingMode.HALF_UP),
                        true,
                        "INR",
                        overviewTrend
                );

        List<FarmerPortalOverviewResponse.FarmerSupplyItem> supplyDtos = listings.stream()
                .map(s -> new FarmerPortalOverviewResponse.FarmerSupplyItem(
                        s.getId(),
                        s.getProduct().getName(),
                        s.getProduct().getCategory(),
                        s.getQuantityAvailable(),
                        s.getQuantityReserved(),
                        s.getUnreservedQuantity().max(BigDecimal.ZERO),
                        s.getUnit(),
                        s.getExpectedPricePerUnit(),
                        s.getCurrency(),
                        s.getQuality(),
                        s.getLocation(),
                        s.getHarvestDate(),
                        s.getAvailableFrom(),
                        s.getAvailableUntil(),
                        s.getStatus(),
                        mapSupplyVerificationStatus(s),
                        imageCounts.getOrDefault(s.getId(), 0),
                        isListingExpired(s, today),
                        s.getCreatedAt()
                ))
                .toList();

        List<FarmerPortalOverviewResponse.FarmerOrderItem> orderDtos = orderItems.stream()
                .map(oi -> {
                    Order o = oi.getOrder();
                    return new FarmerPortalOverviewResponse.FarmerOrderItem(
                            o.getId(),
                            o.getOrderNumber(),
                            oi.getProductNameSnapshot(),
                            oi.getQualityGradeSnapshot(),
                            oi.getQuantity(),
                            oi.getUnit(),
                            oi.getUnitPrice(),
                            oi.getLineTotal(),
                            o.getCurrency(),
                            o.getBuyer().getName(),
                            o.getBuyer().getOrganizationName(),
                            o.getDeliveryAddressSnapshot(),
                            o.getStatus(),
                            o.getPlacedAt(),
                            o.getDeliveredAt()
                    );
                })
                .toList();

        Instant now = Instant.now();
        List<FarmerPortalOverviewResponse.FarmerMatchItem> matchDtos = matches.stream()
                .filter(m -> VISIBLE_MATCH_STATUSES.contains(m.getMatchStatus()))
                .filter(m -> m.getExpiresAt() == null || !m.getExpiresAt().isBefore(now))
                .filter(m -> isOverviewSupplyMatchable(m.getSupplyListing(), today))
                .filter(m -> isOverviewRequirementOpen(m.getRequirement(), today))
                .map(m -> new FarmerPortalOverviewResponse.FarmerMatchItem(
                        m.getId(),
                        m.getSupplyListing() != null ? m.getSupplyListing().getId() : null,
                        m.getRequirement().getProduct().getName(),
                        m.getMatchedQuantity(),
                        m.getUnit(),
                        m.getRequirement().getBuyer().getName(),
                        m.getRequirement().getDeliveryLocation(),
                        m.getRequirement().getTargetPricePerUnit(),
                        m.getScore(),
                        m.getMatchStatus(),
                        m.getExplanation(),
                        m.getGeneratedAt()
                ))
                .toList();

        List<FarmerPortalOverviewResponse.FarmerActivityItem> recentActivity = buildRealActivityTimeline(
                listings,
                orderItems,
                allOrderIds.isEmpty() ? List.of() : historyRepository.findByOrderIdInOrderByChangedAtDesc(allOrderIds),
                documents
        );

        return new FarmerPortalOverviewResponse(
                profileSummary,
                kpis,
                supplySummary,
                orderSummary,
                earningsSummary,
                supplyDtos,
                orderDtos,
                matchDtos,
                recentActivity
        );
    }

    @Transactional(readOnly = true)
    public FarmerIntelligenceResponse getIntelligence(Authentication authentication) {
        Farmer farmer = requireAuthenticatedFarmer(authentication);
        LocalDate today = LocalDate.now(IST);

        List<SupplyListing> listings = supplyRepository.findWithProductByFarmerIdOrderByCreatedAtDesc(farmer.getId());
        List<OrderItem> orderItems = orderItemRepository.findFarmerOrderItems(farmer.getId());
        List<BuyerRequirement> openRequirements = requirementRepository.findOpenRequirementsWithProductAndBuyer(RequirementStatus.OPEN)
                .stream()
                .filter(r -> isOverviewRequirementOpen(r, today))
                .toList();
        // Commented by agent, reason: Exclude expired requirements from farmer intelligence demand and recommendations
        // List<BuyerRequirement> openRequirements = requirementRepository.findOpenRequirementsWithProductAndBuyer(RequirementStatus.OPEN);
        // End commented by agent
        List<DemandForecast> forecasts = forecastRepository.findAllWithProductOrderByForecastDateAsc();
        List<VerificationDocument> documents = verificationDocumentRepository.findByFarmerId(farmer.getId());
        Map<Long, Integer> imageCounts = loadImageCounts(listings);

        Map<String, CropAccumulator> cropMap = new LinkedHashMap<>();
        Map<SupplyStatus, Integer> statusCount = new EnumMap<>(SupplyStatus.class);
        Map<SupplyStatus, BigDecimal> statusKg = new EnumMap<>(SupplyStatus.class);
        Map<LocalDate, ListingDayAccumulator> listingDayMap = new TreeMap<>();

        int expiredCount = 0;
        int missingPhotoCount = 0;

        for (SupplyListing s : listings) {
            String cropName = s.getProduct().getName();
            CropAccumulator acc = cropMap.computeIfAbsent(cropName, k -> new CropAccumulator(cropName, s.getProduct().getCategory()));

            BigDecimal qtyKg = toKg(s.getQuantityAvailable(), s.getUnit());
            BigDecimal unreservedKg = toKg(s.getUnreservedQuantity().max(BigDecimal.ZERO), s.getUnit());
            BigDecimal reservedKg = toKg(s.getQuantityReserved().max(BigDecimal.ZERO), s.getUnit());

            acc.listedKg = acc.listedKg.add(qtyKg);
            if (ACTIVE_SUPPLY_STATUSES.contains(s.getStatus()) && !isListingExpired(s, today)) {
                acc.availableKg = acc.availableKg.add(unreservedKg);
            }
            acc.committedKg = acc.committedKg.add(reservedKg);
            acc.listingsCount++;
            BigDecimal listingPriceKg = pricePerKgOrNull(s.getExpectedPricePerUnit(), s.getUnit());
            if (listingPriceKg != null) {
                acc.listingPricePerKgSum = acc.listingPricePerKgSum.add(listingPriceKg);
                acc.listingPriceCount++;
            }
            if (s.getHarvestDate() != null) {
                acc.hasHarvestRecord = true;
            }

            if (isListingExpired(s, today)) {
                expiredCount++;
            }
            if (imageCounts.getOrDefault(s.getId(), 0) == 0 && ACTIVE_SUPPLY_STATUSES.contains(s.getStatus())) {
                missingPhotoCount++;
            }

            statusCount.put(s.getStatus(), statusCount.getOrDefault(s.getStatus(), 0) + 1);
            statusKg.put(s.getStatus(), statusKg.getOrDefault(s.getStatus(), BigDecimal.ZERO).add(qtyKg));

            LocalDate monthKey = s.getCreatedAt().atZone(IST).toLocalDate().withDayOfMonth(1);
            ListingDayAccumulator lAcc = listingDayMap.computeIfAbsent(monthKey, k -> new ListingDayAccumulator());
            lAcc.listingsCount++;
            lAcc.listedKg = lAcc.listedKg.add(qtyKg);
        }

        int pendingOrdersCount = 0;
        Set<Long> countedPendingOrders = new HashSet<>();

        for (OrderItem oi : orderItems) {
            Order o = oi.getOrder();
            if (o.getStatus() == OrderStatus.PENDING && countedPendingOrders.add(o.getId())) {
                pendingOrdersCount++;
            }
            if (o.getStatus() == OrderStatus.CANCELLED || o.getStatus() == OrderStatus.DELIVERY_FAILED) {
                continue;
            }
            String cropName = oi.getProductNameSnapshot();
            CropAccumulator acc = cropMap.computeIfAbsent(
                    cropName,
                    k -> new CropAccumulator(cropName, oi.getProduct().getCategory())
            );
            BigDecimal soldKg = toKg(oi.getQuantity(), oi.getUnit());
            if (REALIZED_ORDER_STATUSES.contains(o.getStatus())) {
                acc.soldKg = acc.soldKg.add(soldKg);
                acc.realizedRevenue = acc.realizedRevenue.add(oi.getLineTotal());
            }
            if (CONFIRMED_VALUE_ORDER_STATUSES.contains(o.getStatus())) {
                acc.confirmedOrderValue = acc.confirmedOrderValue.add(oi.getLineTotal());
                acc.orderIds.add(o.getId());
                BigDecimal orderPriceKg = pricePerKgOrNull(oi.getUnitPrice(), oi.getUnit());
                if (orderPriceKg != null) {
                    acc.orderPricePerKgSum = acc.orderPricePerKgSum.add(orderPriceKg);
                    acc.orderPriceCount++;
                }

                LocalDate monthKey = o.getPlacedAt().atZone(IST).toLocalDate().withDayOfMonth(1);
                ListingDayAccumulator lAcc = listingDayMap.computeIfAbsent(monthKey, k -> new ListingDayAccumulator());
                lAcc.soldKg = lAcc.soldKg.add(soldKg);
            }
        }

        List<FarmerIntelligenceResponse.CropPerformanceItem> cropsSummary = cropMap.values().stream()
                .map(c -> new FarmerIntelligenceResponse.CropPerformanceItem(
                        c.productName,
                        c.category,
                        c.listedKg.setScale(2, RoundingMode.HALF_UP),
                        c.availableKg.setScale(2, RoundingMode.HALF_UP),
                        c.committedKg.setScale(2, RoundingMode.HALF_UP),
                        c.soldKg.setScale(2, RoundingMode.HALF_UP),
                        c.listingsCount,
                        c.orderIds.size(),
                        c.realizedRevenue.setScale(2, RoundingMode.HALF_UP),
                        c.confirmedOrderValue.setScale(2, RoundingMode.HALF_UP),
                        c.listingPriceCount > 0
                                ? c.listingPricePerKgSum.divide(BigDecimal.valueOf(c.listingPriceCount), 2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO,
                        c.orderPriceCount > 0
                                ? c.orderPricePerKgSum.divide(BigDecimal.valueOf(c.orderPriceCount), 2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO,
                        c.hasHarvestRecord
                ))
                .toList();

        List<FarmerIntelligenceResponse.StatusBucket> statusDistribution = Arrays.stream(SupplyStatus.values())
                .filter(st -> statusCount.containsKey(st))
                .map(st -> new FarmerIntelligenceResponse.StatusBucket(
                        st,
                        statusCount.getOrDefault(st, 0),
                        statusKg.getOrDefault(st, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();

        List<FarmerIntelligenceResponse.ListingTimelineBucket> listingTimeline = listingDayMap.entrySet().stream()
                .map(e -> new FarmerIntelligenceResponse.ListingTimelineBucket(
                        e.getKey().getMonth().name().substring(0, 3) + " " + e.getKey().getYear(),
                        e.getKey(),
                        e.getValue().listingsCount,
                        e.getValue().listedKg.setScale(2, RoundingMode.HALF_UP),
                        e.getValue().soldKg.setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();

        FarmerIntelligenceResponse.SalesTrendsGroup salesTrends = buildSalesTrendsGroup(orderItems);

        Map<String, BigDecimal> farmerCropAvailKg = new HashMap<>();
        for (FarmerIntelligenceResponse.CropPerformanceItem c : cropsSummary) {
            farmerCropAvailKg.put(c.productName().toLowerCase(), c.availableKg());
        }

        Map<String, DemandCropAccumulator> demandCropMap = new LinkedHashMap<>();
        List<FarmerIntelligenceResponse.BuyerDemandItem> buyerDemand = new ArrayList<>();

        for (BuyerRequirement r : openRequirements) {
            String cropName = r.getProduct().getName();
            BigDecimal reqKg = toKg(r.getRequestedQuantity(), r.getUnit());
            BigDecimal farmerMatchKg = farmerCropAvailKg.getOrDefault(cropName.toLowerCase(), BigDecimal.ZERO);
            BigDecimal gapKg = reqKg.subtract(farmerMatchKg).max(BigDecimal.ZERO);

            buyerDemand.add(new FarmerIntelligenceResponse.BuyerDemandItem(
                    r.getId(),
                    cropName,
                    r.getProduct().getCategory(),
                    r.getBuyer().getOrganizationName() != null && !r.getBuyer().getOrganizationName().isBlank()
                            ? r.getBuyer().getOrganizationName()
                            : r.getBuyer().getName(),
                    r.getDeliveryLocation(),
                    reqKg.setScale(2, RoundingMode.HALF_UP),
                    r.getTargetPricePerUnit(),
                    r.getCurrency(),
                    r.getMinQuality(),
                    r.getRequiredBy(),
                    farmerMatchKg.setScale(2, RoundingMode.HALF_UP),
                    gapKg.setScale(2, RoundingMode.HALF_UP)
            ));

            DemandCropAccumulator dAcc = demandCropMap.computeIfAbsent(cropName, k -> new DemandCropAccumulator(cropName));
            dAcc.totalRequestedKg = dAcc.totalRequestedKg.add(reqKg);
            dAcc.openCount++;
            dAcc.farmerAvailableKg = farmerMatchKg;
        }

        List<FarmerIntelligenceResponse.CropDemandAggregate> demandByCrop = demandCropMap.values().stream()
                .map(d -> new FarmerIntelligenceResponse.CropDemandAggregate(
                        d.productName,
                        d.totalRequestedKg.setScale(2, RoundingMode.HALF_UP),
                        d.openCount,
                        d.farmerAvailableKg.setScale(2, RoundingMode.HALF_UP),
                        d.totalRequestedKg.subtract(d.farmerAvailableKg).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP)
                ))
                .toList();

        List<FarmerIntelligenceResponse.PriceComparisonItem> priceInsights = buildPriceInsights(
                listings,
                openRequirements,
                orderItems
        );

        List<FarmerIntelligenceResponse.ForecastSignalItem> forecastSignals = forecasts.stream()
                .map(df -> new FarmerIntelligenceResponse.ForecastSignalItem(
                        df.getProduct().getName(),
                        df.getGeography(),
                        df.getForecastDate(),
                        df.getHorizonDays(),
                        df.getPredictedQuantity(),
                        df.getUnit().name(),
                        df.getConfidence(),
                        df.getModelName()
                ))
                .toList();

        FarmerPortalOverviewResponse.FarmerProfileSummary profileSummary = toProfileSummary(farmer);
        List<FarmerIntelligenceResponse.SmartRecommendationItem> recommendations = buildDeterministicRecommendations(
                farmer,
                profileSummary,
                listings,
                openRequirements,
                imageCounts,
                documents,
                pendingOrdersCount,
                today
        );

        return new FarmerIntelligenceResponse(
                cropsSummary,
                statusDistribution,
                listingTimeline,
                salesTrends,
                buyerDemand,
                demandByCrop,
                priceInsights,
                forecastSignals,
                false,
                recommendations,
                new FarmerIntelligenceResponse.IntelligenceAlerts(
                        expiredCount,
                        missingPhotoCount,
                        !profileSummary.profileCompleted(),
                        pendingOrdersCount
                )
        );
    }

    private FarmerPortalOverviewResponse.FarmerProfileSummary toProfileSummary(Farmer farmer) {
        RoleAccount roleAccount = farmer.getRoleAccount();
        User user = roleAccount.getUser();
        List<String> missing = new ArrayList<>();
        int totalChecks = 6;
        int passed = 0;

        if (user.getFullName() != null && !user.getFullName().isBlank()) passed++;
        else missing.add("fullName");

        if (Boolean.TRUE.equals(user.getMobileVerified())) passed++;
        else missing.add("mobileVerified");

        String email = (roleAccount.getEmail() != null && !roleAccount.getEmail().isBlank())
                ? roleAccount.getEmail()
                : user.getEmail();
        if (email != null && !email.isBlank()) passed++;
        else missing.add("email");

        if (farmer.getFarmLocation() != null && !farmer.getFarmLocation().isBlank()) passed++;
        else missing.add("farmLocation");

        if (farmer.getFarmSize() != null && farmer.getFarmSize().compareTo(BigDecimal.ZERO) > 0) passed++;
        else missing.add("farmSize");

        if (farmer.getFarmingType() != null) passed++;
        else missing.add("farmingType");

        int pct = Math.round((passed * 100.0f) / totalChecks);
        boolean completed = missing.isEmpty();

        return new FarmerPortalOverviewResponse.FarmerProfileSummary(
                farmer.getId(),
                user.getId(),
                user.getFullName(),
                user.getMobileNumber(),
                Boolean.TRUE.equals(user.getMobileVerified()),
                email,
                farmer.getFarmLocation(),
                farmer.getFarmSize(),
                farmer.getFarmSizeUnit(),
                farmer.getFarmingType(),
                farmer.getVerificationStatus(),
                completed,
                pct,
                missing,
                farmer.getCreatedAt()
        );
    }

    private Map<Long, Integer> loadImageCounts(List<SupplyListing> listings) {
        if (listings.isEmpty()) return Map.of();
        List<Long> ids = new ArrayList<>(listings.size());
        for (SupplyListing listing : listings) {
            ids.add(listing.getId());
        }
        Map<Long, Integer> counts = new HashMap<>();
        for (Object[] row : imageRepository.countImagesByListingIds(ids)) {
            counts.put(((Number) row[0]).longValue(), ((Number) row[1]).intValue());
        }
        return counts;
    }

    private boolean isListingExpired(SupplyListing listing, LocalDate today) {
        return listing.getAvailableUntil() != null
                && listing.getAvailableUntil().isBefore(today)
                && ACTIVE_SUPPLY_STATUSES.contains(listing.getStatus());
    }

    private boolean isOverviewSupplyMatchable(SupplyListing s, LocalDate today) {
        if (s == null) return false;
        if (s.getStatus() != SupplyStatus.AVAILABLE && s.getStatus() != SupplyStatus.PARTIALLY_ALLOCATED) {
            return false;
        }
        if (s.getVerificationStatus() != SupplyEvidenceStatus.EVIDENCE_ACCEPTED
                || s.getInspectionStatus() == InspectionStatus.FAILED) {
            return false;
        }
        if (s.getAvailableFrom() == null || s.getAvailableFrom().isAfter(today)) return false;
        if (isListingExpired(s, today)) return false;
        return s.getUnreservedQuantity() != null && s.getUnreservedQuantity().compareTo(BigDecimal.ZERO) > 0;
    }

    private boolean isOverviewRequirementOpen(BuyerRequirement r, LocalDate today) {
        if (r == null) return false;
        if (r.getStatus() != RequirementStatus.OPEN && r.getStatus() != RequirementStatus.PARTIALLY_FULFILLED) {
            return false;
        }
        if (r.getRequiredBy() != null && r.getRequiredBy().isBefore(today)) return false;
        return r.getExpiresAt() == null || !r.getExpiresAt().isBefore(today);
    }

    private boolean isListingPendingVerification(SupplyListing s) {
        if (s.getStatus() == SupplyStatus.PENDING_VERIFICATION) {
            return true;
        }
        SupplyEvidenceStatus ev = s.getVerificationStatus();
        return ev == SupplyEvidenceStatus.EVIDENCE_SUBMITTED
                || ev == SupplyEvidenceStatus.UNDER_REVIEW
                || ev == SupplyEvidenceStatus.EVIDENCE_FLAGGED;
    }

    private VerificationStatus mapSupplyVerificationStatus(SupplyListing s) {
        SupplyEvidenceStatus ev = s.getVerificationStatus();
        if (ev == SupplyEvidenceStatus.EVIDENCE_ACCEPTED) {
            return VerificationStatus.VERIFIED;
        }
        if (ev == SupplyEvidenceStatus.EVIDENCE_REJECTED || s.getStatus() == SupplyStatus.REJECTED) {
            return VerificationStatus.REJECTED;
        }
        return VerificationStatus.PENDING;
    }

    private BigDecimal toKg(BigDecimal quantity, QuantityUnit unit) {
        if (quantity == null || unit == null) return BigDecimal.ZERO;
        if (UnitConverter.areCompatible(unit, QuantityUnit.KG)) {
            return UnitConverter.convert(quantity, unit, QuantityUnit.KG);
        }
        return BigDecimal.ZERO;
    }

    private BigDecimal pricePerKgOrNull(BigDecimal pricePerUnit, QuantityUnit unit) {
        if (pricePerUnit == null || unit == null) return null;
        if (UnitConverter.areCompatible(unit, QuantityUnit.KG)) {
            return UnitConverter.convertPricePerUnit(pricePerUnit, unit, QuantityUnit.KG);
        }
        return null;
    }

    private List<FarmerPortalOverviewResponse.EarningsTrendPoint> buildOverviewEarningsTrend(List<OrderItem> orderItems) {
        Map<LocalDate, PeriodFinAccumulator> byMonth = new TreeMap<>();
        for (OrderItem oi : orderItems) {
            Order o = oi.getOrder();
            if (!CONFIRMED_VALUE_ORDER_STATUSES.contains(o.getStatus())) continue;
            LocalDate monthStart = o.getPlacedAt().atZone(IST).toLocalDate().withDayOfMonth(1);
            PeriodFinAccumulator acc = byMonth.computeIfAbsent(monthStart, k -> new PeriodFinAccumulator());
            acc.orderIds.add(o.getId());
            if (REALIZED_ORDER_STATUSES.contains(o.getStatus())) {
                acc.realized = acc.realized.add(oi.getLineTotal());
            } else if (RECEIVABLE_ORDER_STATUSES.contains(o.getStatus())) {
                acc.pending = acc.pending.add(oi.getLineTotal());
            }
        }
        return byMonth.entrySet().stream()
                .map(e -> {
                    BigDecimal total = e.getValue().realized.add(e.getValue().pending);
                    return new FarmerPortalOverviewResponse.EarningsTrendPoint(
                            e.getKey().getMonth().name().substring(0, 3) + " " + e.getKey().getYear(),
                            e.getKey(),
                            total.setScale(2, RoundingMode.HALF_UP),
                            e.getValue().realized.setScale(2, RoundingMode.HALF_UP),
                            e.getValue().pending.setScale(2, RoundingMode.HALF_UP),
                            e.getValue().orderIds.size()
                    );
                })
                .toList();
    }

    private FarmerIntelligenceResponse.SalesTrendsGroup buildSalesTrendsGroup(List<OrderItem> orderItems) {
        Map<LocalDate, PeriodFinAccumulator> weekly = new TreeMap<>();
        Map<LocalDate, PeriodFinAccumulator> monthly = new TreeMap<>();
        Map<LocalDate, PeriodFinAccumulator> yearly = new TreeMap<>();

        WeekFields wf = WeekFields.ISO;
        for (OrderItem oi : orderItems) {
            Order o = oi.getOrder();
            if (!CONFIRMED_VALUE_ORDER_STATUSES.contains(o.getStatus())) continue;
            LocalDate date = o.getPlacedAt().atZone(IST).toLocalDate();

            LocalDate weekStart = date.with(TemporalAdjusters.previousOrSame(wf.getFirstDayOfWeek()));
            LocalDate monthStart = date.withDayOfMonth(1);
            LocalDate yearStart = date.withDayOfYear(1);

            for (PeriodFinAccumulator acc : List.of(
                    weekly.computeIfAbsent(weekStart, k -> new PeriodFinAccumulator()),
                    monthly.computeIfAbsent(monthStart, k -> new PeriodFinAccumulator()),
                    yearly.computeIfAbsent(yearStart, k -> new PeriodFinAccumulator())
            )) {
                acc.orderIds.add(o.getId());
                if (REALIZED_ORDER_STATUSES.contains(o.getStatus())) {
                    acc.realized = acc.realized.add(oi.getLineTotal());
                } else if (RECEIVABLE_ORDER_STATUSES.contains(o.getStatus())) {
                    acc.pending = acc.pending.add(oi.getLineTotal());
                }
            }
        }

        List<FarmerIntelligenceResponse.SalesTrendBucket> weeklyBuckets = weekly.entrySet().stream()
                .map(e -> new FarmerIntelligenceResponse.SalesTrendBucket(
                        e.getKey().toString(),
                        e.getKey(),
                        e.getValue().realized.add(e.getValue().pending).setScale(2, RoundingMode.HALF_UP),
                        e.getValue().realized.setScale(2, RoundingMode.HALF_UP),
                        e.getValue().pending.setScale(2, RoundingMode.HALF_UP),
                        e.getValue().orderIds.size()
                ))
                .toList();

        List<FarmerIntelligenceResponse.SalesTrendBucket> monthlyBuckets = monthly.entrySet().stream()
                .map(e -> new FarmerIntelligenceResponse.SalesTrendBucket(
                        e.getKey().getMonth().name().substring(0, 3) + " " + e.getKey().getYear(),
                        e.getKey(),
                        e.getValue().realized.add(e.getValue().pending).setScale(2, RoundingMode.HALF_UP),
                        e.getValue().realized.setScale(2, RoundingMode.HALF_UP),
                        e.getValue().pending.setScale(2, RoundingMode.HALF_UP),
                        e.getValue().orderIds.size()
                ))
                .toList();

        List<FarmerIntelligenceResponse.SalesTrendBucket> yearlyBuckets = yearly.entrySet().stream()
                .map(e -> new FarmerIntelligenceResponse.SalesTrendBucket(
                        String.valueOf(e.getKey().getYear()),
                        e.getKey(),
                        e.getValue().realized.add(e.getValue().pending).setScale(2, RoundingMode.HALF_UP),
                        e.getValue().realized.setScale(2, RoundingMode.HALF_UP),
                        e.getValue().pending.setScale(2, RoundingMode.HALF_UP),
                        e.getValue().orderIds.size()
                ))
                .toList();

        return new FarmerIntelligenceResponse.SalesTrendsGroup(weeklyBuckets, monthlyBuckets, yearlyBuckets);
    }

    private List<FarmerIntelligenceResponse.PriceComparisonItem> buildPriceInsights(
            List<SupplyListing> listings,
            List<BuyerRequirement> openRequirements,
            List<OrderItem> orderItems
    ) {
        Map<String, PriceAccumulator> byCrop = new LinkedHashMap<>();

        for (SupplyListing s : listings) {
            BigDecimal kgPrice = pricePerKgOrNull(s.getExpectedPricePerUnit(), s.getUnit());
            if (kgPrice == null) continue;
            PriceAccumulator pa = byCrop.computeIfAbsent(s.getProduct().getName(), k -> new PriceAccumulator(k, s.getLocation()));
            pa.listingSum = pa.listingSum.add(kgPrice);
            pa.listingCount++;
            pa.updateLatest(s.getUpdatedAt());
        }

        for (BuyerRequirement r : openRequirements) {
            if (r.getTargetPricePerUnit() == null) continue;
            BigDecimal kgPrice = pricePerKgOrNull(r.getTargetPricePerUnit(), r.getUnit());
            if (kgPrice == null) continue;
            PriceAccumulator pa = byCrop.computeIfAbsent(r.getProduct().getName(), k -> new PriceAccumulator(k, r.getDeliveryLocation()));
            pa.reqSum = pa.reqSum.add(kgPrice);
            pa.reqCount++;
            pa.updateLatest(r.getUpdatedAt());
        }

        for (OrderItem oi : orderItems) {
            if (!CONFIRMED_VALUE_ORDER_STATUSES.contains(oi.getOrder().getStatus())) continue;
            BigDecimal kgPrice = pricePerKgOrNull(oi.getUnitPrice(), oi.getUnit());
            if (kgPrice == null) continue;
            PriceAccumulator pa = byCrop.computeIfAbsent(oi.getProductNameSnapshot(), k -> new PriceAccumulator(k, oi.getOrder().getDeliveryAddressSnapshot()));
            pa.orderSum = pa.orderSum.add(kgPrice);
            pa.orderCount++;
            pa.updateLatest(oi.getOrder().getPlacedAt());
        }

        return byCrop.values().stream()
                .map(pa -> new FarmerIntelligenceResponse.PriceComparisonItem(
                        pa.productName,
                        pa.location,
                        pa.listingCount > 0 ? pa.listingSum.divide(BigDecimal.valueOf(pa.listingCount), 2, RoundingMode.HALF_UP) : null,
                        pa.reqCount > 0 ? pa.reqSum.divide(BigDecimal.valueOf(pa.reqCount), 2, RoundingMode.HALF_UP) : null,
                        pa.orderCount > 0 ? pa.orderSum.divide(BigDecimal.valueOf(pa.orderCount), 2, RoundingMode.HALF_UP) : null,
                        pa.listingCount,
                        pa.reqCount,
                        pa.latestUpdated
                ))
                .toList();
    }

    private List<FarmerPortalOverviewResponse.FarmerActivityItem> buildRealActivityTimeline(
            List<SupplyListing> listings,
            List<OrderItem> orderItems,
            List<OrderStatusHistory> orderHistory,
            List<VerificationDocument> documents
    ) {
        List<FarmerPortalOverviewResponse.FarmerActivityItem> events = new ArrayList<>();

        for (SupplyListing s : listings) {
            events.add(new FarmerPortalOverviewResponse.FarmerActivityItem(
                    "supply-created-" + s.getId(),
                    "SUPPLY_CREATED",
                    "Supply listed: " + s.getProduct().getName(),
                    s.getQuantityAvailable().stripTrailingZeros().toPlainString() + " " + s.getUnit().name().toLowerCase()
                            + " at ₹" + s.getExpectedPricePerUnit().stripTrailingZeros().toPlainString(),
                    "SUPPLY_LISTING",
                    s.getId(),
                    "/farmer/supply",
                    s.getCreatedAt()
            ));
        }

        if (orderHistory.isEmpty()) {
            Set<Long> seenOrder = new HashSet<>();
            for (OrderItem oi : orderItems) {
                Order o = oi.getOrder();
                if (!seenOrder.add(o.getId())) continue;
                events.add(new FarmerPortalOverviewResponse.FarmerActivityItem(
                        "order-placed-" + o.getId(),
                        "ORDER_" + o.getStatus().name(),
                        "Order " + o.getOrderNumber() + " (" + o.getStatus().name() + ")",
                        oi.getProductNameSnapshot() + " · " + o.getBuyer().getName(),
                        "ORDER",
                        o.getId(),
                        "/farmer/orders",
                        o.getPlacedAt()
                ));
            }
        } else {
            for (OrderStatusHistory h : orderHistory) {
                Order o = h.getOrder();
                events.add(new FarmerPortalOverviewResponse.FarmerActivityItem(
                        "order-hist-" + h.getId(),
                        "ORDER_" + h.getNewStatus().name(),
                        "Order " + o.getOrderNumber() + " -> " + h.getNewStatus().name(),
                        h.getNote() != null ? h.getNote() : "Order status updated",
                        "ORDER",
                        o.getId(),
                        "/farmer/orders",
                        h.getChangedAt()
                ));
            }
        }

        for (VerificationDocument doc : documents) {
            events.add(new FarmerPortalOverviewResponse.FarmerActivityItem(
                    "doc-" + doc.getId(),
                    "VERIFICATION_" + doc.getReviewStatus().name(),
                    "Document " + doc.getDocumentType().name() + " (" + doc.getReviewStatus().name() + ")",
                    doc.getRejectionReason() != null ? doc.getRejectionReason() : "Submitted for farmer verification",
                    "VERIFICATION_DOCUMENT",
                    doc.getId(),
                    "/farmer/documents",
                    doc.getReviewedAt() != null ? doc.getReviewedAt() : doc.getUploadedAt()
            ));
        }

        events.sort((a, b) -> b.occurredAt().compareTo(a.occurredAt()));
        return events.stream().limit(15).toList();
    }

    private List<FarmerIntelligenceResponse.SmartRecommendationItem> buildDeterministicRecommendations(
            Farmer farmer,
            FarmerPortalOverviewResponse.FarmerProfileSummary profileSummary,
            List<SupplyListing> listings,
            List<BuyerRequirement> openRequirements,
            Map<Long, Integer> imageCounts,
            List<VerificationDocument> documents,
            int pendingOrdersCount,
            LocalDate today
    ) {
        List<FarmerIntelligenceResponse.SmartRecommendationItem> recs = new ArrayList<>();

        if (!profileSummary.profileCompleted()) {
            recs.add(new FarmerIntelligenceResponse.SmartRecommendationItem(
                    "rec-complete-profile",
                    "INCOMPLETE_PROFILE",
                    "Complete your farmer profile (" + profileSummary.profileCompletionPct() + "%)",
                    "Missing profile details (" + String.join(", ", profileSummary.missingProfileFields()) + ") reduce buyer trust and matching accuracy.",
                    "HIGH",
                    "Farmer Profile",
                    "Update Profile",
                    "/farmer/profile"
            ));
        }

        if (farmer.getVerificationStatus() == VerificationStatus.PENDING && documents.isEmpty()) {
            recs.add(new FarmerIntelligenceResponse.SmartRecommendationItem(
                    "rec-upload-kyc",
                    "PENDING_KYC",
                    "Submit KYC verification documents",
                    "Your farmer verification status is PENDING and no verification documents are recorded yet.",
                    "MEDIUM",
                    "Verification Status: PENDING",
                    "Go to Documents",
                    "/farmer/documents"
            ));
        }

        if (listings.isEmpty()) {
            recs.add(new FarmerIntelligenceResponse.SmartRecommendationItem(
                    "rec-first-supply",
                    "NO_ACTIVE_LISTINGS",
                    "List your first crop supply",
                    "You have no active supply listings yet. Adding available produce enables buyer discovery and matching.",
                    "HIGH",
                    "0 listings recorded",
                    "Add Supply",
                    "/farmer/supply/add"
            ));
        }

        for (SupplyListing s : listings) {
            if (isListingExpired(s, today)) {
                recs.add(new FarmerIntelligenceResponse.SmartRecommendationItem(
                        "rec-expired-" + s.getId(),
                        "EXPIRED_LISTING",
                        "Update availability for expired listing: " + s.getProduct().getName(),
                        "Availability window ended on " + s.getAvailableUntil() + " while status is still " + s.getStatus().name() + ".",
                        "HIGH",
                        s.getProduct().getName() + " (#" + s.getId() + ")",
                        "Manage Supply",
                        "/farmer/supply"
                ));
            } else if (ACTIVE_SUPPLY_STATUSES.contains(s.getStatus()) && imageCounts.getOrDefault(s.getId(), 0) == 0) {
                recs.add(new FarmerIntelligenceResponse.SmartRecommendationItem(
                        "rec-photo-" + s.getId(),
                        "MISSING_PHOTOS",
                        "Add produce photographs for " + s.getProduct().getName(),
                        "Listing #" + s.getId() + " currently has 0 attached images. Photos help buyers inspect produce quality.",
                        "LOW",
                        s.getProduct().getName() + " (#" + s.getId() + ")",
                        "Review Supply",
                        "/farmer/supply"
                ));
            }
        }

        if (pendingOrdersCount > 0) {
            recs.add(new FarmerIntelligenceResponse.SmartRecommendationItem(
                    "rec-pending-orders",
                    "PENDING_ORDERS_ACTION",
                    "Review " + pendingOrdersCount + " pending order(s)",
                    "You have pending buyer orders awaiting confirmation or status progression.",
                    "HIGH",
                    pendingOrdersCount + " pending",
                    "View Orders",
                    "/farmer/orders"
            ));
        }

        Set<Long> matchedReqIds = new HashSet<>();
        for (SupplyListing s : listings) {
            if (!isOverviewSupplyMatchable(s, today)) continue;
            // Commented by agent, reason: Unify verified, non-failed, non-expired supply eligibility check via isOverviewSupplyMatchable
            // if (!ACTIVE_SUPPLY_STATUSES.contains(s.getStatus()) || isListingExpired(s, today)) continue;
            // if (s.getUnreservedQuantity().compareTo(BigDecimal.ZERO) <= 0) continue;
            // End commented by agent

            for (BuyerRequirement r : openRequirements) {
                if (!r.getProduct().getId().equals(s.getProduct().getId())) continue;
                if (!matchedReqIds.add(r.getId())) continue;
                recs.add(new FarmerIntelligenceResponse.SmartRecommendationItem(
                        "rec-req-" + r.getId(),
                        "MATCHING_BUYER_REQUIREMENT",
                        "Open buyer demand for " + s.getProduct().getName(),
                        r.getBuyer().getName() + " requested " + r.getRequestedQuantity().stripTrailingZeros().toPlainString()
                                + " " + r.getUnit().name().toLowerCase() + " by " + r.getRequiredBy() + ".",
                        "MEDIUM",
                        r.getProduct().getName(),
                        "View Buyer Demand",
                        "/farmer/intelligence/demand"
                ));
            }
        }

        return recs;
    }

    private static class CropAccumulator {
        final String productName;
        final String category;
        BigDecimal listedKg = BigDecimal.ZERO;
        BigDecimal availableKg = BigDecimal.ZERO;
        BigDecimal committedKg = BigDecimal.ZERO;
        BigDecimal soldKg = BigDecimal.ZERO;
        int listingsCount = 0;
        final Set<Long> orderIds = new HashSet<>();
        BigDecimal realizedRevenue = BigDecimal.ZERO;
        BigDecimal confirmedOrderValue = BigDecimal.ZERO;
        BigDecimal listingPricePerKgSum = BigDecimal.ZERO;
        int listingPriceCount = 0;
        BigDecimal orderPricePerKgSum = BigDecimal.ZERO;
        int orderPriceCount = 0;
        boolean hasHarvestRecord = false;

        CropAccumulator(String productName, String category) {
            this.productName = productName;
            this.category = category;
        }
    }

    private static class ListingDayAccumulator {
        int listingsCount = 0;
        BigDecimal listedKg = BigDecimal.ZERO;
        BigDecimal soldKg = BigDecimal.ZERO;
    }

    private static class PeriodFinAccumulator {
        final Set<Long> orderIds = new HashSet<>();
        BigDecimal realized = BigDecimal.ZERO;
        BigDecimal pending = BigDecimal.ZERO;
    }

    private static class DemandCropAccumulator {
        final String productName;
        BigDecimal totalRequestedKg = BigDecimal.ZERO;
        int openCount = 0;
        BigDecimal farmerAvailableKg = BigDecimal.ZERO;

        DemandCropAccumulator(String productName) {
            this.productName = productName;
        }
    }

    private static class PriceAccumulator {
        final String productName;
        final String location;
        BigDecimal listingSum = BigDecimal.ZERO;
        int listingCount = 0;
        BigDecimal reqSum = BigDecimal.ZERO;
        int reqCount = 0;
        BigDecimal orderSum = BigDecimal.ZERO;
        int orderCount = 0;
        Instant latestUpdated;

        PriceAccumulator(String productName, String location) {
            this.productName = productName;
            this.location = location;
        }

        void updateLatest(Instant candidate) {
            if (candidate != null && (latestUpdated == null || candidate.isAfter(latestUpdated))) {
                latestUpdated = candidate;
            }
        }
    }
}
