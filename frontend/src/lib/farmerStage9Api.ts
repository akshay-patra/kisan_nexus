import { apiClient, createIdempotencyKey } from "@/lib/api/apiClient";
import { downloadAuthenticatedAttachment } from "@/lib/api/fileDownload";

export interface NotificationDto {
  id: number;
  notificationType: string;
  category: string;
  title: string;
  body: string;
  relatedRoute: string | null;
  readAt: string | null;
  archivedAt: string | null;
  createdAt: string;
}

export interface NotificationFeedDto {
  unreadCount: number;
  items: NotificationDto[];
}

export interface NotificationPreferenceDto {
  inAppEnabled: boolean;
  emailEnabled: boolean;
  smsEnabled: boolean;
  pushEnabled: boolean;
  buyerInquiriesEnabled: boolean;
  negotiationsEnabled: boolean;
  ordersEnabled: boolean;
  deliveryUpdatesEnabled: boolean;
  paymentUpdatesEnabled: boolean;
  settlementUpdatesEnabled: boolean;
  supplyVerificationEnabled: boolean;
  supportTicketsEnabled: boolean;
  announcementsEnabled: boolean;
  smsProviderConfigured: boolean;
  pushProviderConfigured: boolean;
}

export interface ConversationMessageDto {
  id: number;
  conversationId: number;
  senderUserId: number;
  senderName: string;
  senderRole: string;
  body: string;
  attachmentName: string | null;
  hasAttachment: boolean;
  readAt: string | null;
  reported: boolean;
  createdAt: string;
}

export interface ConversationDto {
  id: number;
  conversationReference: string;
  farmerId: number;
  farmerName: string;
  buyerId: number;
  buyerName: string;
  supplyListingId: number | null;
  orderId: number | null;
  subject: string | null;
  status: "ACTIVE" | "ARCHIVED" | "BLOCKED";
  lastMessagePreview: string | null;
  lastMessageAt: string | null;
  unreadCount: number;
  messages: ConversationMessageDto[];
}

export interface FaqDto {
  id: number;
  category: string;
  question: string;
  answer: string;
  helpfulCount: number;
  notHelpfulCount: number;
  viewCount: number;
}

export interface SupportTicketMessageDto {
  id: number;
  senderName: string;
  senderRole: string;
  message: string;
  attachmentName: string | null;
  hasAttachment: boolean;
  createdAt: string;
}

export interface SupportTicketDto {
  id: number;
  ticketReference: string;
  userRole: string;
  category: string;
  relatedModule: string | null;
  relatedOrderId: number | null;
  subject: string;
  description: string;
  status:
    | "OPEN"
    | "ASSIGNED"
    | "IN_PROGRESS"
    | "WAITING_FOR_FARMER"
    | "RESOLVED"
    | "CLOSED"
    | "REOPENED";
  resolutionNotes: string | null;
  createdAt: string;
  updatedAt: string;
  messages: SupportTicketMessageDto[];
}

export interface UnifiedComplaintDto {
  sourceType: "ORDER_ISSUE" | "FINANCIAL_DISPUTE";
  sourceId: number;
  reference: string;
  orderId: number;
  orderNumber: string;
  category: string;
  subject: string;
  description: string;
  status: string;
  resolutionNote: string | null;
  createdAt: string;
}

export interface UserPreferenceDto {
  preferredLanguage: string;
  dateFormat: string;
  numberFormat: string;
  currencyDisplay: string;
  timezone: string;
  profilePublic: boolean;
  allowBuyerMessages: boolean;
  highContrast: boolean;
  updatedAt: string;
}

export interface ActiveSessionDto {
  id: number;
  role: string;
  userAgent: string | null;
  ipAddress: string | null;
  createdAt: string;
  lastUsedAt: string | null;
  expiresAt: string;
  active: boolean;
}

export interface DeactivationRequestDto {
  id: number;
  reason: string;
  status: "PENDING" | "APPROVED" | "REJECTED" | "CANCELLED";
  reviewNote: string | null;
  createdAt: string;
}

