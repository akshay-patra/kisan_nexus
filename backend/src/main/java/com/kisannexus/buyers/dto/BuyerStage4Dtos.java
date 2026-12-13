package com.kisannexus.buyers.dto;

import com.kisannexus.common.enums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class BuyerStage4Dtos {

    private BuyerStage4Dtos() {
    }

    public record ProfileSectionCompletion(
            String sectionKey,
            String label,
            int earnedPoints,
            int maxPoints,
            boolean completed
    ) {
    }

    public record BuyerFullProfileDto(
            Long buyerId,
            Long roleAccountId,
            Long userId,
            String accountHolderName,
            String organizationName,
            String tradeName,
            BuyerType buyerType,
            String businessCategory,
            String businessDescription,
            Integer yearEstablished,
            String websiteUrl,
            String registrationNumber,
            String taxId,
            String primaryContactName,
            String contactDesignation,
            String email,
            boolean emailVerified,
            String mobileNumber,
            boolean mobileVerified,
            String businessPhone,
            String alternateContact,
            String communicationPreference,
            String preferredLanguage,
            String registeredLocation,
            String operationalLocation,
            String deliveryLocation,
            String billingAddress,
            String preferredVarieties,
            BigDecimal minOrderQuantity,
            BigDecimal maxOrderQuantity,
            QuantityUnit quantityUnit,
            QualityGrade expectedQuality,
            String purchasingFrequency,
            String deliveryPreference,
            boolean profilePublic,
            boolean hasLogo,
            VerificationStatus verificationStatus,
            IdentityStatus accountStatus,
            RoleStatus roleStatus,
            Instant memberSince,
            Instant updatedAt,
            boolean profileCompleted,
            int profileCompletionPct,
            List<String> missingProfileFields,
            List<ProfileSectionCompletion> completionBreakdown,
            boolean multiUserStaffSupported,
            String multiUserStaffNote
    ) {
    }

    public record UpdateBuyerBusinessInfoRequest(
            @NotBlank(message = "Legal business name is required")
            @Size(min = 2, max = 150)
            String organizationName,
            @Size(max = 150)
            String tradeName,
            @NotNull(message = "Business type is required")
            BuyerType buyerType,
            @Size(max = 80)
            String businessCategory,
            @Size(max = 1000)
            String businessDescription,
            @Min(1900) @Max(2100)
            Integer yearEstablished,
            @Size(max = 300)
            String websiteUrl,
            @Size(max = 120)
            String registrationNumber,
            @Size(max = 60)
            String taxId,
            @Size(max = 300)
            String preferredVarieties,
            @DecimalMin("0.001")
            BigDecimal minOrderQuantity,
            @DecimalMin("0.001")
            BigDecimal maxOrderQuantity,
            QuantityUnit quantityUnit,
            QualityGrade expectedQuality,
            @Size(max = 60)
            String purchasingFrequency,
            @Size(max = 40)
            String deliveryPreference,
            Boolean profilePublic
    ) {
    }

    public record UpdateBuyerContactRequest(
            @NotBlank(message = "Primary contact person is required")
            @Size(min = 2, max = 150)
            String primaryContactName,
            @Size(max = 120)
            String contactDesignation,
            @Email(message = "Please enter a valid email address")
            @Size(max = 255)
            String email,
            @Pattern(regexp = "^$|^[+]?[0-9\\s-]{10,20}$", message = "Invalid business phone number")
            String businessPhone,
            @Size(max = 150)
            String alternateContact,
            @Size(max = 40)
            String communicationPreference,
            @Size(max = 10)
            String preferredLanguage
    ) {
    }

    public record UpdateBuyerLocationRequest(
            @Size(max = 255)
            String registeredLocation,
            @Size(max = 255)
            String operationalLocation,
            @Size(max = 500)
            String deliveryLocation,
            @Size(max = 500)
            String billingAddress
    ) {
    }

    public record BuyerDocumentDto(
            Long id,
            VerificationDocumentType documentType,
            String documentCategory,
            String documentName,
            String originalFileName,
            String contentType,
            Long fileSizeBytes,
            VerificationStatus reviewStatus,
            String rejectionReason,
            LocalDate expiryDate,
            boolean expired,
            Long replacedById,
            Instant uploadedAt,
            Instant updatedAt
    ) {
    }

    public record VerificationChecklistItemDto(
            VerificationDocumentType documentType,
            String label,
            boolean recommended,
            boolean uploaded,
            String uiStatus,
            Long latestDocumentId,
            String rejectionReason
    ) {
    }

    public record VerificationHistoryEventDto(
            Long auditId,
            String action,
            String actorName,
            String metadataJson,
            Instant occurredAt
    ) {
    }

    public record BuyerVerificationOverviewDto(
            VerificationStatus overallVerificationStatus,
            BuyerType buyerType,
            String overallUiStatus,
            int uploadedDocumentsCount,
            int verifiedDocumentsCount,
            int rejectedOrResubmitCount,
            List<VerificationChecklistItemDto> checklist,
            List<BuyerDocumentDto> documents,
            List<VerificationHistoryEventDto> history
    ) {
    }

    public record BuyerDeliveryAddressDto(
            Long id,
            String label,
            String contactPerson,
            String phoneNumber,
            String buildingPremises,
            String streetLocality,
            String cityTownVillage,
            String district,
            String state,
            String pinCode,
            String country,
            String deliveryInstructions,
            boolean isDefault,
            boolean referencedByOrders,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record DeliveryAddressUpsertRequest(
            @NotBlank(message = "Address label is required")
            @Size(max = 80)
            String label,
            @NotBlank(message = "Contact person is required")
            @Size(max = 150)
            String contactPerson,
            @NotBlank(message = "Phone number is required")
            @Pattern(regexp = "^[+]?[0-9\\s-]{10,20}$", message = "Invalid phone number")
            String phoneNumber,
            @Size(max = 200)
            String buildingPremises,
            @Size(max = 200)
            String streetLocality,
            @NotBlank(message = "Village, town or city is required")
            @Size(max = 120)
            String cityTownVillage,
            @Size(max = 120)
            String district,
            @NotBlank(message = "State is required")
            @Size(max = 120)
            String state,
            @NotBlank(message = "PIN code is required")
            @Pattern(regexp = "^[0-9]{6}$", message = "PIN code must be 6 digits")
            String pinCode,
            @Size(max = 80)
            String country,
            @Size(max = 500)
            String deliveryInstructions,
            boolean isDefault
    ) {
    }

    public record AdminBuyerVerificationDecisionRequest(
            @NotNull VerificationStatus decision,
            @Size(max = 500) String reason
    ) {
    }
}
