import { apiClient } from "@/lib/api/apiClient";
import { downloadAuthenticatedAttachment } from "@/lib/api/fileDownload";

export type OfferStatus =
  | "PENDING"
  | "COUNTERED"
  | "ACCEPTED"
  | "REJECTED"
  | "WITHDRAWN"
  | "EXPIRED"
  | "CONVERTED_TO_ORDER";

export type OfferEventType =
  | "CREATED"
  | "COUNTER_OFFER"
  | "MESSAGE"
  | "ACCEPTED"
  | "REJECTED"
  | "WITHDRAWN"
  | "EXPIRED"
  | "ORDER_CREATED";

export type OrderStatus =
  | "PENDING"
  | "CONFIRMED"
  | "AGGREGATING"
  | "PREPARING"
  | "READY_FOR_PICKUP"
  | "PICKUP_SCHEDULED"
  | "PICKED_UP"
  | "IN_TRANSIT"
  | "DELIVERED"
  | "COMPLETED"
  | "CANCELLATION_REQUESTED"
  | "CANCELLED"
  | "DELIVERY_FAILED"
  | "DISPUTED"
  | "ON_HOLD";

export type PreparationStatus =
  | "NOT_STARTED"
  | "IN_PROGRESS"
  | "READY";

export type ShipmentStatus =
  | "PLANNED"
  | "PICKUP_SCHEDULED"
  | "IN_TRANSIT"
  | "DELIVERED"
  | "DELAYED"
  | "CANCELLED";

export type PickupStatus =
  | "REQUESTED"
  | "RESCHEDULE_REQUESTED"
  | "CONFIRMED"
  | "COMPLETED"
  | "CANCELLED";

export type ShipmentEventType =
  | "CREATED"
  | "PICKUP_SCHEDULED"
  | "PICKUP_REQUESTED"
  | "PICKUP_RESCHEDULE_REQUESTED"
  | "PICKUP_CONFIRMED"
  | "PICKUP_RESCHEDULED"
  | "PICKUP_CANCELLED"
  | "PICKUP_STARTED"
  | "PICKED_UP"
  | "IN_TRANSIT"
  | "ARRIVED_HUB"
  | "OUT_FOR_DELIVERY"
  | "DELIVERED"
  | "DELAY_REPORTED"
  | "CANCELLED";

export type OrderIssueCategory =
  | "MISSING_QUANTITY"
  | "DAMAGED_PRODUCE"
  | "QUALITY_MISMATCH"
  | "PICKUP_DELAY"
  | "DELIVERY_DELAY"
  | "INCORRECT_PRODUCT"
  | "CANCELLATION_REQUEST"
  | "OTHER";

export type QualityGrade = "A" | "B" | "C";

export type OrderIssueStatus =
  | "SUBMITTED"
  | "UNDER_REVIEW"
  | "AWAITING_RESPONSE"
  | "RESOLUTION_PROPOSED"
  | "RESOLVED"
  | "REJECTED"
  | "CLOSED";

export interface OfferHistoryEventDto {
  id: number;
  actorRole: string;
  actorName: string;
  eventType: OfferEventType;
  proposedPricePerUnit: number | null;
  proposedQuantity: number | null;
  unit: string | null;
  deliveryTerms: string | null;
  message: string | null;
  createdAt: string;
}

export interface OfferDto {
  offerId: number;
  initiatedBy: string;
  buyerId: number;
  buyerDisplayName: string;
  buyerCategory: string | null;
  farmerId: number;
  farmerName: string;
  supplyListingId: number;
  cropName: string;
  cropVariety: string | null;
  requirementId: number | null;
  supplyRemainingQuantity: number | null;
  unit: string;
  originalAskingPrice: number | null;
  offeredPricePerUnit: number;
  offeredQuantity: number;
  currentProposedPrice: number;
  currentProposedQuantity: number;
  proposedTotalValue: number;
  currency: string;
  deliveryTerms: string | null;
  pickupLocation: string | null;
  buyerMessage: string | null;
  status: OfferStatus;
  expired: boolean;
  expiresAt: string | null;
  farmerAcceptedAt: string | null;
  buyerAcceptedAt: string | null;
  createdOrderId: number | null;
  createdAt: string;
  updatedAt: string;
  history: OfferHistoryEventDto[];
}

