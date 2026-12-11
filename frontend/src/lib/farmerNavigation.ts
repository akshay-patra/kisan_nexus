import type { LucideIcon } from "lucide-react";
import {
  Activity,
  Award,
  BarChart3,
  Bell,
  Building2,
  CalendarClock,
  ClipboardCheck,
  CreditCard,
  FileCheck2,
  FileSpreadsheet,
  FileText,
  Gavel,
  Handshake,
  HelpCircle,
  History,
  IndianRupee,
  LayoutDashboard,
  Lightbulb,
  LineChart,
  Lock,
  MapPin,
  MessageSquare,
  MessageSquarePlus,
  Package,
  PlusCircle,
  ReceiptText,
  Settings,
  ShieldCheck,
  ShoppingBag,
  Sparkles,
  Sprout,
  Store,
  Tractor,
  TrendingUp,
  Truck,
  UserCircle,
  Wallet,
} from "lucide-react";

export type FarmerNavGroupId =
  | "overview"
  | "farmIntelligence"
  | "myFarm"
  | "supplyManagement"
  | "marketplace"
  | "bidsOrders"
  | "logistics"
  | "finance"
  | "communication"
  | "account";

export interface FarmerNavItem {
  id: string;
  labelKey: string;
  href?: string;
  action?: "logout";
  icon: LucideIcon;
  implemented?: boolean;
}

export interface FarmerNavGroup {
  id: FarmerNavGroupId;
  labelKey: string;
  items: FarmerNavItem[];
}

export const FARMER_NAV_GROUPS: FarmerNavGroup[] = [
  {
    id: "overview",
    labelKey: "groups.overview",
    items: [
      {
        id: "dashboard",
        labelKey: "items.dashboard",
        href: "/farmer/dashboard",
        icon: LayoutDashboard,
        implemented: true,
      },
      {
        id: "supplyOverview",
        labelKey: "items.supplyOverview",
        href: "/farmer/dashboard/supply",
        icon: Package,
        implemented: true,
      },
      {
        id: "ordersOverview",
        labelKey: "items.ordersOverview",
        href: "/farmer/dashboard/orders",
        icon: ShoppingBag,
        implemented: true,
      },
      {
        id: "earningsOverviewSub",
        labelKey: "items.earningsOverview",
        href: "/farmer/dashboard/earnings",
        icon: IndianRupee,
        implemented: true,
      },
    ],
  },
  {
    id: "farmIntelligence",
    labelKey: "groups.farmIntelligence",
    items: [
      {
        id: "intelligenceOverview",
        labelKey: "items.farmIntelligence",
        href: "/farmer/intelligence",
        icon: Activity,
        implemented: true,
      },
      {
        id: "supplyAnalytics",
        labelKey: "items.supplyAnalytics",
        href: "/farmer/intelligence/supply",
        icon: BarChart3,
        implemented: true,
      },
      {
        id: "cropAnalytics",
        labelKey: "items.cropAnalytics",
        href: "/farmer/intelligence/crops",
        icon: Sprout,
        implemented: true,
      },
      {
        id: "salesTrends",
        labelKey: "items.salesTrends",
        href: "/farmer/intelligence/sales",
        icon: LineChart,
        implemented: true,
      },
      {
        id: "buyerDemandInsights",
        labelKey: "items.buyerDemandInsights",
        href: "/farmer/intelligence/demand",
        icon: Store,
        implemented: true,
      },
      {
        id: "marketPriceInsights",
        labelKey: "items.marketPriceInsights",
        href: "/farmer/intelligence/prices",
        icon: TrendingUp,
        implemented: true,
      },
      {
        id: "smartRecommendations",
        labelKey: "items.smartRecommendations",
        href: "/farmer/intelligence/recommendations",
        icon: Lightbulb,
        implemented: true,
      },
      {
        id: "reportsAnalytics",
        labelKey: "items.reportsAnalytics",
        href: "/farmer/intelligence/reports",
        icon: FileSpreadsheet,
        implemented: true,
      },
    ],
  },
  {
    id: "myFarm",
    labelKey: "groups.myFarm",
    items: [
      {
        id: "farmerProfile",
        labelKey: "items.farmerProfile",
        href: "/farmer/profile",
        icon: UserCircle,
        implemented: true,
      },
      {
        id: "farmDetails",
        labelKey: "items.farmDetails",
        href: "/farmer/farms",
        icon: Tractor,
      },
      {
        id: "cropsCultivation",
        labelKey: "items.cropsCultivation",
        href: "/farmer/crops",
        icon: Sprout,
      },
      {
        id: "documents",
        labelKey: "items.documents",
        href: "/farmer/documents",
        icon: FileText,
      },
    ],
  },
  {
    id: "supplyManagement",
    labelKey: "groups.supplyManagement",
    items: [
      {
        id: "mySupplies",
        labelKey: "items.mySupplies",
        href: "/farmer/supply",
        icon: Package,
        implemented: true,
      },
      {
        id: "addSupply",
        labelKey: "items.addSupply",
        href: "/farmer/supply/add",
        icon: PlusCircle,
        implemented: true,
      },
      {
        id: "verifiedHarvest",
        labelKey: "items.verifiedHarvest",
        href: "/farmer/harvest",
        icon: Award,
      },
      {
        id: "supplyVerification",
        labelKey: "items.supplyVerification",
        href: "/farmer/supply/verification",
        icon: ShieldCheck,
      },
    ],
  },
  {
    id: "marketplace",
    labelKey: "groups.marketplace",
    items: [
      {
        id: "discoverBuyers",
        labelKey: "items.discoverBuyers",
        href: "/farmer/buyers",
        icon: Store,
      },
      {
        id: "buyerRequirements",
        labelKey: "items.buyerRequirements",
        href: "/farmer/requirements",
        icon: FileCheck2,
      },
      {
        id: "smartMatching",
        labelKey: "items.smartMatching",
        href: "/farmer/matches",
        icon: Sparkles,
        implemented: true,
      },
      {
        id: "buyerInquiries",
        labelKey: "items.buyerInquiries",
        href: "/farmer/inquiries",
        icon: MessageSquarePlus,
      },
    ],
  },
  {
    id: "bidsOrders",
    labelKey: "groups.bidsOrders",
    items: [
      {
        id: "myBids",
        labelKey: "items.myBids",
        href: "/farmer/bids",
        icon: Gavel,
      },
      {
        id: "negotiations",
        labelKey: "items.negotiations",
        href: "/farmer/negotiations",
        icon: Handshake,
      },
      {
        id: "activeOrders",
        labelKey: "items.activeOrders",
        href: "/farmer/orders",
        icon: ShoppingBag,
        implemented: true,
      },
      {
        id: "orderHistory",
        labelKey: "items.orderHistory",
        href: "/farmer/orders/history",
        icon: History,
      },
    ],
  },
  {
    id: "logistics",
    labelKey: "groups.logistics",
    items: [
      {
        id: "pickupSchedule",
        labelKey: "items.pickupSchedule",
        href: "/farmer/logistics/pickups",
        icon: CalendarClock,
      },
      {
        id: "deliveryTracking",
        labelKey: "items.deliveryTracking",
        href: "/farmer/logistics",
        icon: Truck,
      },
      {
        id: "collectionCentres",
        labelKey: "items.collectionCentres",
        href: "/farmer/logistics/centres",
        icon: MapPin,
      },
    ],
  },
  {
    id: "finance",
    labelKey: "groups.finance",
    items: [
      {
        id: "earningsOverview",
        labelKey: "items.earningsOverview",
        href: "/farmer/earnings",
        icon: IndianRupee,
      },
      {
        id: "payments",
        labelKey: "items.payments",
        href: "/farmer/payments",
        icon: CreditCard,
      },
      {
        id: "settlements",
        labelKey: "items.settlements",
        href: "/farmer/settlements",
        icon: Wallet,
      },
      {
        id: "transactionHistory",
        labelKey: "items.transactionHistory",
        href: "/farmer/transactions",
        icon: ReceiptText,
      },
    ],
  },
  {
    id: "communication",
    labelKey: "groups.communication",
    items: [
      {
        id: "notifications",
        labelKey: "items.notifications",
        href: "/farmer/notifications",
        icon: Bell,
      },
      {
        id: "messages",
        labelKey: "items.messages",
        href: "/farmer/messages",
        icon: MessageSquare,
      },
      {
        id: "helpSupport",
        labelKey: "items.helpSupport",
        href: "/farmer/support",
        icon: HelpCircle,
      },
    ],
  },
  {
    id: "account",
    labelKey: "groups.account",
    items: [
      {
        id: "settings",
        labelKey: "items.settings",
        href: "/farmer/settings",
        icon: Settings,
      },
      {
        id: "security",
        labelKey: "items.security",
        href: "/farmer/security",
        icon: Lock,
      },
      {
        id: "logout",
        labelKey: "items.logout",
        action: "logout",
        icon: Building2,
      },
    ],
  },
];

