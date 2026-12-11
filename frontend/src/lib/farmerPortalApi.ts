export interface FarmerProfileSummary {
  farmerId: number;
  userId: number;
  fullName: string;
  mobileNumber: string;
  mobileVerified: boolean;
  email: string | null;
  location: string | null;
  farmSize: number | null;
  farmSizeUnit: string | null;
  farmingType: string | null;
  verificationStatus: "PENDING" | "VERIFIED" | "REJECTED";
  profileCompleted: boolean;
  profileCompletionPct: number;
  missingProfileFields: string[];
  memberSince: string;
}

export interface KpiSummary {
  activeSupplyKg: number;
  activeListingsCount: number;
  pendingOrdersCount: number;
  totalOrdersCount: number;
  deliveredQuantityKg: number;
  realizedEarnings: number;
  pendingReceivables: number;
  confirmedOrderValue: number;
  currency: string;
}

export interface SupplyPerformanceSummary {
  totalListings: number;
  activeListings: number;
  reservedListings: number;
  partiallyAllocatedListings: number;
  soldListings: number;
  cancelledListings: number;
  expiredListings: number;
  pendingVerificationCount: number;
  missingPhotoListingsCount: number;
}

export interface OrderPerformanceSummary {
  totalOrders: number;
  pendingOrders: number;
  confirmedOrders: number;
  inProgressOrders: number;
  deliveredOrders: number;
  cancelledOrders: number;
}

export interface EarningsTrendPoint {
  periodLabel: string;
  periodDate: string;
  orderValue: number;
  realizedEarnings: number;
  pendingReceivables: number;
  ordersCount: number;
}

export interface EarningsOverviewSummary {
  realizedEarnings: number;
  pendingReceivables: number;
  confirmedOrderValue: number;
  completedSettlementsAmount: number;
  settlementsSupported: boolean;
  currency: string;
  trendPoints: EarningsTrendPoint[];
}

export interface FarmerSupplyItem {
  id: number;
  productName: string;
  category: string | null;
  quantityAvailable: number;
  quantityReserved: number;
  unreservedQuantity: number;
  unit: string;
  expectedPricePerUnit: number;
  currency: string;
  quality: string;
  location: string | null;
  harvestDate: string | null;
  availableFrom: string;
  availableUntil: string | null;
  status: "AVAILABLE" | "RESERVED" | "PARTIALLY_ALLOCATED" | "SOLD" | "CANCELLED";
  verificationStatus: "PENDING" | "VERIFIED" | "REJECTED";
  imageCount: number;
  expired: boolean;
  createdAt: string;
}

export interface FarmerOrderItem {
  orderId: number;
  orderNumber: string;
  productName: string;
  quality: string;
  quantity: number;
  unit: string;
  unitPrice: number;
  amount: number;
  currency: string;
  buyerName: string;
  buyerOrganization: string | null;
  deliveryLocation: string;
  status:
    | "PENDING"
    | "CONFIRMED"
    | "AGGREGATING"
    | "DISPATCHED"
    | "DELIVERED"
    | "CANCELLED";
  placedAt: string;
  deliveredAt: string | null;
}

export interface FarmerMatchItem {
  id: number;
  supplyListingId: number | null;
  productName: string;
  matchedQuantity: number;
  unit: string;
  buyerName: string;
  buyerLocation: string | null;
  targetPricePerUnit: number | null;
  score: number;
  matchStatus: string;
  explanation: string | null;
  generatedAt: string;
}

export interface FarmerActivityItem {
  id: string;
  eventType: string;
  title: string;
  description: string;
  relatedEntityType: string;
  relatedEntityId: number;
  routeHref: string;
  occurredAt: string;
}

export interface FarmerPortalOverviewData {
  farmer: FarmerProfileSummary;
  kpis: KpiSummary;
  supplySummary: SupplyPerformanceSummary;
  orderSummary: OrderPerformanceSummary;
  earningsSummary: EarningsOverviewSummary;
  supplies: FarmerSupplyItem[];
  orders: FarmerOrderItem[];
  matches: FarmerMatchItem[];
  recentActivity: FarmerActivityItem[];
}

export interface CropPerformanceItem {
  productName: string;
  category: string | null;
  listedKg: number;
  availableKg: number;
  committedKg: number;
  soldKg: number;
  listingsCount: number;
  ordersCount: number;
  realizedRevenue: number;
  confirmedOrderValue: number;
  avgListingPricePerKg: number;
  avgOrderPricePerKg: number;
  hasHarvestRecord: boolean;
}

export interface StatusBucket {
  status: string;
  count: number;
  quantityKg: number;
}

export interface ListingTimelineBucket {
  periodLabel: string;
  periodStart: string;
  listingsCount: number;
  listedKg: number;
  soldKg: number;
}

export interface SalesTrendBucket {
  periodLabel: string;
  periodStart: string;
  orderValue: number;
  realizedEarnings: number;
  pendingReceivables: number;
  ordersCount: number;
}

export interface BuyerDemandItem {
  requirementId: number;
  productName: string;
  category: string | null;
  buyerName: string;
  buyerLocation: string | null;
  requestedQuantityKg: number;
  targetPricePerUnit: number | null;
  currency: string;
  minQuality: string;
  requiredBy: string;
  farmerMatchingSupplyKg: number;
  supplyGapKg: number;
}

