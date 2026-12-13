import type { LucideIcon } from "lucide-react";
import {
  Activity,
  AlertTriangle,
  Award,
  BarChart3,
  Bell,
  Bookmark,
  Building2,
  CalendarClock,
  CheckCircle2,
  ClipboardCheck,
  ClipboardList,
  Compass,
  CreditCard,
  FileBarChart2,
  FileCheck2,
  FileText,
  Gavel,
  Handshake,
  HelpCircle,
  History,
  Inbox,
  LayoutDashboard,
  LineChart,
  Lock,
  LogOut,
  MapPin,
  MessageSquare,
  Package,
  PackageCheck,
  Percent,
  PlusCircle,
  ReceiptText,
  Scale,
  Send,
  Settings,
  ShieldCheck,
  ShoppingBag,
  Sparkles,
  Sprout,
  Star,
  Store,
  TrendingUp,
  Truck,
  UserCheck,
  Users,
  Wallet,
  XCircle,
} from "lucide-react";

export type BuyerNavGroupId =
  | "procurementOverview"
  | "productDiscovery"
  | "purchaseRequirements"
  | "offersNegotiations"
  | "ordersFulfilment"
  | "logisticsQuality"
  | "paymentsFinance"
  | "supplierNetwork"
  | "reportsAnalytics"
  | "communication"
  | "accountManagement";

export interface BuyerNavItem {
  id: string;
  labelKey: string;
  href?: string;
  action?: "logout";
  icon: LucideIcon;
  implemented: boolean;
  disabledReasonKey?: string;
}

export interface BuyerNavGroup {
  id: BuyerNavGroupId;
  code: string;
  labelKey: string;
  items: BuyerNavItem[];
}

