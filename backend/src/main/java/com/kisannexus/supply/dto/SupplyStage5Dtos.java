package com.kisannexus.supply.dto;

import com.kisannexus.common.enums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class SupplyStage5Dtos {

    private SupplyStage5Dtos() {
    }

    public record SupplyOverviewSummary(
            int totalSupplies,
            int activeSupplies,
            int draftSupplies,
            int pendingVerificationSupplies,
            int pausedSupplies,
            int partiallySoldSupplies,
            int soldOutSupplies,
            int rejectedSupplies,
            int expiredSupplies
    ) {
    }

    public record TrustSignalsDto(
            boolean farmerAccountVerified,
            boolean cameraCaptureEvidenceRecorded,
            boolean locationEvidenceRecorded,
            boolean qualityPhysicallyInspected
    ) {
    }

    public record SupplyImageDto(
            Long id,
            String evidenceSource,
            String originalFileName,
            String contentType,
            Long fileSizeBytes,
            String sha256Hash,
            String captureSessionToken,
            Instant capturedAt,
            Instant createdAt,
            String fileEndpoint
    ) {
    }

    public record LocationEvidenceDto(
            Long id,
            String evidenceSource,
            BigDecimal latitude,
            BigDecimal longitude,
            Integer accuracyMeters,
            String plotReference,
            Instant deviceCapturedAt,
            Instant serverReceivedAt
    ) {
    }

    public record StatusHistoryDto(
            Long id,
            String fromStatus,
            String toStatus,
            String reason,
            Instant changedAt
    ) {
    }

    public record QualityInspectionDto(
            Long id,
            InspectionStatus inspectionStatus,
            QualityGrade gradeObserved,
            String notes,
            Instant inspectedAt,
            Instant createdAt
    ) {
    }

    public record AuditEventDto(
            Long id,
            String action,
            String metadataJson,
            Instant occurredAt
    ) {
    }

    public record SupplyDetailDto(
            Long id,
            Long farmerId,
            Long farmId,
            String farmName,
            Long cropId,
            String cropName,
            String cropVariety,
            String plotReference,
            Long productId,
            String productName,
            String productCategory,
            BigDecimal quantityAvailable,
            BigDecimal quantityReserved,
            BigDecimal remainingQuantity,
            QuantityUnit unit,
            BigDecimal expectedPricePerUnit,
            String currency,
            QualityGrade quality,
            String location,
            String packagingDetails,
            String description,
            LocalDate harvestDate,
            LocalDate availableFrom,
            LocalDate availableUntil,
            SupplyStatus status,
            String effectiveStatus,
            SupplyEvidenceStatus verificationStatus,
            InspectionStatus inspectionStatus,
            String evidenceRemarks,
            Instant verifiedAt,
            boolean expired,
            TrustSignalsDto trustSignals,
            List<SupplyImageDto> images,
            List<LocationEvidenceDto> locationEvidence,
            List<StatusHistoryDto> statusHistory,
            List<QualityInspectionDto> inspections,
            List<AuditEventDto> auditHistory,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record FarmerSupplyPortalListResponse(
            SupplyOverviewSummary summary,
            List<SupplyDetailDto> supplies,
            List<StatusHistoryDto> recentActivity
    ) {
    }

    public record SupplyStage5CreateRequest(
            Long cropId,
            Long farmId,
            Long productId,

            @Size(max = 150)
            String productName,

            @Size(max = 120)
            String cropVariety,

            @Size(max = 100)
            String plotReference,

            @NotNull(message = "Available quantity is required")
            @DecimalMin(value = "0.001", message = "Quantity must be positive")
            BigDecimal quantityAvailable,

            @NotNull(message = "Measurement unit is required")
            QuantityUnit unit,

            @NotNull(message = "Expected price per unit is required")
            @DecimalMin(value = "0.01", message = "Price must be positive")
            BigDecimal expectedPricePerUnit,

            @Size(max = 3)
            String currency,

            @NotNull(message = "Quality grade is required")
            QualityGrade quality,

            @Size(max = 500)
            String location,

            @Size(max = 250)
            String packagingDetails,

            @Size(max = 1500)
            String description,

            LocalDate harvestDate,
            LocalDate availableFrom,
            LocalDate availableUntil,
            boolean saveAsDraft
    ) {
    }

    public record SupplyStage5UpdateRequest(
            Long cropId,
            Long farmId,

            @Size(max = 120)
            String cropVariety,

            @Size(max = 100)
            String plotReference,

            @DecimalMin(value = "0.001", message = "Quantity must be positive")
            BigDecimal quantityAvailable,

            QuantityUnit unit,

            @DecimalMin(value = "0.01", message = "Price must be positive")
            BigDecimal expectedPricePerUnit,

            QualityGrade quality,

            @Size(max = 500)
            String location,

            @Size(max = 250)
            String packagingDetails,

            @Size(max = 1500)
            String description,

            LocalDate harvestDate,
            LocalDate availableFrom,
            LocalDate availableUntil
    ) {
    }

    public record SupplyStatusTransitionRequest(
            @NotNull(message = "Target status is required")
            SupplyStatus targetStatus,

            @Size(max = 500)
            String reason
    ) {
    }

    public record CaptureSessionCreateRequest(
            Long supplyListingId,
            Long farmId,
            Long cropId
    ) {
    }

    public record CaptureSessionDto(
            Long id,
            String sessionToken,
            String challengeNonce,
            Long supplyListingId,
            Long farmId,
            Long cropId,
            String status,
            Instant expiresAt,
            Instant submittedAt,
            Instant createdAt
    ) {
    }

    public record SubmitEvidenceResponse(
            SupplyDetailDto supply,
            CaptureSessionDto session,
            List<String> validationWarnings
    ) {
    }

    public record AdminVerificationDecisionRequest(
            @NotNull(message = "Verification status is required")
            SupplyEvidenceStatus verificationStatus,

            InspectionStatus inspectionStatus,
            QualityGrade gradeObserved,

            @Size(max = 500)
            String remarks
    ) {
    }
}
