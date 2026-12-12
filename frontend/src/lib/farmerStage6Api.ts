import { apiClient } from "@/lib/api/apiClient";
import { ApiError } from "@/lib/api/apiError";

export type BuyerCategoryType =
  | "RETAIL"
  | "WHOLESALE"
  | "BULK"
  | "PROCESSOR"
  | "EXPORTER"
  | "INSTITUTIONAL"
  | "GROCERY"
  | "RESTAURANT_HOTEL"
  | "TRADER"
  | "FPO_ORG";

export type MatchTierType =
  | "STRONG_MATCH"
  | "GOOD_MATCH"
  | "PARTIAL_MATCH"
  | "NOT_SUITABLE";

export type InquiryStatusType =
  | "SENT"
  | "VIEWED"
  | "RESPONDED"
  | "ACCEPTED"
  | "DECLINED"
  | "WITHDRAWN"
  | "EXPIRED"
  | "CLOSED";

export type ConnectionStatusType = "NONE" | "PENDING" | "ACCEPTED" | "DECLINED" | "CLOSED";

export interface BuyerCropPrefDto {
  id: number;
  productId: number | null;
  cropName: string;
  preferredVariety: string | null;
  preferredQuality: "A" | "B" | "C" | null;
  minQuantity: number | null;
  maxQuantity: number | null;
  unit: "KG" | "QUINTAL" | "TON" | null;
}

export interface PublicBuyerCardDto {
  buyerId: number;
  displayName: string;
  buyerCategory: BuyerCategoryType | null;
  verificationStatus: "PENDING" | "UNDER_REVIEW" | "VERIFIED" | "REJECTED" | "RESUBMISSION_REQUIRED";
  registeredLocation: string | null;
  businessDescription: string | null;
  requiredCrops: string[];
  preferredVarieties: string | null;
  activeRequirementsCount: number;
  connectionStatus: ConnectionStatusType;
  connectionId: number | null;
  cropPreferences: BuyerCropPrefDto[];
}

export interface PublicRequirementSummaryItemDto {
  requirementId: number;
  buyerId: number;
  buyerDisplayName: string;
  buyerCategory: BuyerCategoryType | null;
  buyerVerificationStatus: string;
  productId: number;
  cropName: string;
  cropCategory: string | null;
  varietyPreference: string | null;
  requestedQuantity: number;
  unit: "KG" | "QUINTAL" | "TON";
  targetPricePerUnit: number | null;
  currency: string;
  minQuality: "A" | "B" | "C";
  maxQuality: "A" | "B" | "C" | null;
  packagingRequirements: string | null;
  deliveryLocation: string | null;
  deliveryOrPickupMode: string | null;
  requiredBy: string;
  deliveryWindow: string | null;
  expiresAt: string | null;
  status: string;
  effectiveStatus: string;
  expired: boolean;
  connectionStatus: ConnectionStatusType;
  farmerBestMatchScore: number | null;
  farmerBestMatchId: number | null;
  farmerBestMatchTier: MatchTierType | null;
}

export interface PublicBuyerDetailDto {
  buyerId: number;
  displayName: string;
  buyerCategory: BuyerCategoryType | null;
  verificationStatus: string;
  registeredLocation: string | null;
  businessDescription: string | null;
  preferredVarieties: string | null;
  minOrderQuantity: number | null;
  maxOrderQuantity: number | null;
  quantityUnit: string | null;
  expectedQuality: string | null;
  purchasingFrequency: string | null;
  deliveryPreference: string | null;
  connectionStatus: ConnectionStatusType;
  connectionId: number | null;
  cropPreferences: BuyerCropPrefDto[];
  activeRequirements: PublicRequirementSummaryItemDto[];
}

export interface DiscoverBuyersResponse {
  summary: {
    totalBuyers: number;
    verifiedBuyers: number;
    connectedBuyers: number;
    categoriesAvailable: string[];
  };
  buyers: PublicBuyerCardDto[];
  totalCount: number;
  page: number;
  pageSize: number;
  totalPages: number;
}

export interface ExploreRequirementsResponse {
  summary: {
    openRequirements: number;
    matchingFarmerCropsCount: number;
    totalOpenDemandKg: number;
    upcomingDeliveryWithin7Days: number;
  };
  requirements: PublicRequirementSummaryItemDto[];
  totalCount: number;
  page: number;
  pageSize: number;
  totalPages: number;
}

export interface EligibleSupplyOptionDto {
  supplyId: number;
  productId: number;
  productName: string;
  cropName: string | null;
  cropVariety: string | null;
  remainingQuantity: number;
  unit: "KG" | "QUINTAL" | "TON";
  expectedPricePerUnit: number;
  currency: string;
  quality: "A" | "B" | "C";
  location: string | null;
  verificationStatus: string;
  availableFrom: string;
  availableUntil: string | null;
}

