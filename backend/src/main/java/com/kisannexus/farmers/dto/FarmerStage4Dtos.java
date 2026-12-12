package com.kisannexus.farmers.dto;

import com.kisannexus.common.enums.QuantityUnit;
import com.kisannexus.common.enums.VerificationDocumentType;
import com.kisannexus.common.enums.VerificationStatus;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class FarmerStage4Dtos {

    private FarmerStage4Dtos() {
    }

    public record ProfileSectionCompletion(
            String sectionKey,
            int completedFields,
            int totalFields,
            int completionPct,
            boolean complete,
            List<String> missingItems
    ) {
    }

    public record FarmSummaryMetrics(
            int totalFarms,
            int activeFarms,
            BigDecimal totalAreaAcres,
            BigDecimal cultivatedAreaAcres,
            BigDecimal ownedAreaAcres,
            BigDecimal leasedAreaAcres,
            BigDecimal sharedAreaAcres,
            int irrigatedFarmsCount
    ) {
    }

    public record FarmItemDto(
            Long id,
            String farmName,
            String farmAddress,
            String village,
            String taluka,
            String district,
            String state,
            String pinCode,
            BigDecimal totalArea,
            BigDecimal cultivatedArea,
            BigDecimal availableArea,
            String areaUnit,
            String ownershipType,
            String surveyNumber,
            String leaseDetails,
            BigDecimal latitude,
            BigDecimal longitude,
            Integer locationAccuracyMeters,
            Instant locationUpdatedAt,
            boolean irrigationAvailable,
            String waterSource,
            String irrigationType,
            String storageFacilities,
            String farmEquipment,
            boolean protectedCultivation,
            String infrastructureNotes,
            String registrationStatus,
            long linkedCropsCount,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record FarmListResponse(
            FarmSummaryMetrics summary,
            List<FarmItemDto> farms
    ) {
    }

    public record FarmUpsertRequest(
            @NotBlank(message = "Farm name is required")
            @Size(max = 150, message = "Farm name must not exceed 150 characters")
            String farmName,

            @Size(max = 500, message = "Farm address must not exceed 500 characters")
            String farmAddress,

            @Size(max = 120, message = "Village must not exceed 120 characters")
            String village,

            @Size(max = 120, message = "Taluka must not exceed 120 characters")
            String taluka,

            @Size(max = 120, message = "District must not exceed 120 characters")
            String district,

            @Size(max = 120, message = "State must not exceed 120 characters")
            String state,

            @Pattern(regexp = "^$|^[1-9][0-9]{5}$", message = "PIN code must be a valid 6-digit Indian PIN")
            String pinCode,

            @NotNull(message = "Total farm area is required")
            @DecimalMin(value = "0.01", message = "Total farm area must be positive")
            BigDecimal totalArea,

            @DecimalMin(value = "0.00", message = "Cultivated area cannot be negative")
            BigDecimal cultivatedArea,

            @DecimalMin(value = "0.00", message = "Available area cannot be negative")
            BigDecimal availableArea,

            @Size(max = 20, message = "Area unit must not exceed 20 characters")
            String areaUnit,

            @NotBlank(message = "Ownership or tenancy type is required")
            @Pattern(regexp = "^(OWNED|LEASED|SHARED_CULTIVATION|OTHER)$", message = "Invalid ownership type")
            String ownershipType,

            @Size(max = 100, message = "Survey number must not exceed 100 characters")
            String surveyNumber,

            @Size(max = 500, message = "Lease details must not exceed 500 characters")
            String leaseDetails,

            @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
            @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
            BigDecimal latitude,

            @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
            @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
            BigDecimal longitude,

            @Min(value = 1, message = "Location accuracy must be positive")
            @Max(value = 50000, message = "Location accuracy out of range")
            Integer locationAccuracyMeters,

            Boolean irrigationAvailable,

            @Size(max = 40)
            String waterSource,

            @Size(max = 40)
            String irrigationType,

            @Size(max = 300)
            String storageFacilities,

            @Size(max = 300)
            String farmEquipment,

            Boolean protectedCultivation,

            @Size(max = 500)
            String infrastructureNotes,

            @Pattern(regexp = "^$|(ACTIVE|INACTIVE)", message = "Registration status must be ACTIVE or INACTIVE")
            String registrationStatus
    ) {
    }

    public record FarmLocationUpdateRequest(
            @Size(max = 500)
            String farmAddress,
            @Size(max = 120)
            String village,
            @Size(max = 120)
            String taluka,
            @Size(max = 120)
            String district,
            @Size(max = 120)
            String state,
            @Pattern(regexp = "^$|^[1-9][0-9]{5}$", message = "PIN code must be a valid 6-digit Indian PIN")
            String pinCode,
            @DecimalMin(value = "-90.0", message = "Latitude must be >= -90")
            @DecimalMax(value = "90.0", message = "Latitude must be <= 90")
            BigDecimal latitude,
            @DecimalMin(value = "-180.0", message = "Longitude must be >= -180")
            @DecimalMax(value = "180.0", message = "Longitude must be <= 180")
            BigDecimal longitude,
            @Min(value = 1)
            @Max(value = 50000)
            Integer locationAccuracyMeters
    ) {
    }

    public record CultivationActivityDto(
            Long id,
            LocalDate activityDate,
            String activityType,
            String growthStage,
            String description,
            Instant createdAt
    ) {
    }

    public record FarmerCropDto(
            Long id,
            Long farmId,
            String farmName,
            Long productId,
            String cropName,
            String cropVariety,
            String plotReference,
            String season,
            BigDecimal cultivatedArea,
            String areaUnit,
            LocalDate sowingDate,
            LocalDate expectedHarvestDate,
            LocalDate actualHarvestDate,
            String growthStage,
            String cropStatus,
            String irrigationMethod,
            BigDecimal harvestedQuantity,
            QuantityUnit harvestQuantityUnit,
            String harvestStatus,
            String fertilizerNotes,
            String pestDiseaseNotes,
            String notes,
            List<CultivationActivityDto> activities,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record ProductCatalogOption(
            Long id,
            String name,
            String category
    ) {
    }

    public record CropSummaryMetrics(
            int totalCrops,
            int activeCrops,
            int plannedCrops,
            int harvestedOrCompletedCrops,
            int upcomingHarvestsCount
    ) {
    }

    public record FarmerCropListResponse(
            CropSummaryMetrics summary,
            List<FarmerCropDto> crops,
            List<ProductCatalogOption> productOptions
    ) {
    }

    public record CropUpsertRequest(
            Long farmId,
            Long productId,

            @NotBlank(message = "Crop name is required")
            @Size(max = 150, message = "Crop name must not exceed 150 characters")
            String cropName,

            @Size(max = 120)
            String cropVariety,

            @Size(max = 100)
            String plotReference,

            @NotBlank(message = "Cultivation season is required")
            @Pattern(regexp = "^(KHARIF|RABI|ZAID|PERENNIAL|ANNUAL)$", message = "Invalid cultivation season")
            String season,

            @DecimalMin(value = "0.01", message = "Cultivated area must be positive")
            BigDecimal cultivatedArea,

            @Size(max = 20)
            String areaUnit,

            LocalDate sowingDate,
            LocalDate expectedHarvestDate,
            LocalDate actualHarvestDate,

            @Pattern(regexp = "^$|(PLANNED|LAND_PREPARATION|SOWN|VEGETATIVE|FLOWERING|FRUITING|MATURITY|HARVESTED)", message = "Invalid growth stage")
            String growthStage,

            @Pattern(regexp = "^$|(PLANNED|ACTIVE|HARVESTED|COMPLETED|FAILED)", message = "Invalid crop status")
            String cropStatus,

            @Size(max = 60)
            String irrigationMethod,

            @DecimalMin(value = "0.00", message = "Harvested quantity cannot be negative")
            BigDecimal harvestedQuantity,

            QuantityUnit harvestQuantityUnit,

            @Pattern(regexp = "^$|(PENDING|PARTIAL|COMPLETED|NOT_HARVESTED)", message = "Invalid harvest status")
            String harvestStatus,

            @Size(max = 500)
            String fertilizerNotes,

            @Size(max = 500)
            String pestDiseaseNotes,

            @Size(max = 1000)
            String notes
    ) {
    }

    public record CultivationActivityRequest(
            @NotNull(message = "Activity date is required")
            LocalDate activityDate,

            @NotBlank(message = "Activity type is required")
            @Pattern(regexp = "^(SOWING|IRRIGATION|FERTILIZATION|PEST_OBSERVATION|WEEDING|INSPECTION|HARVEST|OTHER)$", message = "Invalid activity type")
            String activityType,

            @Pattern(regexp = "^$|(PLANNED|LAND_PREPARATION|SOWN|VEGETATIVE|FLOWERING|FRUITING|MATURITY|HARVESTED)", message = "Invalid growth stage")
            String growthStage,

            @NotBlank(message = "Activity description is required")
            @Size(max = 500, message = "Description must not exceed 500 characters")
            String description
    ) {
    }

    public record FarmerDocumentDto(
            Long id,
            VerificationDocumentType documentType,
            String documentCategory,
            String documentName,
            String originalFileName,
            String contentType,
            Long fileSizeBytes,
            LocalDate expiryDate,
            boolean expired,
            Long farmId,
            String farmName,
            VerificationStatus reviewStatus,
            String effectiveStatus,
            String rejectionReason,
            Instant reviewedAt,
            Instant uploadedAt,
            Instant updatedAt,
            Long replacedById,
            String downloadEndpoint
    ) {
    }

    public record DocumentCategoryStatus(
            String category,
            int totalDocuments,
            String summaryStatus
    ) {
    }

    public record FarmerDocumentListResponse(
            List<DocumentCategoryStatus> categorySummary,
            List<FarmerDocumentDto> documents
    ) {
    }
}
