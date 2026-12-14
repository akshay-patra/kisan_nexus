import type { BuyerNavGroup } from "@/lib/buyerNavigation";
import type { FarmerNavGroup } from "@/lib/farmerNavigation";

/**
 * Centralized feature-visibility toggle for the focused Farmer-Buyer examination MVP.
 *
 * All deferred routes, controllers, services, and localization keys remain intact.
 * Set NEXT_PUBLIC_DEMO_MVP_MODE=false in frontend environment variables to restore
 * the full platform navigation and direct-route access without code rewrites.
 */
export const DEMO_MVP_MODE = process.env.NEXT_PUBLIC_DEMO_MVP_MODE !== "false";

const FARMER_HIDDEN_GROUP_IDS = new Set(["farmIntelligence", "finance"]);
const FARMER_HIDDEN_ITEM_IDS = new Set([
  "earningsOverviewSub",
  "discoverBuyers",
  "buyerInquiries",
  "buyerConnections",
  "collectionCentres",
  "messages",
  "helpCenter",
  "helpSupport",
  "complaints",
]);

const FARMER_HIDDEN_ROUTE_PREFIXES = [
  "/farmer/intelligence",
  "/farmer/earnings",
  "/farmer/payments",
  "/farmer/settlements",
  "/farmer/transactions",
  "/farmer/invoices",
  "/farmer/refunds",
  "/farmer/payout-settings",
  "/farmer/dashboard/earnings",
  "/farmer/logistics/centres",
  "/farmer/buyers",
  "/farmer/inquiries",
  "/farmer/connections",
  "/farmer/messages",
  "/farmer/help",
  "/farmer/support",
  "/farmer/complaints",
];

const BUYER_HIDDEN_GROUP_IDS = new Set([
  "paymentsFinance",
  "supplierNetwork",
  "reportsAnalytics",
  "communication",
]);

const BUYER_HIDDEN_ITEM_IDS = new Set([
  "marketIntelligence",
  "activityOverview",
  "supplierComparison",
  "confirmedOrders",
  "orderTracking",
  "cancelledOrders",
  "qualityInspection",
  "quantityVerification",
]);

const BUYER_HIDDEN_ROUTE_PREFIXES = [
  "/buyer/finance",
  "/buyer/supplier-network",
  "/buyer/messages",
  "/buyer/support",
];

export interface AdminNavItemConfig {
  id: string;
  href: string;
  labelKey: string;
}

export const ADMIN_NAV_ITEMS: AdminNavItemConfig[] = [
  { id: "dashboard", href: "/admin/dashboard", labelKey: "nav.dashboard" },
  { id: "users", href: "/admin/users", labelKey: "nav.users" },
  { id: "listings", href: "/admin/listings", labelKey: "nav.listings" },
  { id: "orders", href: "/admin/orders", labelKey: "nav.orders" },
  { id: "impact", href: "/admin/impact", labelKey: "nav.impact" },
  { id: "profile", href: "/admin/profile", labelKey: "nav.profile" },
];

const ADMIN_MVP_ITEM_IDS = new Set(["dashboard", "listings"]);
const ADMIN_HIDDEN_ROUTE_PREFIXES = [
  "/admin/users",
  "/admin/orders",
  "/admin/impact",
  "/admin/profile",
];

function matchesAnyPrefix(pathname: string, prefixes: string[]): boolean {
  const normalized = pathname.replace(/\/+$/, "") || "/";
  return prefixes.some(
    (prefix) => normalized === prefix || normalized.startsWith(`${prefix}/`)
  );
}

export function getVisibleFarmerNavGroups(
  groups: FarmerNavGroup[],
  demoMode: boolean = DEMO_MVP_MODE
): FarmerNavGroup[] {
  if (!demoMode) return groups;
  return groups
    .filter((group) => !FARMER_HIDDEN_GROUP_IDS.has(group.id))
    .map((group) => ({
      ...group,
      items: group.items.filter(
        (item) => item.implemented !== false && !FARMER_HIDDEN_ITEM_IDS.has(item.id)
      ),
    }))
    .filter((group) => group.items.length > 0);
}

export function getVisibleBuyerNavGroups(
  groups: BuyerNavGroup[],
  demoMode: boolean = DEMO_MVP_MODE
): BuyerNavGroup[] {
  if (!demoMode) return groups;
  return groups
    .filter((group) => !BUYER_HIDDEN_GROUP_IDS.has(group.id))
    .map((group) => ({
      ...group,
      items: group.items.filter(
        (item) => item.implemented && !BUYER_HIDDEN_ITEM_IDS.has(item.id)
      ),
    }))
    .filter((group) => group.items.length > 0);
}

export function getVisibleAdminNavItems(
  demoMode: boolean = DEMO_MVP_MODE
): AdminNavItemConfig[] {
  if (!demoMode) return ADMIN_NAV_ITEMS;
  return ADMIN_NAV_ITEMS.filter((item) => ADMIN_MVP_ITEM_IDS.has(item.id));
}

export function isFarmerRouteVisible(
  pathname: string,
  demoMode: boolean = DEMO_MVP_MODE
): boolean {
  if (!demoMode) return true;
  return !matchesAnyPrefix(pathname, FARMER_HIDDEN_ROUTE_PREFIXES);
}

export function isBuyerRouteVisible(
  pathname: string,
  demoMode: boolean = DEMO_MVP_MODE
): boolean {
  if (!demoMode) return true;
  return !matchesAnyPrefix(pathname, BUYER_HIDDEN_ROUTE_PREFIXES);
}

export function isAdminRouteVisible(
  pathname: string,
  demoMode: boolean = DEMO_MVP_MODE
): boolean {
  if (!demoMode) return true;
  return !matchesAnyPrefix(pathname, ADMIN_HIDDEN_ROUTE_PREFIXES);
}
