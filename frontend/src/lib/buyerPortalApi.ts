
import { apiClient } from "@/lib/api/apiClient";
import type { NotificationListResponse, NotificationItem } from "@/lib/farmerPortalApi";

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

export type { OfferDto, OrdersDashboardResponse } from "@/lib/farmerStage7Api";

export function fetchMarketplaceSupplies(): Promise<PublicSupplySummaryDto[]> {
  return apiClient.request<PublicSupplySummaryDto[]>("/api/marketplace/supply");
}

export function fetchBuyerRequirementList(): Promise<BuyerRequirementListItemDto[]> {
  return apiClient.request<BuyerRequirementListItemDto[]>("/api/buyer/requirements");
}

export function fetchBuyerOffersList(): Promise<import("@/lib/farmerStage7Api").OfferDto[]> {
  return apiClient.request<import("@/lib/farmerStage7Api").OfferDto[]>("/api/buyer/stage7/offers");
}

export function fetchBuyerOrdersDashboard(): Promise<import("@/lib/farmerStage7Api").OrdersDashboardResponse> {
  return apiClient.request<import("@/lib/farmerStage7Api").OrdersDashboardResponse>("/api/buyer/stage7/orders");
}
