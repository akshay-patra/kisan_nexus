"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import Image from "next/image";
import {
  FormEvent,
  useEffect,
  useRef,
  useState,
  useSyncExternalStore,
} from "react";
import { RequireAuth } from "@/components/auth/RequireAuth";
import { DemoModuleUnavailable } from "@/components/DemoModuleUnavailable";
import { useAuth } from "@/lib/auth/AuthContext";
import {
  Bell,
  Building2,
  ChevronDown,
  LogOut,
  Menu,
  PanelLeftClose,
  PanelLeftOpen,
  Search,
  ShieldCheck,
  UserCircle,
} from "lucide-react";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { BuyerBreadcrumbs, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  BUYER_NAV_GROUPS,
  isBuyerNavItemActive,
  resolveActiveBuyerNavMatch,
} from "@/lib/buyerNavigation";
import {
  getVisibleBuyerNavGroups,
  isBuyerRouteVisible,
} from "@/lib/mvpVisibility";
import {
  fetchBuyerNotifications,
  fetchBuyerProfile,
  markAllBuyerNotificationsRead,
  markBuyerNotificationRead,
  type BuyerProfileData,
  type NotificationItem,
} from "@/lib/buyerPortalApi";
import { formatShortDate } from "@/lib/farmerPortalApi";

function subscribeToHashChange(onStoreChange: () => void) {
  window.addEventListener("hashchange", onStoreChange);
  window.addEventListener("popstate", onStoreChange);
  return () => {
    window.removeEventListener("hashchange", onStoreChange);
    window.removeEventListener("popstate", onStoreChange);
  };
}

function getHashSnapshot() {
  return window.location.hash;
}