export interface BidsOverviewSummaryDto {
  totalReceivedOffers: number;
  pendingOffers: number;
  acceptedOffers: number;
  rejectedOffers: number;
  activeNegotiations: number;
  expiredOffers: number;
  sentOffers: number;
}

export interface BidsOverviewResponse {
  summary: BidsOverviewSummaryDto;
  receivedOffers: OfferDto[];
  sentOffers: OfferDto[];
  activeNegotiations: OfferDto[];
  recentActivity: OfferHistoryEventDto[];
}

export interface OrderItemDto {
  id: number;
  supplyListingId: number | null;
  productName: string;
  qualityGrade: string | null;
  quantity: number;
  unit: string;
  unitPrice: number;
  lineTotal: number;
}

export interface OrderStatusHistoryDto {
  id: number;
  previousStatus: OrderStatus | null;
  newStatus: OrderStatus;
  changedByName: string;
  note: string | null;
  changedAt: string;
}

export interface OrderPreparationDto {
  id: number;
  orderId: number;
  confirmedQuantity: number;
  preparedQuantity: number;
  unit: string;
  qualityGradeConfirmed: string | null;
  packagingNotes: string | null;
  preparationStatus: PreparationStatus;
  remarks: string | null;
  readyAt: string | null;
  updatedAt: string;
}

export interface ShipmentEventDto {
  id: number;
  eventType: ShipmentEventType;
  eventTime: string;
  locationText: string | null;
  description: string | null;
  createdByName: string;
}

export interface ShipmentDto {
  id: number;
  orderId: number;
  trackingReference: string | null;
  shipmentStatus: ShipmentStatus;
  pickupStatus: PickupStatus | null;
  origin: string;
  destination: string;
  collectionCentre: string | null;
  pickupWindow: string | null;
  pickupInstructions: string | null;
  carrierName: string | null;
  vehicleType: string | null;
  vehicleNumber: string | null;
  plannedPickupAt: string | null;
  actualPickupAt: string | null;
  estimatedDeliveryAt: string | null;
  deliveredAt: string | null;
  rescheduleCount: number | null;
  deliveredQuantity: number | null;
  quantityDiscrepancy: number | null;
  deliveryRemarks: string | null;
  hasDeliveryProof: boolean;
  receiverConfirmedAt: string | null;
  events: ShipmentEventDto[];
}

export interface OrderIssueEventDto {
  id: number;
  actorRole: string;
  actorName: string;
  status: OrderIssueStatus;
  note: string | null;
  createdAt: string;
}

export interface OrderIssueDto {
  id: number;
  orderId: number;
  orderNumber: string;
  reportedByRole: string;
  reportedByName: string;
  category: OrderIssueCategory;
  description: string;
  hasEvidence: boolean;
  status: OrderIssueStatus;
  resolutionRemarks: string | null;
  resolvedAt: string | null;
  createdAt: string;
  updatedAt: string;
  events: OrderIssueEventDto[];
}

export interface OrderDetailDto {
  orderId: number;
  orderNumber: string;
  buyerId: number;
  buyerDisplayName: string;
  buyerCategory: string | null;
  sourceOfferId: number | null;
  requirementId: number | null;
  status: OrderStatus;
  subtotal: number;
  logisticsFee: number;
  totalOrderValue: number;
  currency: string;
  deliveryAddressSnapshot: string;
  deliveryTerms: string | null;
  paymentTerms: string | null;
  paymentStatus: string | null;
  expectedPickupOrDeliveryDate: string | null;
  placedAt: string;
  confirmedAt: string | null;
  deliveredAt: string | null;
  completedAt: string | null;
  cancelledAt: string | null;
  items: OrderItemDto[];
  timeline: OrderStatusHistoryDto[];
  preparation: OrderPreparationDto | null;
  shipment: ShipmentDto | null;
  issues: OrderIssueDto[];
  negotiationHistory: OfferHistoryEventDto[];
}

