
import { apiClient } from "@/lib/api/apiClient";
import { downloadAuthenticatedAttachment } from "@/lib/api/fileDownload";
import type { NotificationListResponse, NotificationItem } from "@/lib/farmerPortalApi";
import type * as Stage7Api from "@/lib/farmerStage7Api";

export type { NotificationItem, NotificationListResponse };

export interface BuyerProfileData {
  buyerId: number;
  roleAccountId: number;
  name: string;
  organizationName: string | null;
  deliveryLocation: string | null;
  billingAddress: string | null;
  verificationStatus: "PENDING" | "VERIFIED" | "REJECTED";
}

export interface BuyerContextDto {
  buyerId: number;
  buyerName: string;
  organizationName: string | null;
  buyerType: string | null;
  verificationStatus: "PENDING" | "VERIFIED" | "REJECTED";
  deliveryLocation: string | null;
  preferredLanguage: string;
}

export interface BuyerKpisDto {
  openRequirementsCount: number;
  awaitingResponseRequirementsCount: number;
  totalReceivedOffersCount: number;
  offersAwaitingActionCount: number;
  ordersInProgressCount: number;
  monthlyConfirmedOrderValue: number;
  monthlyCompletedPaymentsAmount: number;
  currency: string;
}

export interface BuyerPipelineDto {
  requirementsCreated: number;
  supplierOffersReceived: number;
  negotiationsActive: number;
  ordersConfirmed: number;
  deliveriesCompleted: number;
}

export interface RequirementSummaryItemDto {
  id: number;
  title: string;
  productId: number;
  cropName: string;
  requestedQuantity: number;
  unit: string;
  targetPricePerUnit: number | null;
  currency: string;
  deliveryLocation: string | null;
  requiredBy: string | null;
  createdAt: string;
  responseCount: number;
  status: string;
}

export interface OfferSummaryItemDto {
  offerId: number;
  supplierName: string;
  supplyListingId: number;
  cropName: string;
  cropVariety: string | null;
  offeredQuantity: number;
  unit: string;
  offeredPricePerUnit: number;
  currentProposedPrice: number;
  proposedTotalValue: number;
  currency: string;
  location: string | null;
  submittedAt: string;
  status: string;
  initiatedBy: string;
}

export interface RecommendedSupplyCardDto {
  listingId: number;
  productId: number;
  cropName: string;
  cropVariety: string | null;
  farmerDisplayName: string;
  availableQuantity: number;
  unit: string;
  askingPricePerUnit: number;
  currency: string;
  quality: string;
  approximateLocation: string | null;
  harvestDate: string | null;
  availableFrom: string;
  status: string;
  verificationStatus: string;
  inspectionStatus: string;
  hasPrimaryImage: boolean;
  primaryImageUrl: string | null;
}

export interface CropMarketPriceDto {
  productId: number;
  productName: string;
  unit: string;
  activeSupplyCount: number;
  totalAvailableQty: number;
  openDemandCount: number;
  farmerAskingAvg: number | null;
  buyerOfferedAvg: number | null;
  negotiatedAvg: number | null;
}

export interface RegionalPriceDto {
  region: string;
  cropName: string;
  listingCount: number;
  avgAskingPrice: number | null;
}

export interface MarketIntelligenceDto {
  dataSource: string;
  externalMarketReferenceSupported: boolean;
  externalReferenceNote: string;
  lastUpdatedAt: string;
  cropPriceBenchmarks: CropMarketPriceDto[];
  regionalComparisons: RegionalPriceDto[];
}

export interface BuyerOrderOverviewItemDto {
  orderId: number;
  orderNumber: string;
  supplierName: string | null;
  productName: string | null;
  orderedQuantity: number;
  unit: string;
  confirmedOrderValue: number;
  currency: string;
  status: string;
  expectedDeliveryDate: string | null;
  placedAt: string;
  trackingReference: string | null;
}

export interface MonthlySpendPointDto {
  periodKey: string;
  periodLabel: string;
  confirmedOrderValue: number;
  paidAmount: number;
  ordersCount: number;
}

