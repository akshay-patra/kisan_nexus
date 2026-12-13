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

public final class FarmerStage7Dtos {

    private FarmerStage7Dtos() {
    }

    public record OfferHistoryEventDto(
            Long id,
            String actorRole,
            String actorName,
            OfferEventType eventType,
            BigDecimal proposedPricePerUnit,
            BigDecimal proposedQuantity,
            QuantityUnit unit,
            String deliveryTerms,
            String message,
            Instant createdAt
    ) {
    }

    public record OfferDto(
            Long offerId,
            String initiatedBy,
            Long buyerId,
            String buyerDisplayName,
            BuyerType buyerCategory,
            Long farmerId,
            String farmerName,
            Long supplyListingId,
            String cropName,
            String cropVariety,
            Long requirementId,
            BigDecimal supplyRemainingQuantity,
            QuantityUnit unit,
            BigDecimal originalAskingPrice,
            BigDecimal offeredPricePerUnit,
            BigDecimal offeredQuantity,
            BigDecimal currentProposedPrice,
            BigDecimal currentProposedQuantity,
            BigDecimal proposedTotalValue,
            String currency,
            String deliveryTerms,
            String pickupLocation,
            String buyerMessage,
            OfferStatus status,
            boolean expired,
            Instant expiresAt,
            Instant farmerAcceptedAt,
            Instant buyerAcceptedAt,
            Long createdOrderId,
            Instant createdAt,
            Instant updatedAt,
            List<OfferHistoryEventDto> history
    ) {
    }

    public record BidsOverviewSummaryDto(
            int totalReceivedOffers,
            int pendingOffers,
            int acceptedOffers,
            int rejectedOffers,
            int activeNegotiations,
            int expiredOffers,
            int sentOffers
    ) {
    }

    public record BidsOverviewResponse(
            BidsOverviewSummaryDto summary,
            List<OfferDto> receivedOffers,
            List<OfferDto> sentOffers,
            List<OfferDto> activeNegotiations,
            List<OfferHistoryEventDto> recentActivity
    ) {
    }

    public record BuyerCreateOfferRequest(
            @NotNull Long supplyListingId,
            Long requirementId,
            @NotNull @DecimalMin("0.001") BigDecimal offeredQuantity,
            @NotNull QuantityUnit unit,
            @NotNull @DecimalMin("0.01") BigDecimal offeredPricePerUnit,
            @Size(max = 500) String deliveryTerms,
            @Size(max = 500) String pickupLocation,
            @Size(max = 1200) String message,
            Instant expiresAt
    ) {
    }

    public record FarmerSubmitOfferRequest(
            @NotNull Long requirementId,
            @NotNull Long supplyListingId,
            @NotNull @DecimalMin("0.001") BigDecimal offeredQuantity,
            @NotNull QuantityUnit unit,
            @NotNull @DecimalMin("0.01") BigDecimal offeredPricePerUnit,
            @Size(max = 500) String deliveryTerms,
            @Size(max = 1200) String message,
            Instant expiresAt
    ) {
    }

    public record CounterOfferRequest(
            @NotNull @DecimalMin("0.01") BigDecimal proposedPricePerUnit,
            @DecimalMin("0.001") BigDecimal proposedQuantity,
            @Size(max = 500) String deliveryTerms,
            @NotBlank @Size(max = 1200) String message
    ) {
    }

    public record OfferDecisionRequest(
            @Size(max = 500) String note
    ) {
    }