export interface OrdersOverviewSummaryDto {
  totalOrders: number;
  pendingConfirmation: number;
  confirmed: number;
  preparing: number;
  pickupScheduled: number;
  inTransit: number;
  delivered: number;
  completed: number;
  cancelled: number;
  attentionRequired?: number;
}

export interface OrdersDashboardResponse {
  summary: OrdersOverviewSummaryDto;
  orders: OrderDetailDto[];
}

export interface FarmerSubmitOfferPayload {
  requirementId: number;
  supplyListingId: number;
  offeredQuantity: number;
  unit: string;
  offeredPricePerUnit: number;
  deliveryTerms?: string;
  message?: string;
  expiresAt?: string;
}

export interface CounterOfferPayload {
  proposedPricePerUnit: number;
  proposedQuantity?: number;
  deliveryTerms?: string;
  message: string;
}

export interface OfferDecisionPayload {
  note?: string;
}

export interface UpdatePreparationPayload {
  preparedQuantity: number;
  qualityGradeConfirmed?: QualityGrade;
  packagingNotes?: string;
  preparationStatus: PreparationStatus;
  remarks?: string;
}

export interface SchedulePickupPayload {
  plannedPickupAt: string;
  pickupWindow: string;
  collectionCentre?: string;
  pickupInstructions?: string;
  carrierName?: string;
  vehicleType?: string;
  vehicleNumber?: string;
  estimatedDeliveryAt?: string;
}

export interface DeliveryMilestonePayload {
  eventType: ShipmentEventType;
  locationText?: string;
  description?: string;
  deliveredQuantity?: number;
  deliveryRemarks?: string;
}

export interface CreateOrderIssuePayload {
  category: OrderIssueCategory;
  description: string;
}

export interface ResolveOrderIssuePayload {
  status: OrderIssueStatus;
  resolutionRemarks: string;
}

export function getFarmerBidsOverview(): Promise<BidsOverviewResponse> {
  return apiClient.request<BidsOverviewResponse>("/api/farmer/stage7/offers");
}

export function getFarmerOfferDetail(offerId: number): Promise<OfferDto> {
  return apiClient.request<OfferDto>(`/api/farmer/stage7/offers/${offerId}`);
}

export function submitFarmerOffer(payload: FarmerSubmitOfferPayload): Promise<OfferDto> {
  return apiClient.request<OfferDto>("/api/farmer/stage7/offers", {
    method: "POST",
    body: payload,
  });
}

export function counterOffer(offerId: number, payload: CounterOfferPayload): Promise<OfferDto> {
  return apiClient.request<OfferDto>(`/api/farmer/stage7/offers/${offerId}/counter`, {
    method: "POST",
    body: payload,
  });
}

export function acceptOffer(offerId: number, note?: string): Promise<OfferDto> {
  return apiClient.request<OfferDto>(`/api/farmer/stage7/offers/${offerId}/accept`, {
    method: "POST",
    body: { note },
  });
}

export function rejectOffer(offerId: number, note?: string): Promise<OfferDto> {
  return apiClient.request<OfferDto>(`/api/farmer/stage7/offers/${offerId}/reject`, {
    method: "POST",
    body: { note },
  });
}

export function withdrawOffer(offerId: number, note?: string): Promise<OfferDto> {
  return apiClient.request<OfferDto>(`/api/farmer/stage7/offers/${offerId}/withdraw`, {
    method: "POST",
    body: { note },
  });
}