export interface CropDemandAggregate {
  productName: string;
  totalRequestedKg: number;
  openRequirementsCount: number;
  farmerAvailableKg: number;
  gapKg: number;
}

export interface PriceComparisonItem {
  productName: string;
  location: string | null;
  farmerAvgListingPricePerKg: number | null;
  buyerAvgTargetPricePerKg: number | null;
  orderAvgRealizedPricePerKg: number | null;
  listingSamples: number;
  requirementSamples: number;
  lastUpdated: string | null;
}

export interface ForecastSignalItem {
  productName: string;
  geography: string;
  forecastDate: string;
  horizonDays: number;
  predictedQuantity: number;
  unit: string;
  confidence: number | null;
  modelName: string;
}

export interface SmartRecommendationItem {
  id: string;
  ruleCode: string;
  title: string;
  explanation: string;
  priority: "HIGH" | "MEDIUM" | "LOW" | string;
  relatedLabel: string;
  actionLabel: string;
  actionHref: string;
}

export interface FarmerIntelligenceData {
  cropsSummary: CropPerformanceItem[];
  statusDistribution: StatusBucket[];
  listingTimeline: ListingTimelineBucket[];
  earningsTrends: {
    weekly: SalesTrendBucket[];
    monthly: SalesTrendBucket[];
    yearly: SalesTrendBucket[];
  };
  buyerDemand: BuyerDemandItem[];
  demandByCrop: CropDemandAggregate[];
  priceInsights: PriceComparisonItem[];
  demandForecasts: ForecastSignalItem[];
  externalMarketPriceConnected: boolean;
  recommendations: SmartRecommendationItem[];
  alerts: {
    expiredListingsCount: number;
    missingPhotoListingsCount: number;
    profileIncomplete: boolean;
    pendingOrdersCount: number;
  };
}

export interface NotificationItem {
  id: number;
  notificationType: string;
  channel: string;
  title: string;
  body: string;
  readAt: string | null;
  createdAt: string;
}

export interface NotificationListResponse {
  unreadCount: number;
  items: NotificationItem[];
}

export class ApiRequestError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
    this.name = "ApiRequestError";
  }
}

async function requestJson<T>(url: string, init?: RequestInit): Promise<T> {
  const response = await fetch(url, {
    credentials: "include",
    cache: "no-store",
    ...init,
    headers: {
      Accept: "application/json",
      ...(init?.body ? { "Content-Type": "application/json" } : {}),
      ...(init?.headers ?? {}),
    },
  });

  if (!response.ok) {
    let message = `Request failed (${response.status})`;
    try {
      const data = (await response.json()) as { message?: string };
      if (data?.message) message = data.message;
    } catch {
      // keep fallback
    }
    throw new ApiRequestError(response.status, message);
  }

  return (await response.json()) as T;
}

export function fetchFarmerDashboardOverview(): Promise<FarmerPortalOverviewData> {
  return requestJson<FarmerPortalOverviewData>("/api/farmer/dashboard");
}

export function fetchFarmerIntelligence(): Promise<FarmerIntelligenceData> {
  return requestJson<FarmerIntelligenceData>("/api/farmer/intelligence");
}

export function fetchNotifications(): Promise<NotificationListResponse> {
  return requestJson<NotificationListResponse>("/api/notifications");
}

export function markNotificationRead(id: number): Promise<NotificationItem> {
  return requestJson<NotificationItem>(`/api/notifications/${id}/read`, {
    method: "POST",
  });
}

export function markAllNotificationsRead(): Promise<{ updatedCount: number }> {
  return requestJson<{ updatedCount: number }>("/api/notifications/read-all", {
    method: "POST",
  });
}

export function formatShortDate(isoValue: string | null | undefined, locale: string): string {
  if (!isoValue) return "—";
  const parsed = new Date(isoValue);
  if (Number.isNaN(parsed.getTime())) return isoValue;
  const intlLocale = locale === "hi" ? "hi-IN" : locale === "mr" ? "mr-IN" : "en-IN";
  return new Intl.DateTimeFormat(intlLocale, {
    day: "numeric",
    month: "short",
    year: "numeric",
  }).format(parsed);
}

export function statusBadgeTone(
  status: string
): "success" | "warning" | "neutral" | "danger" | "info" {
  switch (status) {
    case "AVAILABLE":
    case "DELIVERED":
    case "VERIFIED":
    case "ACCEPTED":
    case "CONVERTED":
      return "success";
    case "RESERVED":
    case "PARTIALLY_ALLOCATED":
    case "PENDING":
    case "AGGREGATING":
    case "DISPATCHED":
      return "warning";
    case "CONFIRMED":
    case "SUGGESTED":
    case "VIEWED":
      return "info";
    case "CANCELLED":
    case "REJECTED":
    case "EXPIRED":
      return "danger";
    default:
      return "neutral";
  }
}

export function exportRowsToCsv(
  filename: string,
  headers: string[],
  rows: Array<Array<string | number | null | undefined>>
): void {
  const escape = (val: string | number | null | undefined) => {
    const str = val === null || val === undefined ? "" : String(val);
    if (/[",\n]/.test(str)) {
      return `"${str.replace(/"/g, '""')}"`;
    }
    return str;
  };
  const csv = [headers.map(escape).join(",")]
    .concat(rows.map((r) => r.map(escape).join(",")))
    .join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.setAttribute("download", filename);
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}