export function getFarmerNotifications(params?: {
  category?: string;
  unreadOnly?: boolean;
  includeArchived?: boolean;
}): Promise<NotificationFeedDto> {
  const sp = new URLSearchParams();
  if (params?.category) sp.set("category", params.category);
  if (params?.unreadOnly) sp.set("unreadOnly", "true");
  if (params?.includeArchived) sp.set("includeArchived", "true");
  const qs = sp.toString();
  return apiClient.request<NotificationFeedDto>(
    `/api/farmer/stage9/notifications${qs ? `?${qs}` : ""}`
  );
}

export function markNotificationRead(id: number): Promise<unknown> {
  return apiClient.request(`/api/notifications/${id}/read`, { method: "POST" });
}

export function markAllNotificationsRead(): Promise<unknown> {
  return apiClient.request("/api/notifications/read-all", { method: "POST" });
}

export function archiveNotification(id: number): Promise<NotificationDto> {
  return apiClient.request<NotificationDto>(`/api/farmer/stage9/notifications/${id}/archive`, {
    method: "POST",
  });
}

export function getNotificationPreferences(): Promise<NotificationPreferenceDto> {
  return apiClient.request<NotificationPreferenceDto>("/api/farmer/stage9/notification-preferences");
}

export function updateNotificationPreferences(
  payload: Omit<NotificationPreferenceDto, "smsProviderConfigured" | "pushProviderConfigured">
): Promise<NotificationPreferenceDto> {
  return apiClient.request<NotificationPreferenceDto>("/api/farmer/stage9/notification-preferences", {
    method: "PUT",
    body: payload,
  });
}

export function listFarmerConversations(includeArchived = false): Promise<ConversationDto[]> {
  return apiClient.request<ConversationDto[]>(
    `/api/farmer/stage9/conversations?includeArchived=${includeArchived}`
  );
}

export function startFarmerConversation(payload: {
  counterpartyId: number;
  supplyListingId?: number;
  orderId?: number;
  subject?: string;
}): Promise<ConversationDto> {
  return apiClient.request<ConversationDto>("/api/farmer/stage9/conversations", {
    method: "POST",
    body: payload,
  });
}

export function getFarmerConversation(id: number): Promise<ConversationDto> {
  return apiClient.request<ConversationDto>(`/api/farmer/stage9/conversations/${id}`);
}

export function sendFarmerMessage(
  id: number,
  body: string,
  attachment?: File | null,
  idempotencyKey?: string
): Promise<ConversationMessageDto> {
  const key = idempotencyKey?.trim() || createIdempotencyKey("msg");
  if (attachment) {
    const form = new FormData();
    form.append("body", body);
    form.append("idempotencyKey", key);
    form.append("attachment", attachment);
    return apiClient.request<ConversationMessageDto>(
      `/api/farmer/stage9/conversations/${id}/messages`,
      { method: "POST", body: form }
    );
  }
  return apiClient.request<ConversationMessageDto>(
    `/api/farmer/stage9/conversations/${id}/messages`,
    { method: "POST", body: { body, idempotencyKey: key } }
  );
}

export function archiveFarmerConversation(id: number): Promise<ConversationDto> {
  return apiClient.request<ConversationDto>(`/api/farmer/stage9/conversations/${id}/archive`, {
    method: "POST",
  });
}

export function reportConversationMessage(messageId: number, reason: string): Promise<unknown> {
  return apiClient.request(`/api/farmer/stage9/messages/${messageId}/report`, {
    method: "POST",
    body: { reason },
  });
}

export function listFaqs(q?: string, category?: string): Promise<FaqDto[]> {
  const sp = new URLSearchParams();
  if (q) sp.set("q", q);
  if (category) sp.set("category", category);
  const qs = sp.toString();
  return apiClient.request<FaqDto[]>(`/api/farmer/stage9/faqs${qs ? `?${qs}` : ""}`);
}

