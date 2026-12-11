package com.kisannexus.farmers.dto;

import com.kisannexus.common.enums.FarmingType;
import com.kisannexus.common.enums.MatchStatus;
import com.kisannexus.common.enums.OrderStatus;
import com.kisannexus.common.enums.QualityGrade;
import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.SupplyStatus;
import com.kisannexus.common.enums.VerificationStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record FarmerPortalOverviewResponse(
        FarmerProfileSummary farmer,
        KpiSummary kpis,
        SupplyPerformanceSummary supplySummary,
        OrderPerformanceSummary orderSummary,
        EarningsOverviewSummary earningsSummary,
        List<FarmerSupplyItem> supplies,
        List<FarmerOrderItem> orders,
        List<FarmerMatchItem> matches,
        List<FarmerActivityItem> recentActivity
) {
    public record FarmerProfileSummary(
            Long farmerId,
            Long userId,
            String fullName,
            String mobileNumber,
            boolean mobileVerified,
            String email,
            String location,
            BigDecimal farmSize,
            String farmSizeUnit,
            FarmingType farmingType,
            VerificationStatus verificationStatus,
            boolean profileCompleted,
            int profileCompletionPct,
            List<String> missingProfileFields,
            Instant memberSince
    ) {
    }

    public record KpiSummary(
            BigDecimal activeSupplyKg,
            int activeListingsCount,
            int pendingOrdersCount,
            int totalOrdersCount,
            BigDecimal deliveredQuantityKg,
            BigDecimal realizedEarnings,
            BigDecimal pendingReceivables,
            BigDecimal confirmedOrderValue,
            String currency
    ) {
    }

    public record SupplyPerformanceSummary(
            int totalListings,
            int activeListings,
            int reservedListings,
            int partiallyAllocatedListings,
            int soldListings,
            int cancelledListings,
            int expiredListings,
            int pendingVerificationCount,
            int missingPhotoListingsCount
    ) {
    }

    public record OrderPerformanceSummary(
            int totalOrders,
            int pendingOrders,
            int confirmedOrders,
            int inProgressOrders,
            int deliveredOrders,
            int cancelledOrders
    ) {
    }

    public record EarningsTrendPoint(
            String periodLabel,
            LocalDate periodDate,
            BigDecimal orderValue,
            BigDecimal realizedEarnings,
            BigDecimal pendingReceivables,
            int ordersCount
    ) {
    }

    public record EarningsOverviewSummary(
            BigDecimal realizedEarnings,
            BigDecimal pendingReceivables,
            BigDecimal confirmedOrderValue,
            BigDecimal completedSettlementsAmount,
            boolean settlementsSupported,
            String currency,
            List<EarningsTrendPoint> trendPoints
    ) {
    }

    public record FarmerSupplyItem(
            Long id,
            String productName,
            String category,
            BigDecimal quantityAvailable,
            BigDecimal quantityReserved,
            BigDecimal unreservedQuantity,
            QuantityUnit unit,
            BigDecimal expectedPricePerUnit,
            String currency,
            QualityGrade quality,
            String location,
            LocalDate harvestDate,
            LocalDate availableFrom,
            LocalDate availableUntil,
            SupplyStatus status,
            VerificationStatus verificationStatus,
            int imageCount,
            boolean expired,
            Instant createdAt
    ) {
    }

    public record FarmerOrderItem(
            Long orderId,
            String orderNumber,
            String productName,
            QualityGrade quality,
            BigDecimal quantity,
            QuantityUnit unit,
            BigDecimal unitPrice,
            BigDecimal amount,
            String currency,
            String buyerName,
            String buyerOrganization,
            String deliveryLocation,
            OrderStatus status,
            Instant placedAt,
            Instant deliveredAt
    ) {
    }

    public record FarmerMatchItem(
            Long id,
            Long supplyListingId,
            String productName,
            BigDecimal matchedQuantity,
            QuantityUnit unit,
            String buyerName,
            String buyerLocation,
            BigDecimal targetPricePerUnit,
            BigDecimal score,
            MatchStatus matchStatus,
            String explanation,
            Instant generatedAt
    ) {
    }

    public record FarmerActivityItem(
            String id,
            String eventType,
            String title,
            String description,
            String relatedEntityType,
            Long relatedEntityId,
            String routeHref,
            Instant occurredAt
    ) {
    }
}
