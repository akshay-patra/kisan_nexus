package com.kisannexus.buyers;

import com.kisannexus.authorization.DomainIdentityResolver;
import com.kisannexus.buyers.dto.BuyerDashboardDtos.*;
import com.kisannexus.common.enums.*;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.farmers.dto.FarmerStage7Dtos.*;
import com.kisannexus.finance.FinanceDtos.PaymentDto;
import com.kisannexus.finance.FinanceService;
import com.kisannexus.finance.PaymentGatewayProvider;
import com.kisannexus.notifications.Notification;
import com.kisannexus.notifications.NotificationRepository;
import com.kisannexus.orders.BuyerOffer;
import com.kisannexus.orders.BuyerOfferRepository;
import com.kisannexus.orders.FarmerOrderFulfilmentService;
import com.kisannexus.orders.OfferManagementService;
import com.kisannexus.requirements.BuyerRequirement;
import com.kisannexus.requirements.RequirementRepository;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.supply.SupplyListing;
import com.kisannexus.supply.SupplyListingImageRepository;
import com.kisannexus.supply.SupplyRepository;
import com.kisannexus.supply.SupplyService;
import com.kisannexus.users.User;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class BuyerDashboardService {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter MONTH_LABEL_FMT = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final DomainIdentityResolver identityResolver;
    private final RequirementRepository requirementRepository;
    private final BuyerOfferRepository offerRepository;
    private final BuyerInquiryRepository inquiryRepository;
    private final OfferManagementService offerService;
    private final FarmerOrderFulfilmentService fulfilmentService;
    private final FinanceService financeService;
    private final PaymentGatewayProvider paymentGatewayProvider;
    private final SupplyRepository supplyRepository;
    private final SupplyListingImageRepository supplyImageRepository;
    private final NotificationRepository notificationRepository;

    public BuyerDashboardService(
            DomainIdentityResolver identityResolver,
            RequirementRepository requirementRepository,
            BuyerOfferRepository offerRepository,
            BuyerInquiryRepository inquiryRepository,
            OfferManagementService offerService,
            FarmerOrderFulfilmentService fulfilmentService,
            FinanceService financeService,
            PaymentGatewayProvider paymentGatewayProvider,
            SupplyRepository supplyRepository,
            SupplyListingImageRepository supplyImageRepository,
            NotificationRepository notificationRepository
    ) {
        this.identityResolver = identityResolver;
        this.requirementRepository = requirementRepository;
        this.offerRepository = offerRepository;
        this.inquiryRepository = inquiryRepository;
        this.offerService = offerService;
        this.fulfilmentService = fulfilmentService;
        this.financeService = financeService;
        this.paymentGatewayProvider = paymentGatewayProvider;
        this.supplyRepository = supplyRepository;
        this.supplyImageRepository = supplyImageRepository;
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('BUYER')")
    public BuyerDashboardOverviewResponse getBuyerDashboardOverview(
            AuthenticatedPrincipal principal,
            String range
    ) {
        Buyer buyer = identityResolver.requireActiveBuyer(principal);
        User user = buyer.getRoleAccount().getUser();
        String buyerName = (buyer.getOrganizationName() != null && !buyer.getOrganizationName().isBlank())
                ? buyer.getOrganizationName()
                : (buyer.getName() != null && !buyer.getName().isBlank() ? buyer.getName() : user.getFullName());

        BuyerContextDto buyerContext = new BuyerContextDto(
                buyer.getId(),
                buyerName,
                buyer.getOrganizationName(),
                buyer.getBuyerType(),
                buyer.getVerificationStatus(),
                buyer.getDeliveryLocation(),
                LanguageSupport.normalizeOrDefault(user.getPreferredLanguage())
        );

        List<BuyerRequirement> myReqs = requirementRepository.findByBuyerId(buyer.getId());
        List<OfferDto> myOffers = offerService.listBuyerOffers(principal);
        List<BuyerInquiry> myInquiries = inquiryRepository.findByBuyerIdWithDetails(buyer.getId());
        OrdersDashboardResponse ordersDashboard = fulfilmentService.getBuyerOrdersDashboard(principal);
        List<PaymentDto> myPayments = financeService.listBuyerPayments(principal);

        Map<Long, Long> offerCountByReq = myOffers.stream()
                .filter(o -> o.requirementId() != null)
                .collect(Collectors.groupingBy(o -> o.requirementId(), Collectors.counting()));
        Map<Long, Long> inquiryCountByReq = myInquiries.stream()
                .filter(i -> i.getRequirement() != null)
                .collect(Collectors.groupingBy(i -> i.getRequirement().getId(), Collectors.counting()));

        List<RequirementSummaryItemDto> requirementsOverview = myReqs.stream()
                .sorted(Comparator.comparing((BuyerRequirement r) -> r.getCreatedAt(), Comparator.nullsLast(Comparator.reverseOrder())))
                .map(r -> {
                    int responses = (int) (offerCountByReq.getOrDefault(r.getId(), 0L)
                            + inquiryCountByReq.getOrDefault(r.getId(), 0L));
                    return new RequirementSummaryItemDto(
                            r.getId(),
                            r.getProduct().getName(),
                            r.getProduct().getId(),
                            r.getProduct().getName(),
                            r.getRequestedQuantity(),
                            r.getUnit(),
                            r.getTargetPricePerUnit(),
                            r.getCurrency(),
                            r.getDeliveryLocation(),
                            r.getRequiredBy(),
                            r.getCreatedAt(),
                            responses,
                            r.getStatus()
                    );
                })
                .toList();

        // Commented by agent, reason: Include PARTIALLY_FULFILLED requirements in active open requirements KPI count
        // int openReqs = (int) requirementsOverview.stream()
        //         .filter(r -> r.status() == RequirementStatus.OPEN)
        //         .count();
        // int awaitingResponseReqs = (int) requirementsOverview.stream()
        //         .filter(r -> r.status() == RequirementStatus.OPEN && r.responseCount() == 0)
        //         .count();
        // End commented by agent
        int openReqs = (int) requirementsOverview.stream()
                .filter(r -> r.status() == RequirementStatus.OPEN
                        || r.status() == RequirementStatus.PARTIALLY_FULFILLED)
                .count();
        int awaitingResponseReqs = (int) requirementsOverview.stream()
                .filter(r -> (r.status() == RequirementStatus.OPEN
                        || r.status() == RequirementStatus.PARTIALLY_FULFILLED) && r.responseCount() == 0)
                .count();

        List<OfferDto> receivedOffers = myOffers.stream()
                .filter(o -> "FARMER".equalsIgnoreCase(o.initiatedBy()))
                .toList();
        int offersAwaitingAction = (int) myOffers.stream()
                .filter(o -> !o.expired()
                        && (o.status() == OfferStatus.PENDING || o.status() == OfferStatus.COUNTERED)
                        && isAwaitingBuyerAction(o))
                .count();
        int negotiationsActive = (int) myOffers.stream()
                .filter(o -> !o.expired() && o.status() == OfferStatus.COUNTERED)
                .count();

        List<OfferSummaryItemDto> supplierOffers = myOffers.stream()
                .filter(o -> "FARMER".equalsIgnoreCase(o.initiatedBy())
                        || "FARMER".equalsIgnoreCase(lastActorRole(o)))
                .limit(10)
                .map(o -> new OfferSummaryItemDto(
                        o.offerId(),
                        o.farmerName(),
                        o.supplyListingId(),
                        o.cropName(),
                        o.cropVariety(),
                        o.currentProposedQuantity() != null ? o.currentProposedQuantity() : o.offeredQuantity(),
                        o.unit(),
                        o.offeredPricePerUnit(),
                        o.currentProposedPrice(),
                        o.proposedTotalValue(),
                        o.currency(),
                        o.pickupLocation(),
                        o.createdAt(),
                        o.status(),
                        o.initiatedBy()
                ))
                .toList();

        OrdersOverviewSummaryDto orderSummary = ordersDashboard.summary();
        int ordersInProgressCount = orderSummary.pendingConfirmation()
                + orderSummary.confirmed()
                + orderSummary.preparing()
                + orderSummary.pickupScheduled()
                + orderSummary.inTransit();
        int ordersConfirmedTotal = orderSummary.confirmed()
                + orderSummary.preparing()
                + orderSummary.pickupScheduled()
                + orderSummary.inTransit()
                + orderSummary.delivered()
                + orderSummary.completed();
        int deliveriesCompletedTotal = orderSummary.delivered() + orderSummary.completed();

        YearMonth currentMonth = YearMonth.now(IST);
        BigDecimal monthlyConfirmedOrderValue = ordersDashboard.orders().stream()
                .filter(o -> o.status() != OrderStatus.CANCELLED && o.status() != OrderStatus.PENDING && o.placedAt() != null)
                .filter(o -> YearMonth.from(o.placedAt().atZone(IST)).equals(currentMonth))
                .map(o -> o.totalOrderValue())
                .filter(v -> v != null)
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        BigDecimal monthlyCompletedPayments = myPayments.stream()
                .filter(p -> p.status() == PaymentStatus.SUCCESSFUL || p.status() == PaymentStatus.PARTIALLY_REFUNDED)
                .filter(p -> p.createdAt() != null && YearMonth.from(p.createdAt().atZone(IST)).equals(currentMonth))
                .map(p -> safeDecimal(p.paymentAmount()).subtract(safeDecimal(p.refundedAmount())))
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        BuyerKpisDto kpis = new BuyerKpisDto(
                openReqs,
                awaitingResponseReqs,
                receivedOffers.size(),
                offersAwaitingAction,
                ordersInProgressCount,
                monthlyConfirmedOrderValue,
                monthlyCompletedPayments,
                "INR"
        );

        BuyerPipelineDto pipeline = new BuyerPipelineDto(
                requirementsOverview.size(),
                receivedOffers.size(),
                negotiationsActive,
                ordersConfirmedTotal,
                deliveriesCompletedTotal
        );

        LocalDate today = LocalDate.now(IST);
        List<SupplyListing> activeSupplies = supplyRepository.findByStatusIn(
                List.of(SupplyStatus.AVAILABLE, SupplyStatus.PARTIALLY_ALLOCATED)
        ).stream()
                .filter(s -> SupplyService.isMarketplaceAvailable(s, today))
                .toList();
        List<Long> topListingIds = activeSupplies.stream()
                .sorted(Comparator
                        .comparing((SupplyListing s) -> s.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED ? 0 : 1)
                        .thenComparing((SupplyListing s) -> s.getCreatedAt(), Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(6)
                .map(s -> s.getId())
                .toList();

        Map<Long, Long> imageCounts = topListingIds.isEmpty()
                ? Map.of()
                : supplyImageRepository.countImagesByListingIds(topListingIds).stream()
                        .collect(Collectors.toMap(
                                row -> (Long) row[0],
                                row -> (Long) row[1]
                        ));

        List<RecommendedSupplyCardDto> recommendedSupplies = activeSupplies.stream()
                .sorted(Comparator
                        .comparing((SupplyListing s) -> s.getVerificationStatus() == SupplyEvidenceStatus.EVIDENCE_ACCEPTED ? 0 : 1)
                        .thenComparing((SupplyListing s) -> s.getCreatedAt(), Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(6)
                .map(s -> {
                    boolean hasImage = imageCounts.getOrDefault(s.getId(), 0L) > 0;
                    String farmerName = s.getFarmer().getRoleAccount().getUser().getFullName();
                    return new RecommendedSupplyCardDto(
                            s.getId(),
                            s.getProduct().getId(),
                            s.getProduct().getName(),
                            s.getCropVariety(),
                            farmerName,
                            s.getUnreservedQuantity(),
                            s.getUnit(),
                            s.getExpectedPricePerUnit(),
                            s.getCurrency(),
                            s.getQuality(),
                            s.getLocation(),
                            s.getHarvestDate(),
                            s.getAvailableFrom(),
                            s.getStatus(),
                            s.getVerificationStatus(),
                            s.getInspectionStatus(),
                            hasImage,
                            hasImage ? "/api/marketplace/supply/" + s.getId() + "/image" : null
                    );
                })
                .toList();

        MarketIntelligenceDto marketIntel = buildMarketIntelligence(activeSupplies);

        List<BuyerOrderOverviewItemDto> orderCards = ordersDashboard.orders().stream()
                .map(this::toOrderItemDto)
                .toList();
        List<BuyerOrderOverviewItemDto> activeOrders = orderCards.stream()
                .filter(o -> o.status() != OrderStatus.CANCELLED
                        && o.status() != OrderStatus.DELIVERED
                        && o.status() != OrderStatus.COMPLETED)
                .limit(8)
                .toList();
        List<BuyerOrderOverviewItemDto> upcomingDeliveries = activeOrders.stream()
                .sorted(Comparator.comparing(
                        (BuyerOrderOverviewItemDto d) -> d.expectedDeliveryDate(),
                        Comparator.nullsLast(Comparator.naturalOrder())
                ))
                .limit(5)
                .toList();

        BuyerFinancialSummaryDto financialSummary = buildFinancialSummary(ordersDashboard.orders(), myPayments, range);
        List<ProcurementActivityItemDto> recentActivity = buildRecentActivity(user.getId(), ordersDashboard.orders(), myOffers);

        return new BuyerDashboardOverviewResponse(
                buyerContext,
                kpis,
                pipeline,
                requirementsOverview,
                supplierOffers,
                recommendedSupplies,
                marketIntel,
                activeOrders,
                upcomingDeliveries,
                financialSummary,
                recentActivity
        );
    }

    private MarketIntelligenceDto buildMarketIntelligence(
            List<SupplyListing> activeSupplies
    ) {
        LocalDate today = LocalDate.now(IST);
        List<BuyerRequirement> openDemands = requirementRepository
                .findByStatusIn(List.of(RequirementStatus.OPEN, RequirementStatus.PARTIALLY_FULFILLED)).stream()
                .filter(r -> (r.getExpiresAt() == null || !r.getExpiresAt().isBefore(today))
                        && (r.getRequiredBy() == null || !r.getRequiredBy().isBefore(today)))
                .toList();
        // Commented by agent, reason: Filter expired requirements out of market intelligence demand counts
        // List<BuyerRequirement> openDemands = requirementRepository.findByStatus(RequirementStatus.OPEN);
        // End commented by agent

        Map<Long, List<SupplyListing>> supplyByProduct = activeSupplies.stream()
                .collect(Collectors.groupingBy(s -> s.getProduct().getId()));
        Map<Long, List<BuyerRequirement>> demandByProduct = openDemands.stream()
                .collect(Collectors.groupingBy(r -> r.getProduct().getId()));

        Map<Long, List<BuyerOffer>> offersByProduct = offerRepository.findAll().stream()
                .filter(o -> o.getSupplyListing() != null && o.getSupplyListing().getProduct() != null)
                .collect(Collectors.groupingBy(o -> o.getSupplyListing().getProduct().getId()));

        List<CropMarketPriceDto> benchmarks = new ArrayList<>();
        for (Map.Entry<Long, List<SupplyListing>> entry : supplyByProduct.entrySet()) {
            List<SupplyListing> list = entry.getValue();
            SupplyListing sample = list.get(0);
            String productName = sample.getProduct().getName();
            BigDecimal totalQty = list.stream()
                    .map(s -> s.getUnreservedQuantity())
                    .filter(v -> v != null)
                    .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
            BigDecimal askingAvg = avg(list.stream().map(s -> s.getExpectedPricePerUnit()).toList());

            List<BuyerOffer> productOffers = offersByProduct.getOrDefault(entry.getKey(), List.of());
            BigDecimal offeredAvg = avg(productOffers.stream()
                    .filter(o -> "BUYER".equalsIgnoreCase(o.getInitiatedBy()))
                    .map(o -> o.getOfferedPricePerUnit())
                    .toList());
            BigDecimal negotiatedAvg = avg(productOffers.stream()
                    .filter(o -> o.getStatus() == OfferStatus.ACCEPTED
                            || o.getStatus() == OfferStatus.CONVERTED_TO_ORDER
                            || o.getStatus() == OfferStatus.COUNTERED)
                    .map(o -> o.getCurrentProposedPrice())
                    .toList());

            int demandCount = demandByProduct.getOrDefault(entry.getKey(), List.of()).size();

            benchmarks.add(new CropMarketPriceDto(
                    entry.getKey(),
                    productName,
                    sample.getUnit().name(),
                    list.size(),
                    totalQty,
                    demandCount,
                    askingAvg,
                    offeredAvg,
                    negotiatedAvg
            ));
        }
        benchmarks.sort(Comparator.comparingInt((CropMarketPriceDto c) -> c.activeSupplyCount()).reversed());

        Map<String, List<SupplyListing>> byRegion = activeSupplies.stream()
                .filter(s -> s.getLocation() != null && !s.getLocation().isBlank())
                .collect(Collectors.groupingBy(s -> s.getLocation().trim() + "|" + s.getProduct().getName()));

        List<RegionalPriceDto> regional = byRegion.values().stream()
                .map(list -> {
                    SupplyListing sample = list.get(0);
                    return new RegionalPriceDto(
                            sample.getLocation().trim(),
                            sample.getProduct().getName(),
                            list.size(),
                            avg(list.stream().map(s -> s.getExpectedPricePerUnit()).toList())
                    );
                })
                .sorted(Comparator.comparingInt((RegionalPriceDto r) -> r.listingCount()).reversed())
                .limit(6)
                .toList();

        return new MarketIntelligenceDto(
                "Kisan Nexus Marketplace Ledger (Active Supplies, Requirements & Offers)",
                false,
                "External mandi price API is not configured; only platform-verified asking, offered, and negotiated prices are shown.",
                Instant.now(),
                benchmarks.stream().limit(8).toList(),
                regional
        );
    }

    private BuyerOrderOverviewItemDto toOrderItemDto(OrderDetailDto o) {
        OrderItemDto firstItem = (o.items() != null && !o.items().isEmpty()) ? o.items().get(0) : null;
        BigDecimal totalQty = o.items() == null
                ? BigDecimal.ZERO
                : o.items().stream()
                        .map(item -> item.quantity())
                        .filter(q -> q != null)
                        .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        String supplierName = o.negotiationHistory() != null
                ? o.negotiationHistory().stream()
                        .filter(h -> "FARMER".equalsIgnoreCase(h.actorRole()))
                        .map(h -> h.actorName())
                        .filter(name -> name != null)
                        .findFirst()
                        .orElse(null)
                : null;

        return new BuyerOrderOverviewItemDto(
                o.orderId(),
                o.orderNumber(),
                supplierName,
                firstItem != null ? firstItem.productName() : null,
                totalQty,
                firstItem != null ? firstItem.unit() : QuantityUnit.KG,
                safeDecimal(o.totalOrderValue()),
                o.currency() != null ? o.currency() : "INR",
                o.status(),
                o.expectedPickupOrDeliveryDate(),
                o.placedAt(),
                o.shipment() != null ? o.shipment().trackingReference() : null
        );
    }

    private BuyerFinancialSummaryDto buildFinancialSummary(
            List<OrderDetailDto> orders,
            List<PaymentDto> payments,
            String range
    ) {
        BigDecimal totalOrderVal = orders.stream()
                .filter(o -> o.status() != OrderStatus.CANCELLED && o.status() != OrderStatus.PENDING)
                .map(o -> o.totalOrderValue())
                .filter(v -> v != null)
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        BigDecimal amountPaid = payments.stream()
                .filter(p -> p.status() == PaymentStatus.SUCCESSFUL
                        || p.status() == PaymentStatus.PARTIALLY_REFUNDED
                        || p.status() == PaymentStatus.REFUNDED)
                .map(p -> safeDecimal(p.paymentAmount()))
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        BigDecimal amountRefunded = payments.stream()
                .map(p -> safeDecimal(p.refundedAmount()))
                .reduce(BigDecimal.ZERO, (a, b) -> a.add(b));

        BigDecimal pendingPayment = totalOrderVal.subtract(amountPaid).max(BigDecimal.ZERO);

        int completedTx = (int) payments.stream()
                .filter(p -> p.status() == PaymentStatus.SUCCESSFUL
                        || p.status() == PaymentStatus.PARTIALLY_REFUNDED
                        || p.status() == PaymentStatus.REFUNDED)
                .count();
        int pendingTx = (int) payments.stream()
                .filter(p -> p.status() == PaymentStatus.CREATED
                        || p.status() == PaymentStatus.INITIATED
                        || p.status() == PaymentStatus.PROCESSING)
                .count();

        YearMonth nowYm = YearMonth.now(IST);
        YearMonth cutoff = switch (range != null ? range.toUpperCase(Locale.ROOT) : "6M") {
            case "1M" -> nowYm;
            case "3M" -> nowYm.minusMonths(2);
            case "ALL" -> YearMonth.of(2000, 1);
            default -> nowYm.minusMonths(5);
        };

        Map<YearMonth, BigDecimal> orderSumByMonth = new TreeMap<>();
        Map<YearMonth, Integer> orderCountByMonth = new TreeMap<>();
        Map<YearMonth, BigDecimal> paidByMonth = new TreeMap<>();

        for (OrderDetailDto o : orders) {
            if (o.status() == OrderStatus.CANCELLED || o.status() == OrderStatus.PENDING || o.placedAt() == null) continue;
            YearMonth ym = YearMonth.from(o.placedAt().atZone(IST));
            if (ym.isBefore(cutoff)) continue;
            orderSumByMonth.merge(ym, safeDecimal(o.totalOrderValue()), (a, b) -> a.add(b));
            orderCountByMonth.merge(ym, 1, (a, b) -> a + b);
        }

        for (PaymentDto p : payments) {
            if ((p.status() != PaymentStatus.SUCCESSFUL
                    && p.status() != PaymentStatus.PARTIALLY_REFUNDED
                    && p.status() != PaymentStatus.REFUNDED)
                    || p.createdAt() == null) {
                continue;
            }
            YearMonth ym = YearMonth.from(p.createdAt().atZone(IST));
            if (ym.isBefore(cutoff)) continue;
            paidByMonth.merge(ym, safeDecimal(p.paymentAmount()), (a, b) -> a.add(b));
        }

        TreeSet<YearMonth> allMonths = new TreeSet<>(orderSumByMonth.keySet());
        allMonths.addAll(paidByMonth.keySet());

        List<MonthlySpendPointDto> series = allMonths.stream()
                .map(ym -> new MonthlySpendPointDto(
                        ym.toString(),
                        ym.format(MONTH_LABEL_FMT),
                        orderSumByMonth.getOrDefault(ym, BigDecimal.ZERO),
                        paidByMonth.getOrDefault(ym, BigDecimal.ZERO),
                        orderCountByMonth.getOrDefault(ym, 0)
                ))
                .toList();

        return new BuyerFinancialSummaryDto(
                totalOrderVal,
                amountPaid,
                amountRefunded,
                pendingPayment,
                completedTx,
                pendingTx,
                paymentGatewayProvider.isConfigured()
                        && paymentGatewayProvider.supportsPaymentInitiation()
                        && paymentGatewayProvider.supportsProviderWebhookVerification(),
                paymentGatewayProvider.configurationMessage(),
                "INR",
                series
        );
    }

    private List<ProcurementActivityItemDto> buildRecentActivity(
            Long userId,
            List<OrderDetailDto> orders,
            List<OfferDto> offers
    ) {
        List<ProcurementActivityItemDto> items = new ArrayList<>();

        List<Notification> notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId);
        for (Notification n : notifications.stream().limit(12).toList()) {
            items.add(new ProcurementActivityItemDto(
                    "notif-" + n.getId(),
                    n.getNotificationType(),
                    n.getTitle(),
                    n.getBody(),
                    n.getCreatedAt(),
                    n.getReadAt() == null ? "UNREAD" : "READ",
                    "/buyer/dashboard"
            ));
        }

        for (OrderDetailDto o : orders.stream().limit(6).toList()) {
            if (o.timeline() != null) {
                for (OrderStatusHistoryDto h : o.timeline()) {
                    items.add(new ProcurementActivityItemDto(
                            "ord-" + o.orderId() + "-" + h.id(),
                            "ORDER_" + h.newStatus().name(),
                            "Order " + o.orderNumber() + " · " + h.newStatus().name().replace('_', ' '),
                            h.note() != null ? h.note() : ("Updated by " + h.changedByName()),
                            h.changedAt(),
                            h.newStatus().name(),
                            "/buyer/orders"
                    ));
                }
            }
        }

        for (OfferDto offer : offers.stream().limit(6).toList()) {
            items.add(new ProcurementActivityItemDto(
                    "offer-" + offer.offerId(),
                    "OFFER_" + offer.status().name(),
                    "Offer for " + offer.cropName() + " (" + offer.farmerName() + ")",
                    "Proposed ₹" + (offer.currentProposedPrice() != null ? offer.currentProposedPrice() : offer.offeredPricePerUnit()) + " / " + offer.unit(),
                    offer.updatedAt() != null ? offer.updatedAt() : offer.createdAt(),
                    offer.status().name(),
                    "/buyer/offers?offerId=" + offer.offerId()
            ));
        }

        items.sort(Comparator.comparing((ProcurementActivityItemDto a) -> a.timestamp(), Comparator.nullsLast(Comparator.reverseOrder())));
        return items.stream().limit(20).toList();
    }

    private boolean isAwaitingBuyerAction(OfferDto offer) {
        String lastActor = lastActorRole(offer);
        if (lastActor != null) {
            return "FARMER".equalsIgnoreCase(lastActor);
        }
        return "FARMER".equalsIgnoreCase(offer.initiatedBy());
    }

    private String lastActorRole(OfferDto offer) {
        if (offer.history() == null || offer.history().isEmpty()) {
            return null;
        }
        return offer.history().stream()
                .max(Comparator.comparing(
                        (OfferHistoryEventDto e) -> e.createdAt(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(e -> e.actorRole())
                .orElse(null);
    }

    private BigDecimal avg(List<BigDecimal> values) {
        List<BigDecimal> valid = values.stream().filter(v -> v != null).toList();
        if (valid.isEmpty()) return null;
        BigDecimal sum = valid.stream().reduce(BigDecimal.ZERO, (a, b) -> a.add(b));
        return sum.divide(BigDecimal.valueOf(valid.size()), 2, RoundingMode.HALF_UP);
    }

    private BigDecimal safeDecimal(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }
}