export interface BuyerFinancialSummaryDto {
  totalProcurementValue: number;
  amountPaid: number;
  amountRefunded: number;
  pendingPaymentAmount: number;
  completedTransactionsCount: number;
  pendingTransactionsCount: number;
  paymentGatewayConfigured: boolean;
  paymentGatewayMessage: string;
  currency: string;
  monthlySpendSeries: MonthlySpendPointDto[];
}

export interface ProcurementActivityItemDto {
  id: string;
  eventType: string;
  title: string;
  description: string;
  timestamp: string;
  status: string;
  targetHref: string;
}

export interface BuyerDashboardOverviewResponse {
  buyerContext: BuyerContextDto;
  kpis: BuyerKpisDto;
  pipeline: BuyerPipelineDto;
  requirementsOverview: RequirementSummaryItemDto[];
  supplierOffers: OfferSummaryItemDto[];
  recommendedSupplies: RecommendedSupplyCardDto[];
  marketIntelligence: MarketIntelligenceDto;
  activeOrders: BuyerOrderOverviewItemDto[];
  upcomingDeliveries: BuyerOrderOverviewItemDto[];
  financialSummary: BuyerFinancialSummaryDto;
  recentActivity: ProcurementActivityItemDto[];
}

export type SpendRangeOption = "1M" | "3M" | "6M" | "ALL";

export function fetchBuyerProfile(): Promise<BuyerProfileData> {
  return apiClient.request<BuyerProfileData>("/api/buyer/profile");
}

export function fetchBuyerNotifications(): Promise<NotificationListResponse> {
  return apiClient.request<NotificationListResponse>("/api/notifications");
}

export function markBuyerNotificationRead(id: number): Promise<NotificationItem> {
  return apiClient.request<NotificationItem>(`/api/notifications/${id}/read`, {
    method: "POST",
    retryAfterRefresh: true,
  });
}

export function markAllBuyerNotificationsRead(): Promise<{ updatedCount: number }> {
  return apiClient.request<{ updatedCount: number }>("/api/notifications/read-all", {
    method: "POST",
    retryAfterRefresh: true,
  });
}

export function fetchBuyerDashboardOverview(
  range: SpendRangeOption = "6M"
): Promise<BuyerDashboardOverviewResponse> {
  return apiClient.request<BuyerDashboardOverviewResponse>(
    `/api/buyer/dashboard/overview?range=${encodeURIComponent(range)}`
  );
}

export interface PublicSupplySummaryDto {
  id: number;
  productId: number;
  productName: string;
  productCategory: string;
  unreservedQuantity: number;
  unit: string;
  expectedPricePerUnit: number;
  quality: string;
  location: string | null;
  availableFrom: string;
  status: string;
}

export interface MarketplaceSupplyDto {
  id: number;
  productId: number;
  productName: string;
  category: string | null;
  variety: string | null;
  description: string | null;
  packagingDetails: string | null;
  availableQuantity: number;
  unit: string;
  askingPricePerUnit: number;
  currency: string;
  quality: string;
  approximateLocation: string | null;
  district: string | null;
  state: string | null;
  harvestDate: string | null;
  availableFrom: string;
  availableUntil: string | null;
  status: string;
  supplierId: number;
  supplierName: string;
  supplierType: string;
  supplierVerificationStatus: string;
  farmerAccountVerified: boolean;
  captureEvidenceRecorded: boolean;
  locationEvidenceRecorded: boolean;
  physicallyInspected: boolean;
  evidenceStatus: string;
  hasImage: boolean;
  available: boolean;
}

export interface MarketplaceSupplierDto {
  id: number;
  name: string;
  supplierType: string;
  approximateLocation: string | null;
  verificationStatus: string;
  availableListingCount: number;
  availableCrops: string[];
}