export interface MatchFactorResultDto {
  factor: string;
  weight: number;
  earnedScore: number;
  status: "COMPATIBLE" | "PARTIAL" | "MISMATCH" | "UNKNOWN";
  detail: string;
}

export interface SmartMatchDto {
  matchId: number;
  requirementId: number;
  supplyListingId: number;
  cropName: string;
  supplyVariety: string | null;
  supplyRemainingQuantity: number;
  supplyUnit: "KG" | "QUINTAL" | "TON";
  supplyPricePerUnit: number;
  supplyCurrency: string;
  supplyQuality: "A" | "B" | "C";
  supplyLocation: string | null;
  supplyVerificationStatus: string;
  buyerId: number;
  buyerDisplayName: string;
  buyerCategory: BuyerCategoryType | null;
  buyerVerificationStatus: string;
  requirementQuantity: number;
  requirementUnit: "KG" | "QUINTAL" | "TON";
  requirementPricePerUnit: number | null;
  requirementCurrency: string;
  requirementMinQuality: "A" | "B" | "C";
  requirementMaxQuality: "A" | "B" | "C" | null;
  requirementDeliveryLocation: string | null;
  requirementRequiredBy: string;
  varietyPreference: string | null;
  deliveryOrPickupMode: string | null;
  score: number;
  matchTier: MatchTierType;
  matchStatus: string;
  factors: MatchFactorResultDto[];
  missingFields: string[];
  recommendedNextActions: string[];
  explanationSummary: string;
  existingInquiryId: number | null;
  connectionStatus: ConnectionStatusType;
  generatedAt: string;
  updatedAt: string;
}

export interface SmartMatchingDashboardResponse {
  summary: {
    totalOpportunities: number;
    strongMatches: number;
    goodMatches: number;
    partialMatches: number;
    notSuitableMatches: number;
    eligibleSuppliesCount: number;
    openRequirementsCount: number;
  };
  weights: Record<string, number>;
  thresholds: Record<string, number>;
  matches: SmartMatchDto[];
  recentActivity: Array<{
    matchId: number;
    cropName: string;
    buyerDisplayName: string;
    matchTier: MatchTierType;
    score: number;
    timestamp: string;
  }>;
}

export interface MatchDetailResponse {
  match: SmartMatchDto;
  buyer: PublicBuyerDetailDto;
  requirement: PublicRequirementSummaryItemDto;
  supply: EligibleSupplyOptionDto;
}

export interface RequirementDetailResponse {
  requirement: PublicRequirementSummaryItemDto;
  buyer: PublicBuyerDetailDto;
  eligibleSupplies: EligibleSupplyOptionDto[];
  existingMatches: SmartMatchDto[];
}

export interface InquiryMessageDto {
  id: number;
  senderUserId: number;
  senderName: string;
  senderRole: string;
  body: string;
  deliveredAt: string | null;
  createdAt: string;
}

export interface BuyerInquiryDto {
  inquiryId: number;
  buyerId: number;
  buyerDisplayName: string;
  buyerCategory: BuyerCategoryType | null;
  farmerId: number;
  farmerName: string;
  requirementId: number | null;
  supplyListingId: number;
  cropName: string;
  cropVariety: string | null;
  proposedQuantity: number;
  unit: "KG" | "QUINTAL" | "TON";
  proposedPricePerUnit: number | null;
  currency: string;
  message: string;
  buyerResponse: string | null;
  status: InquiryStatusType;
  viewedAt: string | null;
  respondedAt: string | null;
  createdAt: string;
  updatedAt: string;
  messages: InquiryMessageDto[];
}

export interface BuyerConnectionDto {
  connectionId: number;
  buyerId: number;
  buyerDisplayName: string;
  buyerCategory: BuyerCategoryType | null;
  buyerVerificationStatus: string;
  registeredLocation: string | null;
  farmerId: number;
  farmerName: string;
  status: ConnectionStatusType;
  initiatedBy: string;
  requestNote: string | null;
  responseNote: string | null;
  requestedAt: string;
  respondedAt: string | null;
  closedAt: string | null;
  updatedAt: string;
}