export function getFarmerOrdersDashboard(): Promise<OrdersDashboardResponse> {
  return apiClient.request<OrdersDashboardResponse>("/api/farmer/stage7/orders");
}

export function getFarmerOrderDetail(orderId: number): Promise<OrderDetailDto> {
  return apiClient.request<OrderDetailDto>(`/api/farmer/stage7/orders/${orderId}`);
}

export function updateOrderPreparation(
  orderId: number,
  payload: UpdatePreparationPayload
): Promise<OrderDetailDto> {
  return apiClient.request<OrderDetailDto>(`/api/farmer/stage7/orders/${orderId}/preparation`, {
    method: "PUT",
    body: payload,
  });
}

export function scheduleOrderPickup(
  orderId: number,
  payload: SchedulePickupPayload
): Promise<OrderDetailDto> {
  return apiClient.request<OrderDetailDto>(`/api/farmer/stage7/orders/${orderId}/pickup`, {
    method: "PUT",
    body: payload,
  });
}

export function recordDeliveryMilestone(
  orderId: number,
  payload: DeliveryMilestonePayload,
  proofFile?: File | null
): Promise<OrderDetailDto> {
  if (proofFile) {
    const form = new FormData();
    form.append("eventType", payload.eventType);
    if (payload.locationText) form.append("locationText", payload.locationText);
    if (payload.description) form.append("description", payload.description);
    if (payload.deliveredQuantity != null) {
      form.append("deliveredQuantity", String(payload.deliveredQuantity));
    }
    if (payload.deliveryRemarks) form.append("deliveryRemarks", payload.deliveryRemarks);
    form.append("proofFile", proofFile);
    return apiClient.request<OrderDetailDto>(`/api/farmer/stage7/orders/${orderId}/milestones`, {
      method: "POST",
      body: form,
    });
  }
  return apiClient.request<OrderDetailDto>(`/api/farmer/stage7/orders/${orderId}/milestones`, {
    method: "POST",
    body: payload,
  });
}

export function transitionFarmerOrderStatus(
  orderId: number,
  nextStatus: OrderStatus,
  note?: string
): Promise<OrderDetailDto> {
  return apiClient.request<OrderDetailDto>(`/api/farmer/stage7/orders/${orderId}/status`, {
    method: "PATCH",
    body: { nextStatus, note },
  });
}

export function listFarmerOrderIssues(): Promise<OrderIssueDto[]> {
  return apiClient.request<OrderIssueDto[]>("/api/farmer/stage7/issues");
}

export function reportOrderIssue(
  orderId: number,
  payload: CreateOrderIssuePayload,
  evidenceFile?: File | null
): Promise<OrderIssueDto> {
  if (evidenceFile) {
    const form = new FormData();
    form.append("category", payload.category);
    form.append("description", payload.description);
    form.append("evidenceFile", evidenceFile);
    return apiClient.request<OrderIssueDto>(`/api/farmer/stage7/orders/${orderId}/issues`, {
      method: "POST",
      body: form,
    });
  }
  return apiClient.request<OrderIssueDto>(`/api/farmer/stage7/orders/${orderId}/issues`, {
    method: "POST",
    body: payload,
  });
}

export function updateOrderIssue(
  issueId: number,
  payload: ResolveOrderIssuePayload
): Promise<OrderIssueDto> {
  return apiClient.request<OrderIssueDto>(`/api/farmer/stage7/issues/${issueId}`, {
    method: "PATCH",
    body: payload,
  });
}

export function downloadFarmerDeliveryProof(orderId: number): Promise<string> {
  return downloadAuthenticatedAttachment(
    `/api/farmer/stage7/orders/${orderId}/delivery-proof`,
    `delivery-proof-order-${orderId}`
  );
}

export function downloadFarmerOrderIssueEvidence(issueId: number): Promise<string> {
  return downloadAuthenticatedAttachment(
    `/api/farmer/stage7/issues/${issueId}/evidence`,
    `issue-evidence-${issueId}`
  );
}
