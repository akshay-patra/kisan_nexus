package com.kisannexus.farmers.dto;

import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.SupplyStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record FarmerIntelligenceResponse(
        List<CropPerformanceItem> cropsSummary,
        List<StatusBucket> statusDistribution,
        List<ListingTimelineBucket> listingTimeline,
        SalesTrendsGroup earningsTrends,
        List<BuyerDemandItem> buyerDemand,
        List<CropDemandAggregate> demandByCrop,
        List<PriceComparisonItem> priceInsights,
        List<ForecastSignalItem> demandForecasts,
        boolean externalMarketPriceConnected,
        List<SmartRecommendationItem> recommendations,
        IntelligenceAlerts alerts
) {
    public record CropPerformanceItem(
            String productName,
            String category,
            BigDecimal listedKg,
            BigDecimal availableKg,
            BigDecimal committedKg,
            BigDecimal soldKg,
            int listingsCount,
            int ordersCount,
            BigDecimal realizedRevenue,
            BigDecimal confirmedOrderValue,
            BigDecimal avgListingPricePerKg,
            BigDecimal avgOrderPricePerKg,
            boolean hasHarvestRecord
    ) {
    }

    public record StatusBucket(
            SupplyStatus status,
            int count,
            BigDecimal quantityKg
    ) {
    }

    public record ListingTimelineBucket(
            String periodLabel,
            LocalDate periodStart,
            int listingsCount,
            BigDecimal listedKg,
            BigDecimal soldKg
    ) {
    }

    public record SalesTrendBucket(
            String periodLabel,
            LocalDate periodStart,
            BigDecimal orderValue,
            BigDecimal realizedEarnings,
            BigDecimal pendingReceivables,
            int ordersCount
    ) {
    }

    public record SalesTrendsGroup(
            List<SalesTrendBucket> weekly,
            List<SalesTrendBucket> monthly,
            List<SalesTrendBucket> yearly
    ) {
    }

    public record BuyerDemandItem(
            Long requirementId,
            String productName,
            String category,
            String buyerName,
            String buyerLocation,
            BigDecimal requestedQuantityKg,
            BigDecimal targetPricePerUnit,
            String currency,
            QualityGrade minQuality,
            LocalDate requiredBy,
            BigDecimal farmerMatchingSupplyKg,
            BigDecimal supplyGapKg
    ) {
    }

    public record CropDemandAggregate(
            String productName,
            BigDecimal totalRequestedKg,
            int openRequirementsCount,
            BigDecimal farmerAvailableKg,
            BigDecimal gapKg
    ) {
    }

    public record PriceComparisonItem(
            String productName,
            String location,
            BigDecimal farmerAvgListingPricePerKg,
            BigDecimal buyerAvgTargetPricePerKg,
            BigDecimal orderAvgRealizedPricePerKg,
            int listingSamples,
            int requirementSamples,
            Instant lastUpdated
    ) {
    }

    public record ForecastSignalItem(
            String productName,
            String geography,
            LocalDate forecastDate,
            int horizonDays,
            BigDecimal predictedQuantity,
            String unit,
            BigDecimal confidence,
            String modelName
    ) {
    }

    public record SmartRecommendationItem(
            String id,
            String ruleCode,
            String title,
            String explanation,
            String priority,
            String relatedLabel,
            String actionLabel,
            String actionHref
    ) {
    }

    public record IntelligenceAlerts(
            int expiredListingsCount,
            int missingPhotoListingsCount,
            boolean profileIncomplete,
            int pendingOrdersCount
    ) {
    }
}