    public record OrderItemDto(
            Long id,
            Long supplyListingId,
            String productName,
            QualityGrade qualityGrade,
            BigDecimal quantity,
            QuantityUnit unit,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {
    }

    public record OrderStatusHistoryDto(
            Long id,
            OrderStatus previousStatus,
            OrderStatus newStatus,
            String changedByName,
            String note,
            Instant changedAt
    ) {
    }

    public record OrderPreparationDto(
            Long id,
            Long orderId,
            BigDecimal confirmedQuantity,
            BigDecimal preparedQuantity,
            QuantityUnit unit,
            QualityGrade qualityGradeConfirmed,
            String packagingNotes,
            PreparationStatus preparationStatus,
            String remarks,
            Instant readyAt,
            Instant updatedAt
    ) {
    }

    public record ShipmentEventDto(
            Long id,
            ShipmentEventType eventType,
            Instant eventTime,
            String locationText,
            String description,
            String createdByName
    ) {
    }

    public record ShipmentDto(
            Long id,
            Long orderId,
            String trackingReference,
            ShipmentStatus shipmentStatus,
            PickupStatus pickupStatus,
            String origin,
            String destination,
            String collectionCentre,
            String pickupWindow,
            String pickupInstructions,
            String carrierName,
            String vehicleType,
            String vehicleNumber,
            Instant plannedPickupAt,
            Instant actualPickupAt,
            Instant estimatedDeliveryAt,
            Instant deliveredAt,
            Integer rescheduleCount,
            BigDecimal deliveredQuantity,
            BigDecimal quantityDiscrepancy,
            String deliveryRemarks,
            boolean hasDeliveryProof,
            Instant receiverConfirmedAt,
            List<ShipmentEventDto> events
    ) {
    }

    public record OrderIssueEventDto(
            Long id,
            String actorRole,
            String actorName,
            OrderIssueStatus status,
            String note,
            Instant createdAt
    ) {
    }

    public record OrderIssueDto(
            Long id,
            Long orderId,
            String orderNumber,
            String reportedByRole,
            String reportedByName,
            OrderIssueCategory category,
            String description,
            boolean hasEvidence,
            OrderIssueStatus status,
            String resolutionRemarks,
            Instant resolvedAt,
            Instant createdAt,
            Instant updatedAt,
            List<OrderIssueEventDto> events
    ) {
    }

    public record OrderDetailDto(
            Long orderId,
            String orderNumber,
            Long buyerId,
            String buyerDisplayName,
            BuyerType buyerCategory,
            Long sourceOfferId,
            Long requirementId,
            OrderStatus status,
            BigDecimal subtotal,
            BigDecimal logisticsFee,
            BigDecimal totalOrderValue,
            String currency,
            String deliveryAddressSnapshot,
            String deliveryTerms,
            String paymentTerms,
            String paymentStatus,
            LocalDate expectedPickupOrDeliveryDate,
            Instant placedAt,
            Instant confirmedAt,
            Instant deliveredAt,
            Instant completedAt,
            Instant cancelledAt,
            List<OrderItemDto> items,
            List<OrderStatusHistoryDto> timeline,
            OrderPreparationDto preparation,
            ShipmentDto shipment,
            List<OrderIssueDto> issues,
            List<OfferHistoryEventDto> negotiationHistory
    ) {
    }

    // Commented by agent, reason: 10D.6 include Stage 7 attentionRequired count (CANCELLATION_REQUESTED, DELIVERY_FAILED, DISPUTED, ON_HOLD) with backward-compatible constructor
    // public record OrdersOverviewSummaryDto(
    //         int totalOrders,
    //         int pendingConfirmation,
    //         int confirmed,
    //         int preparing,
    //         int pickupScheduled,
    //         int inTransit,
    //         int delivered,
    //         int completed,
    //         int cancelled
    // ) {}
    // End commented by agent
    public record OrdersOverviewSummaryDto(
            int totalOrders,
            int pendingConfirmation,
            int confirmed,
            int preparing,
            int pickupScheduled,
            int inTransit,
            int delivered,
            int completed,
            int cancelled,
            int attentionRequired
    ) {
        public OrdersOverviewSummaryDto(
                int totalOrders,
                int pendingConfirmation,
                int confirmed,
                int preparing,
                int pickupScheduled,
                int inTransit,
                int delivered,
                int completed,
                int cancelled
        ) {
            this(totalOrders, pendingConfirmation, confirmed, preparing, pickupScheduled,
                    inTransit, delivered, completed, cancelled, 0);
        }
    }

    public record OrdersDashboardResponse(
            OrdersOverviewSummaryDto summary,
            List<OrderDetailDto> orders
    ) {
    }

    public record UpdatePreparationRequest(
            @NotNull @DecimalMin("0.000") BigDecimal preparedQuantity,
            QualityGrade qualityGradeConfirmed,
            @Size(max = 500) String packagingNotes,
            @NotNull PreparationStatus preparationStatus,
            @Size(max = 1000) String remarks
    ) {
    }

    public record SchedulePickupRequest(
            @NotNull Instant plannedPickupAt,
            @NotBlank @Size(max = 120) String pickupWindow,
            @Size(max = 255) String collectionCentre,
            @Size(max = 500) String pickupInstructions,
            @Size(max = 150) String carrierName,
            @Size(max = 80) String vehicleType,
            @Size(max = 50) String vehicleNumber,
            Instant estimatedDeliveryAt
    ) {
    }

    public record DeliveryMilestoneRequest(
            @NotNull ShipmentEventType eventType,
            @Size(max = 255) String locationText,
            @Size(max = 500) String description,
            BigDecimal deliveredQuantity,
            @Size(max = 1000) String deliveryRemarks
    ) {
    }

    public record ConfirmDeliveryReceiptRequest(
            @NotNull @DecimalMin("0.001") BigDecimal deliveredQuantity,
            @Size(max = 1000) String deliveryRemarks
    ) {
    }

    public record OrderStatusUpdateRequest(
            @NotNull OrderStatus nextStatus,
            @Size(max = 500) String note
    ) {
    }

    public record CreateOrderIssueRequest(
            @NotNull OrderIssueCategory category,
            @NotBlank @Size(max = 1500) String description
    ) {
    }

    public record ResolveOrderIssueRequest(
            @NotNull OrderIssueStatus status,
            @NotBlank @Size(max = 1000) String resolutionRemarks
    ) {
    }
}