export class Stage6ApiError extends Error {
  status: number;
  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

async function callJson<T>(
  path: string,
  method: "GET" | "POST" | "PUT" | "PATCH" | "DELETE" = "GET",
  body?: unknown
): Promise<T> {
  try {
    return await apiClient.request<T>(path, { method, body });
  } catch (error) {
    if (error instanceof ApiError) {
      throw new Stage6ApiError(error.status, error.message);
    }
    throw new Stage6ApiError(0, error instanceof Error ? error.message : "Request failed");
  }
}

function qs(params: Record<string, string | number | boolean | undefined | null>): string {
  const sp = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v !== undefined && v !== null && String(v).trim() !== "") {
      sp.set(k, String(v));
    }
  }
  const str = sp.toString();
  return str ? `?${str}` : "";
}

export function discoverBuyers(params: {
  q?: string;
  buyerCategory?: string;
  crop?: string;
  variety?: string;
  location?: string;
  verifiedOnly?: boolean;
  sort?: string;
  page?: number;
  size?: number;
} = {}): Promise<DiscoverBuyersResponse> {
  return callJson<DiscoverBuyersResponse>(`/api/farmer/marketplace/buyers${qs(params)}`);
}

export function fetchBuyerProfileDetail(buyerId: number): Promise<PublicBuyerDetailDto> {
  return callJson<PublicBuyerDetailDto>(`/api/farmer/marketplace/buyers/${buyerId}`);
}

export function exploreBuyerRequirements(params: {
  q?: string;
  cropCategory?: string;
  variety?: string;
  buyerCategory?: string;
  location?: string;
  status?: string;
  minQty?: number;
  maxQty?: number;
  requiredBefore?: string;
  sort?: string;
  page?: number;
  size?: number;
} = {}): Promise<ExploreRequirementsResponse> {
  return callJson<ExploreRequirementsResponse>(`/api/farmer/marketplace/requirements${qs(params)}`);
}

export function fetchRequirementDetail(requirementId: number): Promise<RequirementDetailResponse> {
  return callJson<RequirementDetailResponse>(`/api/farmer/marketplace/requirements/${requirementId}`);
}

export function fetchEligibleSupplies(): Promise<EligibleSupplyOptionDto[]> {
  return callJson<EligibleSupplyOptionDto[]>("/api/farmer/marketplace/eligible-supplies");
}

export function fetchSmartMatchesDashboard(params: {
  crop?: string;
  location?: string;
  tier?: string;
  minQty?: number;
  refresh?: boolean;
} = {}): Promise<SmartMatchingDashboardResponse> {
  return callJson<SmartMatchingDashboardResponse>(`/api/farmer/marketplace/matches${qs(params)}`);
}

export function fetchMatchDetail(matchId: number): Promise<MatchDetailResponse> {
  return callJson<MatchDetailResponse>(`/api/farmer/marketplace/matches/${matchId}`);
}

export function fetchMyInquiries(): Promise<BuyerInquiryDto[]> {
  return callJson<BuyerInquiryDto[]>("/api/farmer/marketplace/inquiries");
}

export function fetchInquiryDetail(inquiryId: number): Promise<BuyerInquiryDto> {
  return callJson<BuyerInquiryDto>(`/api/farmer/marketplace/inquiries/${inquiryId}`);
}

export function submitBuyerInquiry(payload: {
  buyerId: number;
  requirementId?: number | null;
  supplyListingId: number;
  proposedQuantity: number;
  unit: "KG" | "QUINTAL" | "TON";
  proposedPricePerUnit?: number | null;
  message: string;
}): Promise<BuyerInquiryDto> {
  return callJson<BuyerInquiryDto>("/api/farmer/marketplace/inquiries", "POST", payload);
}

export function sendInquiryMessage(inquiryId: number, body: string): Promise<BuyerInquiryDto> {
  return callJson<BuyerInquiryDto>(`/api/farmer/marketplace/inquiries/${inquiryId}/messages`, "POST", {
    body,
  });
}

export function withdrawInquiry(inquiryId: number): Promise<BuyerInquiryDto> {
  return callJson<BuyerInquiryDto>(`/api/farmer/marketplace/inquiries/${inquiryId}/withdraw`, "PATCH");
}

export function fetchMyConnections(): Promise<BuyerConnectionDto[]> {
  return callJson<BuyerConnectionDto[]>("/api/farmer/marketplace/connections");
}

export function requestBuyerConnection(
  buyerId: number,
  requestNote?: string
): Promise<BuyerConnectionDto> {
  return callJson<BuyerConnectionDto>("/api/farmer/marketplace/connections", "POST", {
    buyerId,
    requestNote,
  });
}

export function closeBuyerConnection(
  connectionId: number,
  note?: string
): Promise<BuyerConnectionDto> {
  return callJson<BuyerConnectionDto>(`/api/farmer/marketplace/connections/${connectionId}/status`, "PATCH", {
    status: "CLOSED",
    note,
  });
}
