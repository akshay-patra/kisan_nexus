package com.kisannexus.farmers.dto;

import com.kisannexus.common.enums.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class FarmerStage6Dtos {

    private FarmerStage6Dtos() {
    }

    public record BuyerCropPrefDto(
            Long id,
            Long productId,
            String cropName,
            String preferredVariety,
            QualityGrade preferredQuality,
            BigDecimal minQuantity,
            BigDecimal maxQuantity,
            QuantityUnit unit
    ) {
    }

    public record PublicBuyerCardDto(
            Long buyerId,
            String displayName,
            BuyerType buyerCategory,
            VerificationStatus verificationStatus,
            String registeredLocation,
            String businessDescription,
            List<String> requiredCrops,
            String preferredVarieties,
            int activeRequirementsCount,
            String connectionStatus,
            Long connectionId,
            List<BuyerCropPrefDto> cropPreferences
    ) {
    }

    public record PublicRequirementSummaryItemDto(
            Long requirementId,
            Long buyerId,
            String buyerDisplayName,
            BuyerType buyerCategory,
            VerificationStatus buyerVerificationStatus,
            Long productId,
            String cropName,
            String cropCategory,
            String varietyPreference,
            BigDecimal requestedQuantity,
            QuantityUnit unit,
            BigDecimal targetPricePerUnit,
            String currency,
            QualityGrade minQuality,
            QualityGrade maxQuality,
            String packagingRequirements,
            String deliveryLocation,
            String deliveryOrPickupMode,
            LocalDate requiredBy,
            String deliveryWindow,
            LocalDate expiresAt,
            RequirementStatus status,
            String effectiveStatus,
            boolean expired,
            String connectionStatus,
            Double farmerBestMatchScore,
            Long farmerBestMatchId,
            MatchTier farmerBestMatchTier
    ) {
    }

    public record PublicBuyerDetailDto(
            Long buyerId,
            String displayName,
            BuyerType buyerCategory,
            VerificationStatus verificationStatus,
            String registeredLocation,
            String businessDescription,
            String preferredVarieties,
            BigDecimal minOrderQuantity,
            BigDecimal maxOrderQuantity,
            QuantityUnit quantityUnit,
            QualityGrade expectedQuality,
            String purchasingFrequency,
            String deliveryPreference,
            String connectionStatus,
            Long connectionId,
            List<BuyerCropPrefDto> cropPreferences,
            List<PublicRequirementSummaryItemDto> activeRequirements
    ) {
    }

    public record BuyerDirectorySummaryDto(
            int totalBuyers,
            int verifiedBuyers,
            int connectedBuyers,
            List<String> categoriesAvailable
    ) {
    }

    public record DiscoverBuyersResponse(
            BuyerDirectorySummaryDto summary,
            List<PublicBuyerCardDto> buyers,
            int totalCount,
            int page,
            int pageSize,
            int totalPages
    ) {
    }

    public record RequirementsOverviewSummaryDto(
            int openRequirements,
            int matchingFarmerCropsCount,
            BigDecimal totalOpenDemandKg,
            int upcomingDeliveryWithin7Days
    ) {
    }

    public record ExploreRequirementsResponse(
            RequirementsOverviewSummaryDto summary,
            List<PublicRequirementSummaryItemDto> requirements,
            int totalCount,
            int page,
            int pageSize,
            int totalPages
    ) {
    }

    public record EligibleSupplyOptionDto(
            Long supplyId,
            Long productId,
            String productName,
            String cropName,
            String cropVariety,
            BigDecimal remainingQuantity,
            QuantityUnit unit,
            BigDecimal expectedPricePerUnit,
            String currency,
            QualityGrade quality,
            String location,
            SupplyEvidenceStatus verificationStatus,
            LocalDate availableFrom,
            LocalDate availableUntil
    ) {
    }

    public record RequirementDetailResponse(
            PublicRequirementSummaryItemDto requirement,
            PublicBuyerDetailDto buyer,
            List<EligibleSupplyOptionDto> eligibleSupplies,
            List<SmartMatchDto> existingMatches
    ) {
    }

    public record MatchFactorResultDto(
            String factor,
            int weight,
            double earnedScore,
            String status,
            String detail
    ) {
    }

    public record SmartMatchDto(
            Long matchId,
            Long requirementId,
            Long supplyListingId,
            String cropName,
            String supplyVariety,
            BigDecimal supplyRemainingQuantity,
            QuantityUnit supplyUnit,
            BigDecimal supplyPricePerUnit,
            String supplyCurrency,
            QualityGrade supplyQuality,
            String supplyLocation,
            SupplyEvidenceStatus supplyVerificationStatus,
            Long buyerId,
            String buyerDisplayName,
            BuyerType buyerCategory,
            VerificationStatus buyerVerificationStatus,
            BigDecimal requirementQuantity,
            QuantityUnit requirementUnit,
            BigDecimal requirementPricePerUnit,
            String requirementCurrency,
            QualityGrade requirementMinQuality,
            QualityGrade requirementMaxQuality,
            String requirementDeliveryLocation,
            LocalDate requirementRequiredBy,
            String varietyPreference,
            String deliveryOrPickupMode,
            BigDecimal score,
            MatchTier matchTier,
            MatchStatus matchStatus,
            List<MatchFactorResultDto> factors,
            List<String> missingFields,
            List<String> recommendedNextActions,
            String explanationSummary,
            Long existingInquiryId,
            String connectionStatus,
            Instant generatedAt,
            Instant updatedAt
    ) {
    }

    public record MatchingSummaryDto(
            int totalOpportunities,
            int strongMatches,
            int goodMatches,
            int partialMatches,
            int notSuitableMatches,
            int eligibleSuppliesCount,
            int openRequirementsCount
    ) {
    }

    public record SmartMatchingDashboardResponse(
            MatchingSummaryDto summary,
            Map<String, Integer> weights,
            Map<String, Double> thresholds,
            List<SmartMatchDto> matches,
            List<MatchActivityDto> recentActivity
    ) {
    }

    public record MatchActivityDto(
            Long matchId,
            String cropName,
            String buyerDisplayName,
            MatchTier matchTier,
            BigDecimal score,
            Instant timestamp
    ) {
    }

    public record MatchDetailResponse(
            SmartMatchDto match,
            PublicBuyerDetailDto buyer,
            PublicRequirementSummaryItemDto requirement,
            EligibleSupplyOptionDto supply
    ) {
    }

    public record InquiryMessageDto(
            Long id,
            Long senderUserId,
            String senderName,
            String senderRole,
            String body,
            Instant deliveredAt,
            Instant createdAt
    ) {
    }

    public record BuyerInquiryDto(
            Long inquiryId,
            Long buyerId,
            String buyerDisplayName,
            BuyerType buyerCategory,
            Long farmerId,
            String farmerName,
            Long requirementId,
            Long supplyListingId,
            String cropName,
            String cropVariety,
            BigDecimal proposedQuantity,
            QuantityUnit unit,
            BigDecimal proposedPricePerUnit,
            String currency,
            String message,
            String buyerResponse,
            InquiryStatus status,
            Instant viewedAt,
            Instant respondedAt,
            Instant createdAt,
            Instant updatedAt,
            List<InquiryMessageDto> messages,
            InquirySupplySnapshotDto supplySnapshot
    ) {
    }

    public record InquirySupplySnapshotDto(
            BigDecimal remainingQuantity,
            QuantityUnit unit,
            BigDecimal listedPricePerUnit,
            QualityGrade quality,
            String approximateLocation,
            LocalDate availableFrom,
            LocalDate availableUntil,
            VerificationStatus supplierVerification,
            SupplyEvidenceStatus evidenceStatus,
            InspectionStatus inspectionStatus
    ) {
    }

    public record BuyerInquiryCreateRequest(
            @NotNull Long buyerId,
            Long requirementId,
            @NotNull Long supplyListingId,
            @NotNull @DecimalMin("0.001") BigDecimal proposedQuantity,
            @NotNull QuantityUnit unit,
            @DecimalMin("0.01") BigDecimal proposedPricePerUnit,
            @NotBlank @Size(max = 1200) String message
    ) {
    }

    public record InquiryMessageSendRequest(
            @NotBlank @Size(max = 1200) String body
    ) {
    }

    public record BuyerInquiryRespondRequest(
            @NotNull InquiryStatus status,
            @NotBlank @Size(max = 1200) String responseMessage
    ) {
    }

    public record BuyerConnectionDto(
            Long connectionId,
            Long buyerId,
            String buyerDisplayName,
            BuyerType buyerCategory,
            VerificationStatus buyerVerificationStatus,
            String registeredLocation,
            Long farmerId,
            String farmerName,
            ConnectionStatus status,
            String initiatedBy,
            String requestNote,
            String responseNote,
            Instant requestedAt,
            Instant respondedAt,
            Instant closedAt,
            Instant updatedAt
    ) {
    }

    public record BuyerConnectionCreateRequest(
            @NotNull Long buyerId,
            @Size(max = 500) String requestNote
    ) {
    }

    public record BuyerConnectionStatusUpdateRequest(
            @NotNull ConnectionStatus status,
            @Size(max = 500) String note
    ) {
    }
}
