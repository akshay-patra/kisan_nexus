import { apiClient } from "@/lib/api/apiClient";
import type {
  CreateOrderIssuePayload,
  OrderDetailDto,
  OrderIssueDto,
  SchedulePickupPayload,
} from "@/lib/farmerStage7Api";

export interface BuyerConversationMessageDto {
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

export interface BuyerConversationDto {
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
  messages: BuyerConversationMessageDto[];
}

export interface BuyerSupportTicketMessageDto {
  id: number;
  senderName: string;
  senderRole: string;
  message: string;
  attachmentName: string | null;
  hasAttachment: boolean;
  createdAt: string;
}

export interface BuyerSupportTicketDto {
  id: number;
  ticketReference: string;
  userRole: string;
  category: string;
  relatedModule: string | null;
  relatedOrderId: number | null;
  subject: string;
  description: string;
  status: string;
  resolutionNotes: string | null;
  createdAt: string;
  updatedAt: string;
  messages: BuyerSupportTicketMessageDto[];
}

export interface BuyerComplaintDto {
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

export interface BuyerQuantityVerificationDto {
  id: number;
  orderItemId: number;
  productName: string;
  orderedQuantity: number;
  dispatchedQuantity: number | null;
  receivedQuantity: number;
  acceptedQuantity: number;
  rejectedQuantity: number;
  unit: string;
  notes: string | null;
  verifiedBy: string;
  source: string;
  hasEvidence: boolean;
  verifiedAt: string;
}

export interface BuyerQualityObservationDto {
  id: number;
  orderItemId: number;
  productName: string;
  expectedGrade: string | null;
  observedGrade: string | null;
  result: "NO_ISSUE" | "ISSUE_FOUND";
  visualCondition: string | null;
  moisturePercent: number | null;
  packagingCondition: string | null;
  notes: string | null;
  inspectedBy: string;
  source: string;
  hasEvidence: boolean;
  inspectedAt: string;
}

export interface BuyerReceiptRecordsDto {
  quantityVerifications: BuyerQuantityVerificationDto[];
  qualityInspections: BuyerQualityObservationDto[];
}

export function listBuyerConversations(includeArchived = false): Promise<BuyerConversationDto[]> {
  return apiClient.request<BuyerConversationDto[]>(
    `/api/buyer/stage9/conversations?includeArchived=${includeArchived}`
  );
}

export function startBuyerConversation(payload: {
  counterpartyId: number;
  supplyListingId?: number;
  orderId?: number;
  subject?: string;
}): Promise<BuyerConversationDto> {
  return apiClient.request<BuyerConversationDto>("/api/buyer/stage9/conversations", {
    method: "POST",
    body: payload,
  });
}

export function getBuyerConversation(id: number): Promise<BuyerConversationDto> {
  return apiClient.request<BuyerConversationDto>(`/api/buyer/stage9/conversations/${id}`);
}

export function sendBuyerMessage(
  id: number,
  body: string,
  attachment?: File | null
): Promise<BuyerConversationMessageDto> {
  if (attachment) {
    const form = new FormData();
    form.append("body", body);
    form.append("attachment", attachment);
    return apiClient.request<BuyerConversationMessageDto>(
      `/api/buyer/stage9/conversations/${id}/messages`,
      { method: "POST", body: form }
    );
  }
  return apiClient.request<BuyerConversationMessageDto>(
    `/api/buyer/stage9/conversations/${id}/messages`,
    { method: "POST", body: { body } }
  );
}

export function archiveBuyerConversation(id: number): Promise<BuyerConversationDto> {
  return apiClient.request<BuyerConversationDto>(
    `/api/buyer/stage9/conversations/${id}/archive`,
    { method: "POST" }
  );
}

export function reportBuyerMessage(messageId: number, reason: string): Promise<unknown> {
  return apiClient.request(`/api/buyer/stage9/messages/${messageId}/report`, {
    method: "POST",
    body: { reason },
  });
}

export function getBuyerMessageAttachment(messageId: number) {
  return apiClient.requestBlob(`/api/buyer/stage9/messages/${messageId}/attachment`);
}

export function listBuyerTickets(): Promise<BuyerSupportTicketDto[]> {
  return apiClient.request<BuyerSupportTicketDto[]>("/api/buyer/stage9/tickets");
}

export function createBuyerTicket(payload: {
  category: string;
  relatedModule?: string;
  relatedOrderId?: number;
  subject: string;
  description: string;
}): Promise<BuyerSupportTicketDto> {
  return apiClient.request<BuyerSupportTicketDto>("/api/buyer/stage9/tickets", {
    method: "POST",
    body: payload,
  });
}

export function replyBuyerTicket(id: number, message: string): Promise<BuyerSupportTicketDto> {
  return apiClient.request<BuyerSupportTicketDto>(`/api/buyer/stage9/tickets/${id}/reply`, {
    method: "POST",
    body: { message },
  });
}

export function listBuyerComplaints(): Promise<BuyerComplaintDto[]> {
  return apiClient.request<BuyerComplaintDto[]>("/api/buyer/stage9/complaints");
}

export function requestBuyerPickup(orderId: number, payload: SchedulePickupPayload): Promise<OrderDetailDto> {
  return apiClient.request<OrderDetailDto>(`/api/buyer/stage9/orders/${orderId}/pickup`, {
    method: "POST",
    body: payload,
  });
}

export function cancelBuyerPickup(orderId: number): Promise<OrderDetailDto> {
  return apiClient.request<OrderDetailDto>(`/api/buyer/stage9/orders/${orderId}/pickup/cancel`, {
    method: "POST",
  });
}

export function getBuyerReceiptRecords(orderId: number): Promise<BuyerReceiptRecordsDto> {
  return apiClient.request<BuyerReceiptRecordsDto>(`/api/buyer/stage9/orders/${orderId}/receipt`);
}

export function getBuyerQuantityEvidence(orderId: number, verificationId: number) {
  return apiClient.requestBlob(
    `/api/buyer/stage9/orders/${orderId}/quantity-verifications/${verificationId}/evidence`
  );
}

export function getBuyerQualityEvidence(orderId: number, inspectionId: number) {
  return apiClient.requestBlob(
    `/api/buyer/stage9/orders/${orderId}/quality-inspections/${inspectionId}/evidence`
  );
}

export function recordBuyerQuantityVerification(
  orderId: number,
  payload: {
    orderItemId: number;
    receivedQuantity: number;
    acceptedQuantity: number;
    rejectedQuantity: number;
    dispatchedQuantity?: number;
    notes?: string;
  },
  evidence?: File | null
): Promise<BuyerQuantityVerificationDto> {
  if (evidence) {
    const form = new FormData();
    Object.entries(payload).forEach(([key, value]) => {
      if (value !== undefined) form.append(key, String(value));
    });
    form.append("evidence", evidence);
    return apiClient.request<BuyerQuantityVerificationDto>(
      `/api/buyer/stage9/orders/${orderId}/quantity-verifications`,
      { method: "POST", body: form }
    );
  }
  return apiClient.request<BuyerQuantityVerificationDto>(
    `/api/buyer/stage9/orders/${orderId}/quantity-verifications`,
    { method: "POST", body: payload }
  );
}

export function recordBuyerQualityObservation(
  orderId: number,
  payload: {
    orderItemId: number;
    result: "NO_ISSUE" | "ISSUE_FOUND";
    observedGrade?: string;
    visualCondition?: string;
    moisturePercent?: number;
    packagingCondition?: string;
    notes?: string;
  },
  evidence?: File | null
): Promise<BuyerQualityObservationDto> {
  if (evidence) {
    const form = new FormData();
    Object.entries(payload).forEach(([key, value]) => {
      if (value !== undefined) form.append(key, String(value));
    });
    form.append("evidence", evidence);
    return apiClient.request<BuyerQualityObservationDto>(
      `/api/buyer/stage9/orders/${orderId}/quality-inspections`,
      { method: "POST", body: form }
    );
  }
  return apiClient.request<BuyerQualityObservationDto>(
    `/api/buyer/stage9/orders/${orderId}/quality-inspections`,
    { method: "POST", body: payload }
  );
}

export function reportBuyerOrderIssue(
  orderId: number,
  payload: CreateOrderIssuePayload,
  evidence?: File | null
): Promise<OrderIssueDto> {
  if (evidence) {
    const form = new FormData();
    form.append("category", payload.category);
    form.append("description", payload.description);
    form.append("evidenceFile", evidence);
    return apiClient.request<OrderIssueDto>(`/api/buyer/stage7/orders/${orderId}/issues`, {
      method: "POST",
      body: form,
    });
  }
  return apiClient.request<OrderIssueDto>(`/api/buyer/stage7/orders/${orderId}/issues`, {
    method: "POST",
    body: payload,
  });
}

export function getBuyerOrderIssueEvidence(issueId: number) {
  return apiClient.requestBlob(`/api/buyer/stage7/issues/${issueId}/evidence`);
}

export function listBuyerPreferredSuppliers(): Promise<BuyerPreferredSupplierDto[]> {
  return apiClient.request<BuyerPreferredSupplierDto[]>("/api/buyer/stage9/suppliers/preferred");
}

export interface BuyerPreferredSupplierDto {
  supplierId: number;
  name: string;
  approximateLocation: string | null;
  verificationStatus: string;
  savedAt: string;
}

export interface BuyerSupplierPerformanceDto {
  supplierId: number;
  name: string;
  totalOrders: number;
  completedOrders: number;
  cancelledOrders: number;
  onTimeDeliveries: number;
  lateDeliveries: number;
  qualityObservationsWithoutIssue: number;
  qualityObservationsWithIssue: number;
  quantityDiscrepancies: number;
  deliveryDataAvailable: boolean;
}

export function addBuyerPreferredSupplier(supplierId: number): Promise<BuyerPreferredSupplierDto> {
  return apiClient.request<BuyerPreferredSupplierDto>(
    `/api/buyer/stage9/suppliers/preferred/${supplierId}`,
    {
    method: "POST",
    }
  );
}

export function removeBuyerPreferredSupplier(supplierId: number): Promise<unknown> {
  return apiClient.request(`/api/buyer/stage9/suppliers/preferred/${supplierId}`, {
    method: "DELETE",
  });
}

export function getBuyerSupplierPerformance(params?: {
  from?: string;
  to?: string;
  crop?: string;
}): Promise<BuyerSupplierPerformanceDto[]> {
  const search = new URLSearchParams();
  if (params?.from) search.set("from", params.from);
  if (params?.to) search.set("to", params.to);
  if (params?.crop) search.set("crop", params.crop);
  const query = search.toString();
  return apiClient.request<BuyerSupplierPerformanceDto[]>(
    `/api/buyer/stage9/suppliers/performance${query ? `?${query}` : ""}`
  );
}