export const BUYER_NAV_GROUPS: BuyerNavGroup[] = [
  {
    id: "procurementOverview",
    code: "01",
    labelKey: "groups.procurementOverview",
    items: [
      {
        id: "dashboard",
        labelKey: "items.dashboard",
        href: "/buyer/dashboard",
        icon: LayoutDashboard,
        implemented: true,
      },
      {
        id: "procurementIntelligence",
        labelKey: "items.procurementIntelligence",
        icon: Activity,
        implemented: false,
      },
      {
        id: "marketIntelligence",
        labelKey: "items.marketIntelligence",
        href: "/buyer/dashboard#market-intelligence",
        icon: TrendingUp,
        implemented: true,
      },
      {
        id: "activityOverview",
        labelKey: "items.activityOverview",
        href: "/buyer/dashboard#activity-overview",
        icon: Compass,
        implemented: true,
      },
    ],
  },
  {
    id: "productDiscovery",
    code: "02",
    labelKey: "groups.productDiscovery",
    items: [
      {
        id: "exploreProducts",
        labelKey: "items.exploreProducts",
        href: "/buyer/marketplace",
        icon: ShoppingBag,
        implemented: true,
      },
      {
        id: "verifiedHarvest",
        labelKey: "items.verifiedHarvest",
        href: "/buyer/marketplace/verified",
        icon: ShieldCheck,
        implemented: true,
      },
      {
        id: "browseFarmers",
        labelKey: "items.browseFarmers",
        href: "/buyer/marketplace/suppliers",
        icon: Sprout,
        implemented: true,
      },
      {
        id: "nearbySuppliers",
        labelKey: "items.nearbySuppliers",
        icon: MapPin,
        implemented: false,
        disabledReasonKey: "dependencies.nearbySuppliers",
      },
      {
        id: "recommendedSupplies",
        labelKey: "items.recommendedSupplies",
        href: "/buyer/dashboard#recommended-supplies",
        icon: Sparkles,
        implemented: true,
      },
      {
        id: "savedProducts",
        labelKey: "items.savedProducts",
        href: "/buyer/marketplace/saved",
        icon: Bookmark,
        implemented: true,
      },
    ],
  },
  {
    id: "purchaseRequirements",
    code: "03",
    labelKey: "groups.purchaseRequirements",
    items: [
      {
        id: "myRequirements",
        labelKey: "items.myRequirements",
        href: "/buyer/requirements#all",
        icon: ClipboardList,
        implemented: true,
      },
      {
        id: "createRequirement",
        labelKey: "items.createRequirement",
        href: "/buyer/requirements/create",
        icon: PlusCircle,
        implemented: true,
      },
      {
        id: "requirementResponses",
        labelKey: "items.requirementResponses",
        href: "/buyer/requirements#responses",
        icon: Inbox,
        implemented: true,
      },
      {
        id: "supplierApplications",
        labelKey: "items.supplierApplications",
        icon: UserCheck,
        implemented: false,
        disabledReasonKey: "dependencies.supplierApplications",
      },
      {
        id: "requirementPerformance",
        labelKey: "items.requirementPerformance",
        href: "/buyer/requirements#performance",
        icon: BarChart3,
        implemented: true,
      },
    ],
  },
  {
    id: "offersNegotiations",
    code: "04",
    labelKey: "groups.offersNegotiations",
    items: [
      {
        id: "receivedOffers",
        labelKey: "items.receivedOffers",
        href: "/buyer/offers",
        icon: Gavel,
        implemented: true,
      },
      {
        id: "mySentOffers",
        labelKey: "items.mySentOffers",
        href: "/buyer/offers",
        icon: Send,
        implemented: true,
      },
      {
        id: "activeNegotiations",
        labelKey: "items.activeNegotiations",
        href: "/buyer/offers",
        icon: Handshake,
        implemented: true,
      },
      {
        id: "negotiationHistory",
        labelKey: "items.negotiationHistory",
        href: "/buyer/offers",
        icon: History,
        implemented: true,
      },
    ],
  },
  {
    id: "ordersFulfilment",
    code: "05",
    labelKey: "groups.ordersFulfilment",
    items: [
      {
        id: "activeOrders",
        labelKey: "items.activeOrders",
        href: "/buyer/orders",
        icon: Package,
        implemented: true,
      },
      {
        id: "confirmedOrders",
        labelKey: "items.confirmedOrders",
        href: "/buyer/orders",
        icon: CheckCircle2,
        implemented: true,
      },
      {
        id: "orderTracking",
        labelKey: "items.orderTracking",
        href: "/buyer/orders",
        icon: Truck,
        implemented: true,
      },
      {
        id: "completedOrders",
        labelKey: "items.completedOrders",
        href: "/buyer/orders",
        icon: PackageCheck,
        implemented: true,
      },
      {
        id: "cancelledOrders",
        labelKey: "items.cancelledOrders",
        href: "/buyer/orders",
        icon: XCircle,
        implemented: true,
      },
    ],
  },
  {
    id: "logisticsQuality",
    code: "06",
    labelKey: "groups.logisticsQuality",
    items: [
      {
        id: "pickupScheduling",
        labelKey: "items.pickupScheduling",
        href: "/buyer/logistics",
        icon: CalendarClock,
        implemented: true,
      },
      {
        id: "deliveryTracking",
        labelKey: "items.deliveryTracking",
        href: "/buyer/logistics",
        icon: Truck,
        implemented: true,
      },
      {
        id: "qualityInspection",
        labelKey: "items.qualityInspection",
        href: "/buyer/logistics",
        icon: ClipboardCheck,
        implemented: true,
      },
      {
        id: "quantityVerification",
        labelKey: "items.quantityVerification",
        href: "/buyer/logistics",
        icon: Scale,
        implemented: true,
      },
      {
        id: "deliveryIssues",
        labelKey: "items.deliveryIssues",
        href: "/buyer/logistics",
        icon: AlertTriangle,
        implemented: true,
      },
    ],
  },
  {
    id: "paymentsFinance",
    code: "07",
    labelKey: "groups.paymentsFinance",
    items: [
      {
        id: "paymentOverview",
        labelKey: "items.paymentOverview",
        href: "/buyer/finance#payment-overview",
        icon: Wallet,
        implemented: true,
      },
      {
        id: "pendingPayments",
        labelKey: "items.pendingPayments",
        href: "/buyer/finance#pending-payments",
        icon: CreditCard,
        implemented: true,
      },
      {
        id: "transactions",
        labelKey: "items.transactions",
        href: "/buyer/finance#transactions",
        icon: ReceiptText,
        implemented: true,
      },
      {
        id: "invoicesReceipts",
        labelKey: "items.invoicesReceipts",
        href: "/buyer/finance#invoices-receipts",
        icon: FileText,
        implemented: true,
      },
      {
        id: "refundsDisputes",
        labelKey: "items.refundsDisputes",
        href: "/buyer/finance#refunds-disputes",
        icon: Percent,
        implemented: true,
      },
    ],
  },
  {
    id: "supplierNetwork",
    code: "08",
    labelKey: "groups.supplierNetwork",
    items: [
      {
        id: "mySuppliers",
        labelKey: "items.mySuppliers",
        href: "/buyer/supplier-network",
        icon: Store,
        implemented: true,
      },
      {
        id: "preferredSuppliers",
        labelKey: "items.preferredSuppliers",
        href: "/buyer/supplier-network",
        icon: Star,
        implemented: true,
      },
      {
        id: "supplierPerformance",
        labelKey: "items.supplierPerformance",
        href: "/buyer/supplier-network",
        icon: Award,
        implemented: true,
      },
      {
        id: "supplierConnections",
        labelKey: "items.supplierConnections",
        icon: Handshake,
        implemented: false,
      },
      {
        id: "supplierComparison",
        labelKey: "items.supplierComparison",
        href: "/buyer/marketplace#marketplace-results",
        icon: Scale,
        implemented: true,
      },
    ],
  },
  {
    id: "reportsAnalytics",
    code: "09",
    labelKey: "groups.reportsAnalytics",
    items: [
      {
        id: "procurementReports",
        labelKey: "items.procurementReports",
        icon: FileBarChart2,
        implemented: false,
      },
      {
        id: "purchaseHistory",
        labelKey: "items.purchaseHistory",
        icon: History,
        implemented: false,
      },
      {
        id: "priceComparison",
        labelKey: "items.priceComparison",
        icon: Scale,
        implemented: false,
      },
      {
        id: "spendingAnalytics",
        labelKey: "items.spendingAnalytics",
        icon: LineChart,
        implemented: false,
      },
      {
        id: "supplierAnalytics",
        labelKey: "items.supplierAnalytics",
        icon: BarChart3,
        implemented: false,
      },
    ],
  },
  {
    id: "communication",
    code: "10",
    labelKey: "groups.communication",
    items: [
      {
        id: "notifications",
        labelKey: "items.notifications",
        icon: Bell,
        implemented: false,
      },
      {
        id: "messages",
        labelKey: "items.messages",
        href: "/buyer/messages",
        icon: MessageSquare,
        implemented: true,
      },
      {
        id: "supportComplaints",
        labelKey: "items.supportComplaints",
        href: "/buyer/support",
        icon: HelpCircle,
        implemented: true,
      },
    ],
  },
  {
    id: "accountManagement",
    code: "11",
    labelKey: "groups.accountManagement",
    items: [
      {
        id: "businessProfile",
        labelKey: "items.businessProfile",
        href: "/buyer/profile",
        icon: Building2,
        implemented: true,
      },
      {
        id: "businessVerification",
        labelKey: "items.businessVerification",
        href: "/buyer/verification",
        icon: FileCheck2,
        implemented: true,
      },
      {
        id: "deliveryAddresses",
        labelKey: "items.deliveryAddresses",
        href: "/buyer/addresses",
        icon: MapPin,
        implemented: true,
      },
      {
        id: "staffPermissions",
        labelKey: "items.staffPermissions",
        icon: Users,
        implemented: false,
      },
      {
        id: "settings",
        labelKey: "items.settings",
        href: "/buyer/settings",
        icon: Settings,
        implemented: true,
      },
      {
        id: "security",
        labelKey: "items.security",
        href: "/buyer/security",
        icon: Lock,
        implemented: true,
      },
      {
        id: "logout",
        labelKey: "items.logout",
        action: "logout",
        icon: LogOut,
        implemented: true,
      },
    ],
  },
];