export default function BuyerLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const pathname = usePathname();
  const router = useRouter();
  const hash = useSyncExternalStore(
    subscribeToHashChange,
    getHashSnapshot,
    () => ""
  );
  const { user, logout: authLogout } = useAuth();
  const { locale } = useI18n();
  const tPortal = useTranslations("buyer.portal");
  const tCommon = useTranslations("common");

  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [hashOverride, setHashOverride] = useState<string | null>(null);
  const [desktopCollapsed, setDesktopCollapsed] = useState(false);
  const [groupOverrides, setGroupOverrides] = useState<Record<string, boolean>>({});
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [profileMenuOpen, setProfileMenuOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);
  const [searchQuery, setSearchQuery] = useState("");
  const headerControlsRef = useRef<HTMLDivElement | null>(null);

  const [buyerProfile, setBuyerProfile] = useState<BuyerProfileData | null>(null);
  const [notificationState, setNotificationState] = useState<{
    ownerId: number | null;
    items: NotificationItem[];
    unreadCount: number;
    loading: boolean;
  }>({
    ownerId: null,
    items: [],
    unreadCount: 0,
    loading: false,
  });

  useEffect(() => {
    const clearHashOverride = () => setHashOverride(null);
    window.addEventListener("hashchange", clearHashOverride);
    window.addEventListener("popstate", clearHashOverride);
    return () => {
      window.removeEventListener("hashchange", clearHashOverride);
      window.removeEventListener("popstate", clearHashOverride);
    };
  }, []);

  const activeUserId = user?.userId ?? null;
  const displayName = user?.fullName || tCommon("roles.buyer");
  const orgName = buyerProfile?.organizationName || buyerProfile?.name || displayName;
  const profileSecondaryText =
    user?.email || user?.mobileNumber || tCommon("roles.buyer");

  const notifications =
    activeUserId && notificationState.ownerId === activeUserId
      ? notificationState.items
      : [];
  const unreadCount =
    activeUserId && notificationState.ownerId === activeUserId
      ? notificationState.unreadCount
      : 0;
  const notificationsLoading = Boolean(activeUserId && notificationState.loading);

  useEffect(() => {
    if (!activeUserId) return;
    let cancelled = false;

    void Promise.resolve().then(async () => {
      if (cancelled) return;
      setNotificationState((prev) => ({
        ownerId: activeUserId,
        items: prev.ownerId === activeUserId ? prev.items : [],
        unreadCount: prev.ownerId === activeUserId ? prev.unreadCount : 0,
        loading: true,
      }));
      try {
        const [notifRes, profileRes] = await Promise.all([
          fetchBuyerNotifications(),
          fetchBuyerProfile().catch(() => null),
        ]);
        if (cancelled) return;
        setNotificationState({
          ownerId: activeUserId,
          items: notifRes.items ?? [],
          unreadCount: notifRes.unreadCount ?? 0,
          loading: false,
        });
        if (profileRes) {
          setBuyerProfile(profileRes);
        }
      } catch {
        if (cancelled) return;
        setNotificationState({
          ownerId: activeUserId,
          items: [],
          unreadCount: 0,
          loading: false,
        });
      }
    });

    return () => {
      cancelled = true;
    };
  }, [activeUserId]);

  useEffect(() => {
    const handlePointerDown = (event: MouseEvent) => {
      if (
        headerControlsRef.current &&
        !headerControlsRef.current.contains(event.target as Node)
      ) {
        setNotificationsOpen(false);
        setProfileMenuOpen(false);
      }
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setMobileMenuOpen(false);
        setNotificationsOpen(false);
        setProfileMenuOpen(false);
      }
    };

    document.addEventListener("mousedown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("mousedown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, []);

  const handleMarkNotificationRead = async (item: NotificationItem) => {
    if (item.readAt) return;
    try {
      const updated = await markBuyerNotificationRead(item.id);
      setNotificationState((prev) => ({
        ...prev,
        items: prev.items.map((n) => (n.id === updated.id ? updated : n)),
        unreadCount: Math.max(0, prev.unreadCount - 1),
      }));
    } catch {
      // ignore read toggle failure silently
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await markAllBuyerNotificationsRead();
      const nowIso = new Date().toISOString();
      setNotificationState((prev) => ({
        ...prev,
        items: prev.items.map((n) => (n.readAt ? n : { ...n, readAt: nowIso })),
        unreadCount: 0,
      }));
    } catch {
      // ignore error silently
    }
  };

  const toggleGroup = (groupId: string, currentlyExpanded: boolean) => {
    setGroupOverrides((prev) => ({
      ...prev,
      [groupId]: !currentlyExpanded,
    }));
  };

  const handleSearchSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const q = searchQuery.trim();
    router.push(
      q ? `/buyer/marketplace?q=${encodeURIComponent(q)}` : "/buyer/marketplace"
    );
  };

  const handleLogout = async () => {
    if (loggingOut) return;
    setLoggingOut(true);
    setNotificationState({
      ownerId: null,
      items: [],
      unreadCount: 0,
      loading: false,
    });
    setBuyerProfile(null);
    await authLogout();
    setMobileMenuOpen(false);
    setProfileMenuOpen(false);
    setNotificationsOpen(false);
    router.replace("/login");
  };

  const activeHash = hashOverride ?? hash;
  const activeMatch = resolveActiveBuyerNavMatch(pathname, activeHash);
  const currentPageTitle = activeMatch.item
    ? tPortal(activeMatch.item.labelKey)
    : tPortal("items.dashboard");

  const breadcrumbItems = [
    {
      label: tPortal("breadcrumbHome"),
      href: "/buyer/dashboard",
    },
    ...(activeMatch.group
      ? [{ label: tPortal(activeMatch.group.labelKey) }]
      : []),
    ...(activeMatch.item
      ? [{ label: tPortal(activeMatch.item.labelKey) }]
      : []),
  ];

  const visibleNavGroups = getVisibleBuyerNavGroups(BUYER_NAV_GROUPS);
  const routeAllowed = isBuyerRouteVisible(pathname);

  // Commented by agent, reason: Replaced direct BUYER_NAV_GROUPS mapping with centralized getVisibleBuyerNavGroups for DEMO_MVP_MODE
  // {BUYER_NAV_GROUPS.map((group) => { ... })}
  // End commented by agent
  // Commented by agent, reason: Resolve min-h-svh/min-h-screen CSS conflict and use canonical Tailwind v4 classes (w-68, lg:w-19, sm:min-h-17, h-4.5, w-4.5, lg:pl-19, lg:pl-68)
  // min-h-svh min-h-screen, w-[272px], lg:w-[76px], sm:min-h-[68px], h-[18px], w-[18px], lg:pl-[76px], lg:pl-[272px]
  // End commented by agent
  return (
    <RequireAuth allowedRoles={["BUYER"]}>
      <div className="min-h-svh overflow-x-clip bg-[#F6F8F5] text-[#1E2933]">
        {/* Mobile Drawer Backdrop */}
        {mobileMenuOpen && (
          <div
            aria-hidden="true"
            className="fixed inset-0 z-40 bg-[#174B35]/40 backdrop-blur-[2px] lg:hidden"
            onClick={() => setMobileMenuOpen(false)}
          />
        )}

        {/* Buyer Procurement Command Center Sidebar */}
        <aside
          id="buyer-sidebar"
          aria-label={tPortal("portalName")}
          className={`fixed inset-y-0 left-0 z-50 flex h-svh flex-col border-r border-[#E5EAE5] bg-white shadow-[4px_0_24px_-12px_rgba(23,75,53,0.14)] transition-all duration-300 lg:translate-x-0 lg:shadow-none ${
            mobileMenuOpen ? "translate-x-0" : "-translate-x-full"
          } ${desktopCollapsed ? "w-68 lg:w-19" : "w-68"}`}
        >
          {/* Sidebar Brand & Collapse Control */}
          <div className="flex min-h-16 shrink-0 items-center justify-between gap-2 border-b border-[#E5EAE5] px-4 py-2.5 sm:min-h-17">
            <Link
              href="/buyer/dashboard"
              onClick={() => setMobileMenuOpen(false)}
              className={`flex items-center overflow-hidden rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${
                desktopCollapsed ? "lg:hidden" : ""
              }`}
            >
              <Image
                src="/kisan_nexus_sidebar_image.png"
                alt={tCommon("logoAlt")}
                width={561}
                height={260}
                priority
                className="h-11 w-auto max-w-40 object-contain sm:h-12"
              />
            </Link>

            {desktopCollapsed && (
              <Link
                href="/buyer/dashboard"
                title={tPortal("portalName")}
                className="hidden h-10 w-10 items-center justify-center rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] lg:mx-auto lg:flex"
              >
                <Image
                  src="/kisan_nexus_web_logo.png"
                  alt={tCommon("logoAlt")}
                  width={36}
                  height={36}
                  className="h-9 w-9 object-contain"
                />
              </Link>
            )}

            <button
              type="button"
              onClick={() => setMobileMenuOpen(false)}
              aria-label={tCommon("navigation.closeSidebarPanel")}
              title={tCommon("navigation.closeSidebarTitle")}
              className="flex h-9 w-9 items-center justify-center rounded-xl text-[#64748B] hover:bg-[#EAF7EF] hover:text-[#174B35] lg:hidden"
            >
              <PanelLeftClose className="h-5 w-5" />
            </button>

            {!desktopCollapsed && (
              <button
                type="button"
                onClick={() => setDesktopCollapsed(true)}
                aria-label={tPortal("collapseSidebar")}
                title={tPortal("collapseSidebar")}
                className="hidden h-8 w-8 shrink-0 items-center justify-center rounded-lg text-[#64748B] hover:bg-[#EAF7EF] hover:text-[#174B35] lg:flex"
              >
                <PanelLeftClose className="h-4.5 w-4.5" />
              </button>
            )}
          </div>

          {desktopCollapsed && (
            <div className="hidden justify-center border-b border-[#E5EAE5] py-2 lg:flex">
              <button
                type="button"
                onClick={() => setDesktopCollapsed(false)}
                aria-label={tPortal("expandSidebar")}
                title={tPortal("expandSidebar")}
                className="flex h-8 w-8 items-center justify-center rounded-lg text-[#64748B] hover:bg-[#EAF7EF] hover:text-[#174B35]"
              >
                <PanelLeftOpen className="h-4.5 w-4.5" />
              </button>
            </div>
          )}

          {/* Scrollable 11-Group Procurement Navigation */}
          <nav
            aria-label={tPortal("portalName")}
            className="flex-1 space-y-2 overflow-y-auto px-3 py-3.5"
          >
            {visibleNavGroups.map((group) => {
              const isActiveGroup = activeMatch.group?.id === group.id;
              const defaultExpanded =
                group.id === "procurementOverview" ||
                group.id === "productDiscovery" ||
                group.id === "purchaseRequirements" ||
                group.id === "ordersFulfilment" ||
                group.id === "accountManagement" ||
                isActiveGroup;
              const isExpanded = desktopCollapsed
                ? false
                : (groupOverrides[group.id] ?? defaultExpanded);

              if (desktopCollapsed) {
                return (
                  <div
                    key={group.id}
                    className="hidden flex-col items-center gap-1 border-b border-[#E5EAE5]/70 pb-2 last:border-b-0 lg:flex"
                  >
                    {group.items
                      .filter((item) => item.implemented)
                      .map((item) => {
                        const Icon = item.icon;
                        const active = isBuyerNavItemActive(pathname, item.href, activeHash);

                        if (item.action === "logout") {
                          return (
                            <button
                              key={item.id}
                              type="button"
                              onClick={handleLogout}
                              title={tPortal(item.labelKey)}
                              aria-label={tPortal(item.labelKey)}
                              className="flex h-9 w-9 items-center justify-center rounded-xl text-[#64748B] hover:bg-rose-50 hover:text-rose-600"
                            >
                              <Icon className="h-4.5 w-4.5" />
                            </button>
                          );
                        }

                        return (
                          <Link
                            key={item.id}
                            href={item.href ?? "/buyer/dashboard"}
                            title={tPortal(item.labelKey)}
                            aria-label={tPortal(item.labelKey)}
                            aria-current={active ? "page" : undefined}
                            onClick={() => {
                              const hashIndex = item.href?.indexOf("#") ?? -1;
                              setHashOverride(
                                hashIndex >= 0 ? item.href?.slice(hashIndex) ?? null : null
                              );
                            }}
                            className={`flex h-9 w-9 items-center justify-center rounded-xl transition-colors ${
                              active
                                ? "bg-[#087C53] text-white"
                                : "text-[#64748B] hover:bg-[#EAF7EF] hover:text-[#174B35]"
                            }`}
                          >
                            <Icon className="h-4.5 w-4.5" />
                          </Link>
                        );
                      })}
                  </div>
                );
              }

              return (
                <div key={group.id} className="space-y-1.5">
                  <button
                    type="button"
                    aria-expanded={isExpanded}
                    onClick={() => toggleGroup(group.id, isExpanded)}
                    className={`flex w-full items-center justify-between rounded-xl px-3 py-2 text-left text-[11px] font-bold uppercase tracking-[0.06em] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${
                      isActiveGroup
                        ? "bg-[#103D30] text-white shadow-xs ring-1 ring-[#0A2920]"
                        : "bg-[#1E2D27] text-[#E6F2EC] hover:bg-[#174B35] hover:text-white"
                    }`}
                  >
                    <span className="truncate">{tPortal(group.labelKey)}</span>
                    <ChevronDown
                      aria-hidden="true"
                      className={`h-3.5 w-3.5 shrink-0 transition-transform duration-200 ${
                        isExpanded ? "rotate-180" : ""
                      } ${isActiveGroup ? "text-[#86EFAC]" : "text-[#A7C4B5]"}`}
                    />
                  </button>

                  {isExpanded && (
                    <div className="space-y-1 rounded-xl border border-[#C3E3D0] bg-[#E8F5ED] p-1.5 shadow-[inset_0_1px_2px_rgba(16,61,48,0.06)]">
                      {group.items.map((item) => {
                        const Icon = item.icon;
                        const itemHref = item.href;
                        const active = isBuyerNavItemActive(pathname, itemHref, activeHash);

                        if (item.action === "logout") {
                          return (
                            <button
                              key={item.id}
                              type="button"
                              onClick={handleLogout}
                              disabled={loggingOut}
                              className="group flex min-h-9.5 w-full items-center gap-2.5 rounded-lg px-2.5 py-1.5 text-left text-[13px] font-medium text-rose-700 transition-colors hover:bg-rose-100/80 disabled:opacity-55"
                            >
                              <Icon className="h-4 w-4 shrink-0" />
                              <span className="truncate">{tPortal(item.labelKey)}</span>
                            </button>
                          );
                        }

                        if (!item.implemented || !itemHref) {
                          const disabledReason = item.disabledReasonKey
                            ? tPortal(item.disabledReasonKey)
                            : null;

                          return (
                            <div key={item.id}>
                              <div
                                aria-disabled="true"
                                title={disabledReason ?? undefined}
                                className="flex min-h-9 items-center justify-between gap-2 rounded-lg px-2.5 py-1.5 text-[12.5px] font-medium text-[#64748B]/80 opacity-75 cursor-not-allowed select-none"
                              >
                                <span className="flex min-w-0 items-center gap-2.5">
                                  <Icon className="h-3.5 w-3.5 shrink-0 text-[#64748B]/70" />
                                  <span className="truncate">{tPortal(item.labelKey)}</span>
                                </span>
                                <span className="shrink-0 rounded-full border border-[#C3E3D0] bg-white/80 px-1.5 py-0.5 text-[9.5px] font-bold uppercase tracking-wider text-[#64748B]">
                                  {tPortal("unavailableBadge")}
                                </span>
                              </div>
                              {disabledReason && (
                                <p className="px-3 pb-2 text-[11px] leading-4 text-[#64748B]">
                                  {disabledReason}
                                </p>
                              )}
                            </div>
                          );
                        }

                        return (
                          <Link
                            key={item.id}
                            href={itemHref}
                            aria-current={active ? "page" : undefined}
                            onClick={() => {
                              const hashIndex = itemHref.indexOf("#");
                              setHashOverride(hashIndex >= 0 ? itemHref.slice(hashIndex) : null);
                              setMobileMenuOpen(false);
                            }}
                            className={`group flex min-h-9.5 items-center gap-2.5 rounded-lg px-2.5 py-1.5 text-[13px] transition-all duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${
                              active
                                ? "bg-[#087C53] font-semibold text-white shadow-xs"
                                : "font-medium text-[#17352A] hover:bg-white hover:text-[#103D30] hover:shadow-xs"
                            }`}
                          >
                            <Icon
                              className={`h-4 w-4 shrink-0 ${
                                active
                                  ? "text-white"
                                  : "text-[#087C53] group-hover:text-[#103D30]"
                              }`}
                            />
                            <span className="truncate">{tPortal(item.labelKey)}</span>
                          </Link>
                        );
                      })}
                    </div>
                  )}
                </div>
              );
            })}
          </nav>

          {/* Bottom Buyer Organization Card */}
          <div
            className={`shrink-0 border-t border-[#E5EAE5] p-3 ${
              desktopCollapsed ? "lg:hidden" : ""
            }`}
          >
            <div className="flex items-center gap-2.5 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-2.5">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[#EAF7EF] text-[#174B35] ring-1 ring-[#168653]/15">
                <Building2 className="h-4.5 w-4.5" />
              </div>
              <div className="min-w-0 flex-1">
                <p className="truncate text-xs font-semibold text-[#1E2933]">{orgName}</p>
                <div className="mt-0.5 flex items-center gap-1.5">
                  <span className="text-[11px] text-[#64748B]">{tCommon("roles.buyer")}</span>
                  {buyerProfile?.verificationStatus && (
                    <BuyerStatusBadge status={buyerProfile.verificationStatus} />
                  )}
                </div>
              </div>
            </div>
          </div>
        </aside>

        {/* Main Content Area */}
        <div
          className={`flex min-h-svh flex-col transition-all duration-300 ${
            desktopCollapsed ? "lg:pl-19" : "lg:pl-68"
          }`}
        >
          {/* Sticky Buyer Procurement Header */}
          <header className="sticky top-0 z-30 border-b border-[#E5EAE5] bg-white/95 backdrop-blur">
            <div className="flex min-h-16 items-center justify-between gap-3 px-4 py-2 sm:min-h-17 sm:px-6 lg:px-8">
              {/* Left: Mobile Trigger, Brand & Current Context */}
              <div className="flex min-w-0 items-center gap-3">
                <button
                  type="button"
                  onClick={() => setMobileMenuOpen(true)}
                  aria-label={tCommon("navigation.openNavMenu")}
                  className="inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border border-[#E5EAE5] bg-white text-[#1E2933] hover:bg-[#F6F8F5] lg:hidden"
                >
                  <Menu className="h-5 w-5" />
                </button>

                <Link href="/buyer/dashboard" className="flex items-center gap-2.5 shrink-0 lg:hidden">
                  <Image
                    src="/kisan_nexus_web_logo.png"
                    alt={tCommon("logoAlt")}
                    width={32}
                    height={32}
                    className="h-8 w-8 rounded-lg object-contain"
                  />
                  <span className="text-sm font-bold text-[#174B35]">
                    {tCommon("brandName")}
                  </span>
                </Link>

                <div className="hidden min-w-0 sm:block">
                  <div className="flex items-center gap-2">
                    <h1 className="truncate text-base font-bold text-[#174B35]">
                      {currentPageTitle}
                    </h1>
                    <span className="hidden rounded-full border border-[#168653]/25 bg-[#EAF7EF] px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-[#174B35] xl:inline-flex">
                      {tPortal("portalName")}
                    </span>
                  </div>
                  <div className="mt-0.5 hidden md:block">
                    <BuyerBreadcrumbs items={breadcrumbItems} />
                  </div>
                </div>
              </div>

              {/* Right: Search, Language, Notifications, Buyer Profile Menu */}
              <div ref={headerControlsRef} className="flex items-center gap-2 sm:gap-2.5">
                <form onSubmit={handleSearchSubmit} className="relative hidden md:block">
                  <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
                  <input
                    type="search"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder={tPortal("searchPlaceholder")}
                    className="h-9.5 w-48 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] pl-9 pr-3 text-xs text-[#1E2933] placeholder:text-[#64748B] focus:w-64 focus:border-[#168653] focus:bg-white focus:outline-none transition-all"
                  />
                </form>

                <LanguageSwitcher variant="light" />

                {/* Notification Popover */}
                <div className="relative">
                  <button
                    type="button"
                    aria-label={tCommon("navigation.notifications")}
                    aria-expanded={notificationsOpen}
                    onClick={() => {
                      setNotificationsOpen((prev) => !prev);
                      setProfileMenuOpen(false);
                    }}
                    className="relative inline-flex h-10 w-10 items-center justify-center rounded-xl border border-[#E5EAE5] bg-white text-[#64748B] hover:border-[#168653]/35 hover:bg-[#EAF7EF]/45 hover:text-[#174B35]"
                  >
                    <Bell className="h-4.5 w-4.5" />
                    {unreadCount > 0 && (
                      <span className="absolute -right-1 -top-1 inline-flex min-w-5 items-center justify-center rounded-full bg-[#168653] px-1.5 py-0.5 text-[10px] font-bold leading-none text-white">
                        {unreadCount > 99 ? "99+" : unreadCount}
                      </span>
                    )}
                  </button>

                  {notificationsOpen && (
                    <div className="absolute right-0 mt-2 w-80 max-w-[calc(100vw-2rem)] rounded-2xl border border-[#E5EAE5] bg-white p-3 shadow-xl">
                      <div className="flex items-center justify-between border-b border-[#E5EAE5] pb-2.5">
                        <p className="text-xs font-bold text-[#174B35]">
                          {tPortal("notificationsTitle")}
                        </p>
                        {unreadCount > 0 && (
                          <button
                            type="button"
                            onClick={() => void handleMarkAllRead()}
                            className="text-[11px] font-semibold text-[#168653] hover:underline"
                          >
                            {tPortal("markAllRead")}
                          </button>
                        )}
                      </div>

                      <div className="mt-2 max-h-72 space-y-1.5 overflow-y-auto">
                        {notificationsLoading ? (
                          <div className="py-6 text-center text-xs text-[#64748B]">
                            {tCommon("actions.loading")}
                          </div>
                        ) : notifications.length === 0 ? (
                          <div className="py-6 text-center text-xs text-[#64748B]">
                            {tPortal("noNotifications")}
                          </div>
                        ) : (
                          notifications.slice(0, 8).map((item) => (
                            <button
                              key={item.id}
                              type="button"
                              onClick={() => void handleMarkNotificationRead(item)}
                              className={`w-full rounded-xl border p-2.5 text-left transition-colors ${
                                item.readAt
                                  ? "border-transparent bg-white hover:bg-[#F6F8F5]"
                                  : "border-[#168653]/20 bg-[#EAF7EF]/50 hover:bg-[#EAF7EF]"
                              }`}
                            >
                              <div className="flex items-start justify-between gap-2">
                                <p className="text-xs font-semibold text-[#1E2933] line-clamp-1">
                                  {item.title}
                                </p>
                                {!item.readAt && (
                                  <span className="mt-1 h-2 w-2 shrink-0 rounded-full bg-[#168653]" />
                                )}
                              </div>
                              <p className="mt-0.5 text-[11px] text-[#64748B] line-clamp-2">
                                {item.body}
                              </p>
                              <p className="mt-1 text-[10px] text-[#64748B]">
                                {formatShortDate(item.createdAt, locale)}
                              </p>
                            </button>
                          ))
                        )}
                      </div>
                    </div>
                  )}
                </div>

                {/* Buyer Profile Dropdown */}
                <div className="relative">
                  <button
                    type="button"
                    aria-expanded={profileMenuOpen}
                    onClick={() => {
                      setProfileMenuOpen((prev) => !prev);
                      setNotificationsOpen(false);
                    }}
                    className="inline-flex h-10 items-center gap-2 rounded-xl border border-[#E5EAE5] bg-white px-2.5 text-left hover:border-[#168653]/35 hover:bg-[#F6F8F5]"
                  >
                    <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-[#EAF7EF] text-[#174B35]">
                      <UserCircle className="h-4.5 w-4.5" />
                    </div>
                    <div className="hidden max-w-36 text-left sm:block">
                      <p className="truncate text-xs font-semibold text-[#1E2933]">
                        {displayName}
                      </p>
                      <p className="truncate text-[10px] text-[#64748B]">{orgName}</p>
                    </div>
                    <ChevronDown className="h-3.5 w-3.5 text-[#64748B]" />
                  </button>

                  {profileMenuOpen && (
                    <div className="absolute right-0 mt-2 w-64 rounded-2xl border border-[#E5EAE5] bg-white p-2 shadow-xl">
                      <div className="border-b border-[#E5EAE5] px-3 py-2.5">
                        <p className="truncate text-xs font-bold text-[#174B35]">{orgName}</p>
                        <p className="truncate text-[11px] text-[#64748B]">
                          {profileSecondaryText}
                        </p>
                      </div>
                      <div className="py-1.5 space-y-0.5">
                        <Link
                          href="/buyer/profile"
                          onClick={() => setProfileMenuOpen(false)}
                          className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-medium text-[#1E2933] hover:bg-[#EAF7EF] hover:text-[#174B35]"
                        >
                          <Building2 className="h-4 w-4 text-[#168653]" />
                          {tPortal("viewProfile")}
                        </Link>
                        <Link
                          href="/buyer/verification"
                          onClick={() => setProfileMenuOpen(false)}
                          className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-medium text-[#1E2933] hover:bg-[#EAF7EF] hover:text-[#174B35]"
                        >
                          <ShieldCheck className="h-4 w-4 text-[#168653]" />
                          {tPortal("items.businessVerification")}
                        </Link>
                        <Link
                          href="/buyer/settings"
                          onClick={() => setProfileMenuOpen(false)}
                          className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-medium text-[#1E2933] hover:bg-[#EAF7EF] hover:text-[#174B35]"
                        >
                          <ShieldCheck className="h-4 w-4 text-[#168653]" />
                          {tPortal("accountSettings")}
                        </Link>
                        <Link
                          href="/buyer/security"
                          onClick={() => setProfileMenuOpen(false)}
                          className="flex items-center gap-2.5 rounded-xl px-3 py-2 text-xs font-medium text-[#1E2933] hover:bg-[#EAF7EF] hover:text-[#174B35]"
                        >
                          <ShieldCheck className="h-4 w-4 text-[#168653]" />
                          {tPortal("securityNotice")}
                        </Link>
                      </div>
                      <div className="border-t border-[#E5EAE5] pt-1.5">
                        <button
                          type="button"
                          onClick={handleLogout}
                          disabled={loggingOut}
                          className="flex w-full items-center gap-2.5 rounded-xl px-3 py-2 text-left text-xs font-semibold text-rose-700 hover:bg-rose-50 disabled:opacity-55"
                        >
                          <LogOut className="h-4 w-4" />
                          {loggingOut ? tCommon("actions.loading") : tPortal("items.logout")}
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              </div>
            </div>
          </header>

          {/* Main Content Wrapper */}
          <main className="min-w-0 flex-1">
            {routeAllowed ? (
              children
            ) : (
              <DemoModuleUnavailable
                portalName="Buyer"
                dashboardHref="/buyer/dashboard"
                requestedPath={pathname}
              />
            )}
          </main>
        </div>
      </div>
    </RequireAuth>
  );
}
