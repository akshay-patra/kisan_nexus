package com.kisannexus.communication;

import com.kisannexus.common.enums.ConversationStatus;
import com.kisannexus.common.enums.DeactivationRequestStatus;
import com.kisannexus.common.enums.SupportTicketStatus;
import jakarta.validation.constraints.*;

import java.time.Instant;
import java.util.List;

public final class Stage9Dtos {

    private Stage9Dtos() {
    }

    public record NotificationDto(
            Long id,
            String notificationType,
            String category,
            String title,
            String body,
            String relatedRoute,
            Instant readAt,
            Instant archivedAt,
            Instant createdAt
    ) {
    }

    public record NotificationFeedDto(
            long unreadCount,
            List<NotificationDto> items
    ) {
    }

    public record NotificationPreferenceDto(
            boolean inAppEnabled,
            boolean emailEnabled,
            boolean smsEnabled,
            boolean pushEnabled,
            boolean buyerInquiriesEnabled,
            boolean negotiationsEnabled,
            boolean ordersEnabled,
            boolean deliveryUpdatesEnabled,
            boolean paymentUpdatesEnabled,
            boolean settlementUpdatesEnabled,
            boolean supplyVerificationEnabled,
            boolean supportTicketsEnabled,
            boolean announcementsEnabled,
            boolean smsProviderConfigured,
            boolean pushProviderConfigured
    ) {
    }

    public record UpdateNotificationPreferenceRequest(
            boolean inAppEnabled,
            boolean emailEnabled,
            boolean smsEnabled,
            boolean pushEnabled,
            boolean buyerInquiriesEnabled,
            boolean negotiationsEnabled,
            boolean ordersEnabled,
            boolean deliveryUpdatesEnabled,
            boolean paymentUpdatesEnabled,
            boolean settlementUpdatesEnabled,
            boolean supplyVerificationEnabled,
            boolean supportTicketsEnabled,
            boolean announcementsEnabled
    ) {
    }

    public record ConversationMessageDto(
            Long id,
            Long conversationId,
            Long senderUserId,
            String senderName,
            String senderRole,
            String body,
            String attachmentName,
            boolean hasAttachment,
            Instant readAt,
            boolean reported,
            Instant createdAt
    ) {
    }

    public record ConversationDto(
            Long id,
            String conversationReference,
            Long farmerId,
            String farmerName,
            Long buyerId,
            String buyerName,
            Long supplyListingId,
            Long orderId,
            String subject,
            ConversationStatus status,
            String lastMessagePreview,
            Instant lastMessageAt,
            long unreadCount,
            List<ConversationMessageDto> messages
    ) {
    }

    public record StartConversationRequest(
            @NotNull Long counterpartyId,
            Long supplyListingId,
            Long orderId,
            @Size(max = 200) String subject
    ) {
    }

    public record SendMessageRequest(
            @NotBlank @Size(max = 2000) String body,
            @Size(max = 120) String idempotencyKey
    ) {
    }

    public record ReportMessageRequest(
            @NotBlank @Size(max = 500) String reason
    ) {
    }

    public record FaqDto(
            Long id,
            String category,
            String question,
            String answer,
            int helpfulCount,
            int notHelpfulCount,
            int viewCount
    ) {
    }

    public record AdminFaqRequest(
            @NotBlank @Size(max = 80) String category,
            @NotBlank @Size(max = 400) String question,
            @NotBlank @Size(max = 3000) String answer,
            boolean published
    ) {
    }

    public record SupportTicketMessageDto(
            Long id,
            String senderName,
            String senderRole,
            String message,
            String attachmentName,
            boolean hasAttachment,
            Instant createdAt
    ) {
    }

    public record SupportTicketDto(
            Long id,
            String ticketReference,
            String userRole,
            String category,
            String relatedModule,
            Long relatedOrderId,
            String subject,
            String description,
            SupportTicketStatus status,
            String resolutionNotes,
            Instant createdAt,
            Instant updatedAt,
            List<SupportTicketMessageDto> messages
    ) {
    }

    public record CreateTicketRequest(
            @NotBlank @Size(max = 48) String category,
            @Size(max = 80) String relatedModule,
            Long relatedOrderId,
            @NotBlank @Size(max = 200) String subject,
            @NotBlank @Size(max = 2000) String description
    ) {
    }

    public record ReplyTicketRequest(
            @NotBlank @Size(max = 2000) String message
    ) {
    }

    public record AdminTicketUpdateRequest(
            @NotNull SupportTicketStatus status,
            @Size(max = 1000) String resolutionNotes,
            @Size(max = 2000) String replyMessage
    ) {
    }

    public record UnifiedComplaintDto(
            String sourceType,
            Long sourceId,
            String reference,
            Long orderId,
            String orderNumber,
            String category,
            String subject,
            String description,
            String status,
            String resolutionNote,
            Instant createdAt
    ) {
    }

    public record UserPreferenceDto(
            String preferredLanguage,
            String dateFormat,
            String numberFormat,
            String currencyDisplay,
            String timezone,
            boolean profilePublic,
            boolean allowBuyerMessages,
            boolean highContrast,
            Instant updatedAt
    ) {
    }

    public record UpdateUserPreferenceRequest(
            @Size(max = 8) String preferredLanguage,
            @NotBlank @Size(max = 32) String dateFormat,
            @NotBlank @Size(max = 32) String numberFormat,
            @NotBlank @Size(max = 8) String currencyDisplay,
            @NotBlank @Size(max = 64) String timezone,
            boolean profilePublic,
            boolean allowBuyerMessages,
            boolean highContrast
    ) {
    }

    public record ActiveSessionDto(
            Long id,
            String role,
            String userAgent,
            String ipAddress,
            Instant createdAt,
            Instant lastUsedAt,
            Instant expiresAt,
            boolean active
    ) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 12, max = 72) String newPassword
    ) {
    }

    public record DeactivationRequestDto(
            Long id,
            String reason,
            DeactivationRequestStatus status,
            String reviewNote,
            Instant createdAt
    ) {
    }

    public record CreateDeactivationRequest(
            @NotBlank @Size(max = 1000) String reason,
            @NotBlank String currentPassword
    ) {
    }
}