export interface MarketplaceSupplierPageDto {
  content: MarketplaceSupplierDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface MarketplacePageDto {
  content: MarketplaceSupplyDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  last: boolean;
}

export interface MarketplaceFilters {
  q?: string;
  category?: string;
  variety?: string;
  minPrice?: string;
  maxPrice?: string;
  minQuantity?: string;
  maxQuantity?: string;
  district?: string;
  state?: string;
  harvestFrom?: string;
  harvestTo?: string;
  availableFrom?: string;
  availableTo?: string;
  cameraEvidence?: boolean;
  locationEvidence?: boolean;
  physicallyInspected?: boolean;
  farmerVerified?: boolean;
  evidenceAccepted?: boolean;
  supplierId?: number;
  page?: number;
  size?: number;
  sort?: "priceAsc" | "priceDesc" | "recent" | "quantityDesc" | "harvestAsc";
}

export interface BuyerRequirementListItemDto {
  id: number;
  buyerId: number;
  productId: number;
  productName: string;
  requestedQuantity: number;
  unit: string;
  targetPricePerUnit: number | null;
  minQuality: string;
  maxQuality: string | null;
  deliveryLocation: string | null;
  requiredBy: string;
  deliveryWindow: string | null;
  status: string;
  varietyPreference?: string | null;
  packagingRequirements?: string | null;
  deliveryOrPickupMode?: string | null;
  expiresAt?: string | null;
  currency?: string;
}

export interface BuyerRequirementProductDto {
  id: number;
  name: string;
  category: string | null;
  variety: string | null;
  baseUnit: string;
  defaultGrade: string | null;
}

export interface BuyerRequirementDraftPayload {
  productId?: number | null;
  requestedQuantity?: number | null;
  unit?: string | null;
  targetPricePerUnit?: number | null;
  targetPriceMinPerUnit?: number | null;
  targetPriceMaxPerUnit?: number | null;
  minQuality?: string | null;
  maxQuality?: string | null;
  varietyPreference?: string | null;
  qualitySpecifications?: string | null;
  moistureMaxPercent?: number | null;
  packagingRequirements?: string | null;
  qualityInspectionRequired?: boolean | null;
  minimumAcceptableQuantity?: number | null;
  pricePreference?: "FIXED" | "NEGOTIABLE" | null;
  deliveryLocation?: string | null;
  deliveryAddress?: string | null;
  deliveryFrom?: string | null;
  requiredBy?: string | null;
  deliveryOrPickupMode?: "PICKUP" | "DELIVERY" | "FLEXIBLE" | null;
  deliveryInstructions?: string | null;
  deliveryWindow?: string | null;
  buyerNotes?: string | null;
  expiresAt?: string | null;
}

export interface BuyerRequirementItemDto {
  id: number;
  productId: number | null;
  cropCategory: string | null;
  cropName: string | null;
  variety: string | null;
  requestedQuantity: number | null;
  unit: string | null;
  minQuality: string | null;
  maxQuality: string | null;
  targetPricePerUnit: number | null;
  targetPriceMinPerUnit: number | null;
  targetPriceMaxPerUnit: number | null;
  currency: string;
  deliveryLocation: string | null;
  deliveryFrom: string | null;
  requiredBy: string | null;
  expiresAt: string | null;
  responsesReceived: number;
  status: string;
  createdAt: string;
}

export interface BuyerRequirementHistoryEventDto {
  action: string;
  actorName: string;
  metadata: string | null;
  occurredAt: string;
}

export interface BuyerRequirementDetailsDto {
  overview: BuyerRequirementItemDto;
  minimumAcceptableQuantity: number | null;
  pricePreference: string | null;
  qualitySpecifications: string | null;
  moistureMaxPercent: number | null;
  packagingRequirements: string | null;
  qualityInspectionRequired: boolean;
  deliveryAddress: string | null;
  deliveryOrPickupMode: string | null;
  deliveryInstructions: string | null;
  deliveryWindow: string | null;
  buyerNotes: string | null;
  timeline: BuyerRequirementHistoryEventDto[];
}

export interface BuyerRequirementPageDto {
  items: BuyerRequirementItemDto[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface BuyerRequirementMatchDto {
  supplyListingId: number;
  supplierName: string;
  supplierType: string;
  cropName: string;
  variety: string | null;
  availableQuantity: number;
  unit: string;
  listedPricePerUnit: number;
  currency: string;
  quality: string;
  approximateLocation: string | null;
  availableFrom: string;
  availableUntil: string | null;
  supplierVerification: string;
  evidenceStatus: string;
  inspectionStatus: string;
  matchedQuantity: number;
  matchedUnit: string;
  ruleBasedFitScore: number;
  tier: string;
  summary: string;
  reasons: Array<{
    factor: string;
    weight: number;
    score: number;
    status: string;
    explanation: string;
  }>;
  logisticsNote: string;
}

export interface BuyerRequirementPerformanceDto {
  totalRequirements: number;
  activeRequirements: number;
  responsesReceived: number;
  requirementsWithSuitableMatches: number;
  unmatchedRequirements: number;
  closedOrExpiredRequirements: number;
  requirements: Array<{
    requirementId: number;
    cropName: string | null;
    status: string;
    requiredBy: string | null;
    responsesReceived: number;
    suitableMatches: number;
  }>;
}

export interface BuyerRequirementInquiryDto {
  inquiryId: number;
  farmerId: number;
  farmerName: string;
  requirementId: number | null;
  supplyListingId: number;
  cropName: string;
  cropVariety: string | null;
  proposedQuantity: number;
  unit: string;
  proposedPricePerUnit: number | null;
  currency: string;
  message: string;
  buyerResponse: string | null;
  status: string;
  createdAt: string;
  supplySnapshot: {
    remainingQuantity: number;
    unit: string;
    listedPricePerUnit: number;
    quality: string;
    approximateLocation: string | null;
    availableFrom: string;
    availableUntil: string | null;
    supplierVerification: string;
    evidenceStatus: string;
    inspectionStatus: string;
  } | null;
}

export interface BuyerRequirementPerformanceRowDto {
  requirementId: number;
  cropName: string | null;
  status: string;
  requiredBy: string | null;
  responsesReceived: number;
  suitableMatches: number;
}

export type {
  CounterOfferPayload,
  OfferDecisionPayload,
  OfferDto,
  OrderDetailDto,
  OrdersDashboardResponse,
} from "@/lib/farmerStage7Api";

export interface BuyerCreateOfferPayload {
  supplyListingId: number;
  requirementId?: number;
  offeredQuantity: number;
  unit: string;
  offeredPricePerUnit: number;
  deliveryTerms?: string;
  pickupLocation?: string;
  message?: string;
  expiresAt?: string;
}

export function submitBuyerOffer(payload: BuyerCreateOfferPayload): Promise<Stage7Api.OfferDto> {
  return apiClient.request<Stage7Api.OfferDto>("/api/buyer/stage7/offers", {
    method: "POST",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function fetchBuyerOfferDetail(offerId: number): Promise<Stage7Api.OfferDto> {
  return apiClient.request<Stage7Api.OfferDto>(`/api/buyer/stage7/offers/${offerId}`);
}

export function submitBuyerCounterOffer(
  offerId: number,
  payload: Stage7Api.CounterOfferPayload
): Promise<Stage7Api.OfferDto> {
  return apiClient.request<Stage7Api.OfferDto>(`/api/buyer/stage7/offers/${offerId}/counter`, {
    method: "POST",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function acceptBuyerOffer(
  offerId: number,
  note?: string
): Promise<Stage7Api.OfferDto> {
  return apiClient.request<Stage7Api.OfferDto>(`/api/buyer/stage7/offers/${offerId}/accept`, {
    method: "POST",
    body: { note },
    retryAfterRefresh: true,
  });
}

export function rejectBuyerOffer(
  offerId: number,
  note?: string
): Promise<Stage7Api.OfferDto> {
  return apiClient.request<Stage7Api.OfferDto>(`/api/buyer/stage7/offers/${offerId}/reject`, {
    method: "POST",
    body: { note },
    retryAfterRefresh: true,
  });
}

export function withdrawBuyerOffer(
  offerId: number,
  note?: string
): Promise<Stage7Api.OfferDto> {
  return apiClient.request<Stage7Api.OfferDto>(`/api/buyer/stage7/offers/${offerId}/withdraw`, {
    method: "POST",
    body: { note },
    retryAfterRefresh: true,
  });
}

export function fetchBuyerOrderDetail(orderId: number): Promise<Stage7Api.OrderDetailDto> {
  return apiClient.request<Stage7Api.OrderDetailDto>(`/api/buyer/stage7/orders/${orderId}`);
}

export function cancelBuyerOrder(orderId: number): Promise<Stage7Api.OrderDetailDto> {
  return apiClient.request<Stage7Api.OrderDetailDto>(`/api/buyer/stage7/orders/${orderId}/cancel`, {
    method: "POST",
    retryAfterRefresh: true,
  });
}

export function confirmBuyerDelivery(
  orderId: number,
  payload: { deliveredQuantity: number; deliveryRemarks?: string }
): Promise<Stage7Api.OrderDetailDto> {
  return apiClient.request<Stage7Api.OrderDetailDto>(
    `/api/buyer/stage7/orders/${orderId}/confirm-delivery`,
    {
      method: "POST",
      body: payload,
      retryAfterRefresh: true,
    }
  );
}

export function downloadBuyerDeliveryProof(orderId: number): Promise<string> {
  return downloadAuthenticatedAttachment(
    `/api/buyer/stage7/orders/${orderId}/delivery-proof`,
    `delivery-proof-order-${orderId}`
  );
}

export function reportBuyerStage7Issue(
  orderId: number,
  payload: { category: Stage7Api.OrderIssueCategory; description: string },
  evidenceFile?: File | null
): Promise<Stage7Api.OrderIssueDto> {
  if (evidenceFile) {
    const form = new FormData();
    form.append("category", payload.category);
    form.append("description", payload.description);
    form.append("evidenceFile", evidenceFile);
    return apiClient.request<Stage7Api.OrderIssueDto>(
      `/api/buyer/stage7/orders/${orderId}/issues`,
      {
        method: "POST",
        body: form,
        retryAfterRefresh: true,
      }
    );
  }
  return apiClient.request<Stage7Api.OrderIssueDto>(
    `/api/buyer/stage7/orders/${orderId}/issues`,
    {
      method: "POST",
      body: payload,
      retryAfterRefresh: true,
    }
  );
}

export function resolveBuyerStage7Issue(
  issueId: number,
  payload: { status: Stage7Api.OrderIssueStatus; resolutionRemarks: string }
): Promise<Stage7Api.OrderIssueDto> {
  return apiClient.request<Stage7Api.OrderIssueDto>(`/api/buyer/stage7/issues/${issueId}`, {
    method: "PATCH",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function downloadBuyerStage7IssueEvidence(issueId: number): Promise<string> {
  return downloadAuthenticatedAttachment(
    `/api/buyer/stage7/issues/${issueId}/evidence`,
    `issue-evidence-${issueId}`
  );
}

export function fetchMarketplaceSupplies(
  filters: MarketplaceFilters = {}
): Promise<MarketplacePageDto> {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(filters)) {
    if (value !== undefined && value !== null && value !== "") {
      params.set(key, String(value));
    }
  }
  const query = params.toString();
  return apiClient.request<MarketplacePageDto>(
    `/api/buyer/marketplace/supplies${query ? `?${query}` : ""}`
  );
}

export function fetchMarketplaceCategories(): Promise<string[]> {
  return apiClient.request<string[]>("/api/buyer/marketplace/categories");
}

export function fetchMarketplaceSuppliers(filters: {
  q?: string;
  district?: string;
  state?: string;
  crop?: string;
  verifiedOnly?: boolean;
  page?: number;
  size?: number;
} = {}): Promise<MarketplaceSupplierPageDto> {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(filters)) {
    if (value !== undefined && value !== null && value !== "") {
      params.set(key, String(value));
    }
  }
  const query = params.toString();
  return apiClient.request<MarketplaceSupplierPageDto>(
    `/api/buyer/marketplace/suppliers${query ? `?${query}` : ""}`
  );
}

export function fetchMarketplaceSupply(id: number): Promise<MarketplaceSupplyDto> {
  return apiClient.request<MarketplaceSupplyDto>(`/api/buyer/marketplace/supplies/${id}`);
}

export function fetchSavedMarketplaceSupplies(): Promise<MarketplaceSupplyDto[]> {
  return apiClient.request<MarketplaceSupplyDto[]>("/api/buyer/marketplace/saved");
}

export function saveMarketplaceSupply(id: number): Promise<MarketplaceSupplyDto> {
  return apiClient.request<MarketplaceSupplyDto>(`/api/buyer/marketplace/saved/${id}`, {
    method: "POST",
    retryAfterRefresh: true,
  });
}

export function removeSavedMarketplaceSupply(id: number): Promise<{ message: string }> {
  return apiClient.request<{ message: string }>(`/api/buyer/marketplace/saved/${id}`, {
    method: "DELETE",
    retryAfterRefresh: true,
  });
}

export function fetchBuyerRequirementList(): Promise<BuyerRequirementListItemDto[]> {
  return apiClient.request<BuyerRequirementListItemDto[]>("/api/buyer/requirements");
}

function requirementQuery(params: Record<string, string | number | undefined>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && String(value).trim() !== "") {
      search.set(key, String(value));
    }
  }
  const query = search.toString();
  return query ? `?${query}` : "";
}

export function fetchBuyerRequirementProducts(): Promise<BuyerRequirementProductDto[]> {
  return apiClient.request<BuyerRequirementProductDto[]>("/api/buyer/requirements/catalog");
}

export function searchBuyerRequirements(params: {
  q?: string;
  status?: string;
  sort?: string;
  page?: number;
  size?: number;
} = {}): Promise<BuyerRequirementPageDto> {
  return apiClient.request<BuyerRequirementPageDto>(
    `/api/buyer/requirements/search${requirementQuery(params)}`
  );
}

export function fetchBuyerRequirementDetails(id: number): Promise<BuyerRequirementDetailsDto> {
  return apiClient.request<BuyerRequirementDetailsDto>(`/api/buyer/requirements/${id}/stage6`);
}

export function fetchBuyerRequirementMatches(id: number): Promise<BuyerRequirementMatchDto[]> {
  return apiClient.request<BuyerRequirementMatchDto[]>(`/api/buyer/requirements/${id}/matches`);
}

export function fetchBuyerRequirementPerformance(): Promise<BuyerRequirementPerformanceDto> {
  return apiClient.request<BuyerRequirementPerformanceDto>("/api/buyer/requirements/performance");
}

export function createBuyerRequirementDraft(
  payload: BuyerRequirementDraftPayload
): Promise<BuyerRequirementDetailsDto> {
  return apiClient.request<BuyerRequirementDetailsDto>("/api/buyer/requirements/drafts", {
    method: "POST",
    body: payload,
  });
}

export function updateBuyerRequirementStage6(
  id: number,
  payload: BuyerRequirementDraftPayload
): Promise<BuyerRequirementDetailsDto> {
  return apiClient.request<BuyerRequirementDetailsDto>(`/api/buyer/requirements/${id}/stage6`, {
    method: "PUT",
    body: payload,
    retryAfterRefresh: true,
  });
}

export function publishBuyerRequirement(id: number): Promise<BuyerRequirementDetailsDto> {
  return apiClient.request<BuyerRequirementDetailsDto>(`/api/buyer/requirements/${id}/publish`, {
    method: "PATCH",
    retryAfterRefresh: true,
  });
}

export function updateBuyerRequirementStatus(
  id: number,
  action: "PAUSE" | "REOPEN" | "CLOSE" | "CANCEL"
): Promise<BuyerRequirementDetailsDto> {
  return apiClient.request<BuyerRequirementDetailsDto>(`/api/buyer/requirements/${id}/status`, {
    method: "PATCH",
    body: { action },
    retryAfterRefresh: true,
  });
}

export function fetchBuyerRequirementInquiries(): Promise<BuyerRequirementInquiryDto[]> {
  return apiClient.request<BuyerRequirementInquiryDto[]>("/api/buyer/interactions/inquiries");
}

export function respondToBuyerRequirementInquiry(
  inquiryId: number,
  responseMessage: string
): Promise<BuyerRequirementInquiryDto> {
  return apiClient.request<BuyerRequirementInquiryDto>(
    `/api/buyer/interactions/inquiries/${inquiryId}/respond`,
    {
      method: "POST",
      body: { status: "RESPONDED", responseMessage },
    }
  );
}

export function fetchBuyerOffersList(): Promise<import("@/lib/farmerStage7Api").OfferDto[]> {
  return apiClient.request<import("@/lib/farmerStage7Api").OfferDto[]>("/api/buyer/stage7/offers");
}

export function fetchBuyerOrdersDashboard(): Promise<import("@/lib/farmerStage7Api").OrdersDashboardResponse> {
  return apiClient.request<import("@/lib/farmerStage7Api").OrdersDashboardResponse>("/api/buyer/stage7/orders");
}
