package com.kisannexus.buyers.dto;

import com.kisannexus.common.enums.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class BuyerDashboardDtos {

    private BuyerDashboardDtos() {
    }

    public record BuyerContextDto(
            Long buyerId,
            String buyerName,
            String organizationName,
            BuyerType buyerType,
            VerificationStatus verificationStatus,
            String deliveryLocation,
            String preferredLanguage
    ) {
    }

    public record BuyerKpisDto(
            int openRequirementsCount,
            int awaitingResponseRequirementsCount,
            int totalReceivedOffersCount,
            int offersAwaitingActionCount,
            int ordersInProgressCount,
            BigDecimal monthlyConfirmedOrderValue,
            BigDecimal monthlyCompletedPaymentsAmount,
            String currency
    ) {
    }

    public record BuyerPipelineDto(
            int requirementsCreated,
            int supplierOffersReceived,
            int negotiationsActive,
            int ordersConfirmed,
            int deliveriesCompleted
    ) {
    }

    public record RequirementSummaryItemDto(
            Long id,
            String title,
            Long productId,
            String cropName,
            BigDecimal requestedQuantity,
            QuantityUnit unit,
            BigDecimal targetPricePerUnit,
            String currency,
            String deliveryLocation,
            LocalDate requiredBy,
            Instant createdAt,
            int responseCount,
            RequirementStatus status
    ) {
    }

    public record OfferSummaryItemDto(
            Long offerId,
            String supplierName,
            Long supplyListingId,
            String cropName,
            String cropVariety,
            BigDecimal offeredQuantity,
            QuantityUnit unit,
            BigDecimal offeredPricePerUnit,
            BigDecimal currentProposedPrice,
            BigDecimal proposedTotalValue,
            String currency,
            String location,
            Instant submittedAt,
            OfferStatus status,
            String initiatedBy
    ) {
    }

    public record RecommendedSupplyCardDto(
            Long listingId,
            Long productId,
            String cropName,
            String cropVariety,
            String farmerDisplayName,
            BigDecimal availableQuantity,
            QuantityUnit unit,
            BigDecimal askingPricePerUnit,
            String currency,
            QualityGrade quality,
            String approximateLocation,
            LocalDate harvestDate,
            LocalDate availableFrom,
            SupplyStatus status,
            SupplyEvidenceStatus verificationStatus,
            InspectionStatus inspectionStatus,
            boolean hasPrimaryImage,
            String primaryImageUrl
    ) {
    }

    public record CropMarketPriceDto(
            Long productId,
            String productName,
            String unit,
            int activeSupplyCount,
            BigDecimal totalAvailableQty,
            int openDemandCount,
            BigDecimal farmerAskingAvg,
            BigDecimal buyerOfferedAvg,
            BigDecimal negotiatedAvg
    ) {
    }

    public record RegionalPriceDto(
            String region,
            String cropName,
            int listingCount,
            BigDecimal avgAskingPrice
    ) {
    }

    public record MarketIntelligenceDto(
            String dataSource,
            boolean externalMarketReferenceSupported,
            String externalReferenceNote,
            Instant lastUpdatedAt,
            List<CropMarketPriceDto> cropPriceBenchmarks,
            List<RegionalPriceDto> regionalComparisons
    ) {
    }

    public record BuyerOrderOverviewItemDto(
            Long orderId,
            String orderNumber,
            String supplierName,
            String productName,
            BigDecimal orderedQuantity,
            QuantityUnit unit,
            BigDecimal confirmedOrderValue,
            String currency,
            OrderStatus status,
            LocalDate expectedDeliveryDate,
            Instant placedAt,
            String trackingReference
    ) {
    }

    public record MonthlySpendPointDto(
            String periodKey,
            String periodLabel,
            BigDecimal confirmedOrderValue,
            BigDecimal paidAmount,
            int ordersCount
    ) {
    }

    public record BuyerFinancialSummaryDto(
            BigDecimal totalProcurementValue,
            BigDecimal amountPaid,
            BigDecimal amountRefunded,
            BigDecimal pendingPaymentAmount,
            int completedTransactionsCount,
            int pendingTransactionsCount,
            boolean paymentGatewayConfigured,
            String paymentGatewayMessage,
            String currency,
            List<MonthlySpendPointDto> monthlySpendSeries
    ) {
    }

    public record ProcurementActivityItemDto(
            String id,
            String eventType,
            String title,
            String description,
            Instant timestamp,
            String status,
            String targetHref
    ) {
    }

    public record BuyerDashboardOverviewResponse(
            BuyerContextDto buyerContext,
            BuyerKpisDto kpis,
            BuyerPipelineDto pipeline,
            List<RequirementSummaryItemDto> requirementsOverview,
            List<OfferSummaryItemDto> supplierOffers,
            List<RecommendedSupplyCardDto> recommendedSupplies,
            MarketIntelligenceDto marketIntelligence,
            List<BuyerOrderOverviewItemDto> activeOrders,
            List<BuyerOrderOverviewItemDto> upcomingDeliveries,
            BuyerFinancialSummaryDto financialSummary,
            List<ProcurementActivityItemDto> recentActivity
    ) {
    }
}
