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
        icon: TrendingUp,
        implemented: false,
      },
      {
        id: "activityOverview",
        labelKey: "items.activityOverview",
        icon: Compass,
        implemented: false,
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
        icon: ShieldCheck,
        implemented: false,
      },
      {
        id: "browseFarmers",
        labelKey: "items.browseFarmers",
        icon: Sprout,
        implemented: false,
      },
      {
        id: "nearbySuppliers",
        labelKey: "items.nearbySuppliers",
        icon: MapPin,
        implemented: false,
      },
      {
        id: "recommendedSupplies",
        labelKey: "items.recommendedSupplies",
        icon: Sparkles,
        implemented: false,
      },
      {
        id: "savedProducts",
        labelKey: "items.savedProducts",
        icon: Bookmark,
        implemented: false,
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
        href: "/buyer/requirements",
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
        icon: Inbox,
        implemented: false,
      },
      {
        id: "supplierApplications",
        labelKey: "items.supplierApplications",
        icon: UserCheck,
        implemented: false,
      },
      {
        id: "requirementPerformance",
        labelKey: "items.requirementPerformance",
        icon: BarChart3,
        implemented: false,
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
        icon: Gavel,
        implemented: false,
      },
      {
        id: "mySentOffers",
        labelKey: "items.mySentOffers",
        icon: Send,
        implemented: false,
      },
      {
        id: "activeNegotiations",
        labelKey: "items.activeNegotiations",
        icon: Handshake,
        implemented: false,
      },
      {
        id: "negotiationHistory",
        labelKey: "items.negotiationHistory",
        icon: History,
        implemented: false,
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
        icon: CheckCircle2,
        implemented: false,
      },
      {
        id: "orderTracking",
        labelKey: "items.orderTracking",
        icon: Truck,
        implemented: false,
      },
      {
        id: "completedOrders",
        labelKey: "items.completedOrders",
        icon: PackageCheck,
        implemented: false,
      },
      {
        id: "cancelledOrders",
        labelKey: "items.cancelledOrders",
        icon: XCircle,
        implemented: false,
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
        icon: CalendarClock,
        implemented: false,
      },
      {
        id: "deliveryTracking",
        labelKey: "items.deliveryTracking",
        icon: Truck,
        implemented: false,
      },
      {
        id: "qualityInspection",
        labelKey: "items.qualityInspection",
        icon: ClipboardCheck,
        implemented: false,
      },
      {
        id: "quantityVerification",
        labelKey: "items.quantityVerification",
        icon: Scale,
        implemented: false,
      },
      {
        id: "deliveryIssues",
        labelKey: "items.deliveryIssues",
        icon: AlertTriangle,
        implemented: false,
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
        icon: Wallet,
        implemented: false,
      },
      {
        id: "pendingPayments",
        labelKey: "items.pendingPayments",
        icon: CreditCard,
        implemented: false,
      },
      {
        id: "transactions",
        labelKey: "items.transactions",
        icon: ReceiptText,
        implemented: false,
      },
      {
        id: "invoicesReceipts",
        labelKey: "items.invoicesReceipts",
        icon: FileText,
        implemented: false,
      },
      {
        id: "refundsDisputes",
        labelKey: "items.refundsDisputes",
        icon: Percent,
        implemented: false,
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
        icon: Store,
        implemented: false,
      },
      {
        id: "preferredSuppliers",
        labelKey: "items.preferredSuppliers",
        icon: Star,
        implemented: false,
      },
      {
        id: "supplierPerformance",
        labelKey: "items.supplierPerformance",
        icon: Award,
        implemented: false,
      },
      {
        id: "supplierConnections",
        labelKey: "items.supplierConnections",
        icon: Handshake,
        implemented: false,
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
        icon: MessageSquare,
        implemented: false,
      },
      {
        id: "supportComplaints",
        labelKey: "items.supportComplaints",
        icon: HelpCircle,
        implemented: false,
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

export function isBuyerNavItemActive(pathname: string, href?: string): boolean {
  if (!href) return false;
  if (pathname === href) return true;
  if (href === "/buyer/requirements" && pathname === "/buyer/requirements/create") {
    return false;
  }
  return pathname.startsWith(`${href}/`);
}

export function resolveActiveBuyerNavMatch(pathname: string): {
  group: BuyerNavGroup | null;
  item: BuyerNavItem | null;
} {
  let bestGroup: BuyerNavGroup | null = null;
  let bestItem: BuyerNavItem | null = null;
  let bestLen = -1;

  for (const group of BUYER_NAV_GROUPS) {
    for (const item of group.items) {
      if (!item.href) continue;
      if (isBuyerNavItemActive(pathname, item.href) && item.href.length > bestLen) {
        bestGroup = group;
        bestItem = item;
        bestLen = item.href.length;
      }
    }
  }

  return { group: bestGroup, item: bestItem };
}
