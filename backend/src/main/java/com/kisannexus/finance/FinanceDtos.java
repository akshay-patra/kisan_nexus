package com.kisannexus.finance;

import com.kisannexus.common.enums.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class FinanceDtos {

    private FinanceDtos() {
    }

    public record GatewayStatusDto(
            boolean configured,
            String provider,
            String message
    ) {
    }

    public record EarningsBreakdownPoint(
            String label,
            BigDecimal amount,
            int count
    ) {
    }

    public record FinancialActivityItemDto(
            Long id,
            String transactionReference,
            Long orderId,
            String orderNumber,
            String counterpartyName,
            FinancialTransactionCategory category,
            EntryDirection direction,
            BigDecimal amount,
            String currency,
            String description,
            String status,
            Instant createdAt
    ) {
    }

    public record EarningsOverviewDto(
            GatewayStatusDto gatewayStatus,
            BigDecimal totalOrderValue,
            BigDecimal grossFarmerEarnings,
            BigDecimal paymentsReceived,
            BigDecimal pendingPayments,
            BigDecimal availableForSettlement,
            BigDecimal settlementInProgress,
            BigDecimal successfullySettled,
            BigDecimal refundsAndDeductions,
            BigDecimal platformFeePercent,
            BigDecimal taxPercent,
            String currency,
            List<EarningsBreakdownPoint> monthlyTrend,
            List<EarningsBreakdownPoint> cropBreakdown,
            Map<String, Integer> paymentStatusDistribution,
            List<FinancialActivityItemDto> recentActivity
    ) {
    }

    public record PaymentDto(
            Long id,
            String paymentReference,
            Long orderId,
            String orderNumber,
            Long buyerId,
            String buyerName,
            Long farmerId,
            String farmerName,
            BigDecimal grossOrderAmount,
            BigDecimal paymentAmount,
            BigDecimal refundedAmount,
            String currency,
            String paymentMethod,
            String gatewayProvider,
            String gatewayOrderRef,
            String gatewayPaymentRef,
            PaymentStatus status,
            String failureReason,
            Instant initiatedAt,
            Instant verifiedAt,
            Instant createdAt
    ) {
    }

    public record InitiatePaymentRequest(
            @NotNull Long orderId,
            @Size(max = 40) String paymentMethod,
            @Size(max = 120) String idempotencyKey
    ) {
    }

    public record PayoutAccountDto(
            Long id,
            String accountHolderName,
            String bankName,
            String ifscCode,
            String accountNumberMasked,
            String accountNumberLast4,
            String upiIdMasked,
            PayoutVerificationStatus verificationStatus,
            String verificationNote,
            boolean primary,
            Instant verifiedAt,
            Instant createdAt,
            Instant updatedAt
    ) {
    }

    public record SavePayoutAccountRequest(
            @NotBlank @Size(max = 160) String accountHolderName,
            @NotBlank @Size(max = 160) String bankName,
            @NotBlank @Pattern(regexp = "^[A-Z]{4}0[A-Z0-9]{6}$", message = "Invalid IFSC code format") String ifscCode,
            @NotBlank @Pattern(regexp = "^[0-9]{9,18}$", message = "Account number must be 9-18 digits") String accountNumber,
            @Size(max = 120) String upiId
    ) {
    }

    public record SettlementItemDto(
            Long id,
            Long orderId,
            String orderNumber,
            Long paymentId,
            BigDecimal grossAmount,
            BigDecimal feeAmount,
            BigDecimal deductionAmount,
            BigDecimal netAmount
    ) {
    }

    public record SettlementDto(
            Long id,
            String settlementReference,
            Long farmerId,
            String periodLabel,
            BigDecimal grossAmount,
            BigDecimal platformFeeAmount,
            BigDecimal deductionAmount,
            BigDecimal adjustmentAmount,
            BigDecimal netPayableAmount,
            String currency,
            String payoutProvider,
            String payoutReference,
            SettlementStatus status,
            String failureReason,
            Instant initiatedAt,
            Instant completedAt,
            Instant createdAt,
            List<SettlementItemDto> items
    ) {
    }

    public record SettlementSummaryDto(
            GatewayStatusDto payoutGatewayStatus,
            BigDecimal totalEligibleAmount,
            BigDecimal awaitingSettlement,
            BigDecimal processingAmount,
            BigDecimal completedAmount,
            BigDecimal failedAmount,
            List<SettlementDto> settlements
    ) {
    }

    public record RequestSettlementRequest(
            @NotNull Long orderId,
            @Size(max = 80) String periodLabel,
            @Size(max = 120) String idempotencyKey
    ) {
    }

    public record InvoiceDto(
            Long id,
            String invoiceNumber,
            Long orderId,
            String orderNumber,
            Long paymentId,
            String documentType,
            String sellerName,
            String buyerName,
            BigDecimal grossAmount,
            BigDecimal feeAmount,
            BigDecimal taxAmount,
            BigDecimal totalAmount,
            String currency,
            String paymentStatus,
            Instant issuedAt
    ) {
    }

    public record RefundDto(
            Long id,
            String refundReference,
            Long paymentId,
            String paymentReference,
            Long orderId,
            String orderNumber,
            BigDecimal refundAmount,
            String currency,
            String reason,
            RefundStatus status,
            String providerRefundRef,
            String resolutionNote,
            Instant resolvedAt,
            Instant createdAt
    ) {
    }

    public record CreateRefundRequest(
            @NotNull Long paymentId,
            @NotNull @DecimalMin("0.01") BigDecimal refundAmount,
            @NotBlank @Size(max = 500) String reason,
            @Size(max = 120) String idempotencyKey
    ) {
    }

    public record AdminRefundDecisionRequest(
            @NotNull RefundStatus status,
            @Size(max = 120) String providerRefundRef,
            @NotBlank @Size(max = 500) String resolutionNote
    ) {
    }

    public record FinancialDisputeDto(
            Long id,
            String disputeReference,
            Long orderId,
            String orderNumber,
            Long paymentId,
            String raisedByRole,
            String raisedByName,
            String subject,
            String description,
            BigDecimal disputedAmount,
            FinancialDisputeStatus status,
            String resolutionNote,
            Instant resolvedAt,
            Instant createdAt
    ) {
    }

    public record CreateFinancialDisputeRequest(
            @NotNull Long orderId,
            Long paymentId,
            @NotBlank @Size(max = 200) String subject,
            @NotBlank @Size(max = 1500) String description,
            BigDecimal disputedAmount
    ) {
    }

    public record AdminDisputeDecisionRequest(
            @NotNull FinancialDisputeStatus status,
            @NotBlank @Size(max = 1000) String resolutionNote
    ) {
    }

    public record PlatformFeeConfigDto(
            Long id,
            String configKey,
            BigDecimal platformFeePercent,
            BigDecimal taxPercent,
            Integer settlementHoldDays,
            boolean active,
            String notes,
            Instant updatedAt
    ) {
    }

    public record UpdatePlatformFeeConfigRequest(
            @NotNull @DecimalMin("0.00") @DecimalMax("50.00") BigDecimal platformFeePercent,
            @NotNull @DecimalMin("0.00") @DecimalMax("50.00") BigDecimal taxPercent,
            @NotNull @Min(0) @Max(90) Integer settlementHoldDays,
            @Size(max = 500) String notes
    ) {
    }

    public record AdminSettlementUpdateRequest(
            @NotNull SettlementStatus status,
            @Size(max = 120) String payoutReference,
            @Size(max = 500) String failureReason
    ) {
    }

    public record AdminPayoutVerifyRequest(
            @NotNull PayoutVerificationStatus status,
            @Size(max = 500) String note
    ) {
    }

    public record PaymentWebhookRequest(
            @NotBlank String provider,
            @NotBlank String eventId,
            @NotBlank String eventType,
            @NotBlank String paymentReference,
            String gatewayPaymentRef,
            @NotNull PaymentStatus status,
            String failureReason
    ) {
    }

    public record TransactionPageDto(
            List<FinancialActivityItemDto> items,
            int page,
            int size,
            long totalElements,
            int totalPages
    ) {
    }
}