export function sendFaqFeedback(id: number, helpful: boolean): Promise<FaqDto> {
  return apiClient.request<FaqDto>(`/api/farmer/stage9/faqs/${id}/feedback?helpful=${helpful}`, {
    method: "POST",
  });
}

export function listFarmerTickets(): Promise<SupportTicketDto[]> {
  return apiClient.request<SupportTicketDto[]>("/api/farmer/stage9/tickets");
}

export function createFarmerTicket(payload: {
  category: string;
  relatedModule?: string;
  relatedOrderId?: number;
  subject: string;
  description: string;
}): Promise<SupportTicketDto> {
  return apiClient.request<SupportTicketDto>("/api/farmer/stage9/tickets", {
    method: "POST",
    body: payload,
  });
}

export function replyFarmerTicket(
  ticketId: number,
  message: string,
  attachment?: File | null
): Promise<SupportTicketDto> {
  if (attachment) {
    const form = new FormData();
    form.append("message", message);
    form.append("attachment", attachment);
    return apiClient.request<SupportTicketDto>(`/api/farmer/stage9/tickets/${ticketId}/reply`, {
      method: "POST",
      body: form,
    });
  }
  return apiClient.request<SupportTicketDto>(`/api/farmer/stage9/tickets/${ticketId}/reply`, {
    method: "POST",
    body: { message },
  });
}

export function downloadFarmerMessageAttachment(
  messageId: number,
  fallbackName?: string | null
): Promise<string> {
  return downloadAuthenticatedAttachment(
    `/api/farmer/stage9/messages/${messageId}/attachment`,
    fallbackName?.trim() || `message-attachment-${messageId}`
  );
}

export function downloadFarmerTicketAttachment(
  messageId: number,
  fallbackName?: string | null
): Promise<string> {
  return downloadAuthenticatedAttachment(
    `/api/farmer/stage9/tickets/messages/${messageId}/attachment`,
    fallbackName?.trim() || `ticket-attachment-${messageId}`
  );
}

export function listUnifiedComplaints(): Promise<UnifiedComplaintDto[]> {
  return apiClient.request<UnifiedComplaintDto[]>("/api/farmer/stage9/complaints");
}

export function getUserPreferences(): Promise<UserPreferenceDto> {
  return apiClient.request<UserPreferenceDto>("/api/farmer/stage9/preferences");
}

export function updateUserPreferences(
  payload: Omit<UserPreferenceDto, "updatedAt">
): Promise<UserPreferenceDto> {
  return apiClient.request<UserPreferenceDto>("/api/farmer/stage9/preferences", {
    method: "PUT",
    body: payload,
  });
}

export function listActiveSessions(): Promise<ActiveSessionDto[]> {
  return apiClient.request<ActiveSessionDto[]>("/api/farmer/stage9/security/sessions");
}

export function revokeSession(sessionId: number): Promise<unknown> {
  return apiClient.request(`/api/farmer/stage9/security/sessions/${sessionId}`, {
    method: "DELETE",
  });
}

export function revokeAllSessions(): Promise<unknown> {
  return apiClient.request("/api/farmer/stage9/security/sessions/revoke-all", {
    method: "POST",
  });
}

export function changeFarmerPassword(
  currentPassword: string,
  newPassword: string
): Promise<unknown> {
  return apiClient.request("/api/farmer/stage9/security/change-password", {
    method: "POST",
    body: { currentPassword, newPassword },
  });
}

export function listDeactivationRequests(): Promise<DeactivationRequestDto[]> {
  return apiClient.request<DeactivationRequestDto[]>(
    "/api/farmer/stage9/security/deactivation-requests"
  );
}

export function requestAccountDeactivation(
  reason: string,
  currentPassword: string
): Promise<DeactivationRequestDto> {
  return apiClient.request<DeactivationRequestDto>(
    "/api/farmer/stage9/security/deactivation-requests",
    { method: "POST", body: { reason, currentPassword } }
  );
}