function hasActiveAnchorLink(pathname: string, hash: string): boolean {
  return BUYER_NAV_GROUPS.some((group) =>
    group.items.some((item) => {
      if (!item.implemented || !item.href) return false;
      const [route, anchor] = item.href.split("#", 2);
      return Boolean(anchor) && route === pathname && hash === `#${anchor}`;
    })
  );
}

export function isBuyerNavItemActive(
  pathname: string,
  href?: string,
  hash = ""
): boolean {
  if (!href) return false;
  const [route, anchor] = href.split("#", 2);
  if (anchor) return pathname === route && hash === `#${anchor}`;
  if (pathname === route) return !hasActiveAnchorLink(pathname, hash);
  if (route === "/buyer/requirements" && pathname === "/buyer/requirements/create") {
    return false;
  }
  return pathname.startsWith(`${route}/`);
}

export function resolveActiveBuyerNavMatch(pathname: string, hash = ""): {
  group: BuyerNavGroup | null;
  item: BuyerNavItem | null;
} {
  let bestGroup: BuyerNavGroup | null = null;
  let bestItem: BuyerNavItem | null = null;
  let bestLen = -1;

  for (const group of BUYER_NAV_GROUPS) {
    for (const item of group.items) {
      if (!item.href) continue;
      if (isBuyerNavItemActive(pathname, item.href, hash) && item.href.length > bestLen) {
        bestGroup = group;
        bestItem = item;
        bestLen = item.href.length;
      }
    }
  }

  return { group: bestGroup, item: bestItem };
}