const ALL_NAV_HREFS = FARMER_NAV_GROUPS.flatMap((group) =>
  group.items.map((item) => item.href).filter((href): href is string => Boolean(href))
);

/**
 * Matches the longest specific route first so nested routes such as `/farmer/supply/add`
 * or `/farmer/orders/history` never highlight parent siblings like `/farmer/supply`.
 */
export function resolveActiveNavMatch(pathname: string): {
  group: FarmerNavGroup | null;
  item: FarmerNavItem | null;
} {
  let bestGroup: FarmerNavGroup | null = null;
  let bestItem: FarmerNavItem | null = null;
  let bestLength = -1;

  for (const group of FARMER_NAV_GROUPS) {
    for (const item of group.items) {
      if (!item.href) continue;
      const exactMatch = pathname === item.href;
      const nestedMatch = pathname.startsWith(`${item.href}/`);
      if (exactMatch || nestedMatch) {
        if (item.href.length > bestLength) {
          bestLength = item.href.length;
          bestGroup = group;
          bestItem = item;
        }
      }
    }
  }

  return { group: bestGroup, item: bestItem };
}

export function isFarmerNavItemActive(pathname: string, itemHref?: string): boolean {
  if (!itemHref) return false;
  if (pathname === itemHref) return true;
  if (!pathname.startsWith(`${itemHref}/`)) return false;
  return !ALL_NAV_HREFS.some(
    (otherHref) =>
      otherHref !== itemHref &&
      otherHref.length > itemHref.length &&
      (pathname === otherHref || pathname.startsWith(`${otherHref}/`))
  );
}

export { ClipboardCheck };
