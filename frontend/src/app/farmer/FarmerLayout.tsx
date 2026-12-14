"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import Image from "next/image";
import { useEffect, useRef, useState } from "react";
import { RequireAuth } from "@/components/auth/RequireAuth";
import { DemoModuleUnavailable } from "@/components/DemoModuleUnavailable";
import { useAuth } from "@/lib/auth/AuthContext";
import {
  ArrowRight,
  Bell,
  ChevronDown,
  HelpCircle,
  Lock,
  LogOut,
  Menu,
  PanelLeftClose,
  PanelLeftOpen,
  Settings,
  UserCircle,
} from "lucide-react";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { FarmerBreadcrumbs } from "@/components/farmer/FarmerUi";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FARMER_NAV_GROUPS,
  isFarmerNavItemActive,
  resolveActiveNavMatch,
} from "@/lib/farmerNavigation";
import {
  DEMO_MVP_MODE,
  getVisibleFarmerNavGroups,
  isFarmerRouteVisible,
} from "@/lib/mvpVisibility";
import {
  fetchNotifications,
  formatShortDate,
  markAllNotificationsRead,
  markNotificationRead,
  type NotificationItem,
} from "@/lib/farmerPortalApi";

export default function FarmerLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  const pathname = usePathname();
  const router = useRouter();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [desktopCollapsed, setDesktopCollapsed] = useState(false);
  const [groupOverrides, setGroupOverrides] = useState<Record<string, boolean>>({});
  const [notificationsOpen, setNotificationsOpen] = useState(false);
  const [profileMenuOpen, setProfileMenuOpen] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);
  const headerControlsRef = useRef<HTMLDivElement | null>(null);

  const { user, logout: authLogout } = useAuth();
  const { locale } = useI18n();
  const tPortal = useTranslations("farmer.portal");
  const tCommon = useTranslations("common");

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

  const activeUserId = user?.userId ?? null;
  const displayName = user?.fullName || tCommon("roles.farmer");
  const profileSecondaryText =
    user?.mobileNumber || user?.email || tCommon("roles.farmer");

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
        const res = await fetchNotifications();
        if (cancelled) return;
        setNotificationState({
          ownerId: activeUserId,
          items: res.items ?? [],
          unreadCount: res.unreadCount ?? 0,
          loading: false,
        });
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

  const handleMarkNotificationRead = async (item: NotificationItem) => {
    if (item.readAt) return;
    try {
      const updated = await markNotificationRead(item.id);
      setNotificationState((prev) => ({
        ...prev,
        items: prev.items.map((n) => (n.id === updated.id ? updated : n)),
        unreadCount: Math.max(0, prev.unreadCount - 1),
      }));
    } catch {
      // ignore error silently
    }
  };

  const handleMarkAllRead = async () => {
    try {
      await markAllNotificationsRead();
      const nowIso = new Date().toISOString();
      setNotificationState((prev) => ({
        ...prev,
        items: prev.items.map((n) => (n.readAt ? n : { ...n, readAt: nowIso })),
        unreadCount: 0,
      }));
    } catch {
      // ignore
    }
  };

  const activeMatch = resolveActiveNavMatch(pathname);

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

  const toggleGroup = (groupId: string, currentlyExpanded: boolean) => {
    setGroupOverrides((prev) => ({
      ...prev,
      [groupId]: !currentlyExpanded,
    }));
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
    await authLogout();
    setMobileMenuOpen(false);
    setProfileMenuOpen(false);
    setNotificationsOpen(false);
    router.replace("/login");
  };

  const breadcrumbItems = [
    {
      label: tPortal("breadcrumbHome"),
      href: "/farmer/dashboard",
    },
    ...(activeMatch.group
      ? [{ label: tPortal(activeMatch.group.labelKey) }]
      : []),
    ...(activeMatch.item
      ? [{ label: tPortal(activeMatch.item.labelKey) }]
      : []),
  ];

  const visibleNavGroups = getVisibleFarmerNavGroups(FARMER_NAV_GROUPS);
  const routeAllowed = isFarmerRouteVisible(pathname);

  // Commented by agent, reason: Replaced direct FARMER_NAV_GROUPS mapping with centralized getVisibleFarmerNavGroups for DEMO_MVP_MODE
  // {FARMER_NAV_GROUPS.map((group) => { ... })}
  // End commented by agent
  // Commented by agent, reason: Resolve min-h-svh/min-h-screen CSS conflict and use canonical Tailwind v4 spacing classes (w-66, lg:w-19, sm:min-h-17, h-4.5, w-4.5, lg:pl-19, lg:pl-66, [&_select]:min-w-20.5, sm:[&_select]:min-w-24, sm:h-4.5, sm:w-4.5)
  // min-h-svh min-h-screen, w-[264px], lg:w-[76px], sm:min-h-[68px], h-[18px], w-[18px], lg:pl-[76px], lg:pl-[264px], [&_select]:min-w-[82px], sm:[&_select]:min-w-[96px], sm:h-[18px], sm:w-[18px]
  // End commented by agent
  return (
    <RequireAuth allowedRoles={["FARMER"]}>
      <div className="min-h-svh overflow-x-clip bg-[#F6F8F5] text-[#1E2933]">
        {/* Mobile Drawer Overlay */}
        {mobileMenuOpen && (
          <div
            aria-hidden="true"
            className="fixed inset-0 z-40 bg-[#174B35]/40 backdrop-blur-[2px] transition-opacity duration-200 lg:hidden"
            onClick={() => setMobileMenuOpen(false)}
          />
        )}

        {/* Portal Sidebar */}
        <aside
          id="farmer-sidebar"
          aria-label={tPortal("portalName")}
          className={`fixed inset-y-0 left-0 z-50 flex h-svh flex-col border-r border-[#E5EAE5] bg-white shadow-[4px_0_24px_-12px_rgba(23,75,53,0.14)] transition-all duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] lg:translate-x-0 lg:shadow-none ${mobileMenuOpen ? "translate-x-0" : "-translate-x-full"
            } ${desktopCollapsed ? "w-66 lg:w-19" : "w-66"}`}
        >
          {/* Sidebar Brand & Collapse Controls */}
          <div className="flex min-h-16 shrink-0 items-center justify-between gap-2 border-b border-[#E5EAE5] px-4 py-2.5 sm:min-h-17">
            <Link
              href="/farmer/dashboard"
              onClick={() => setMobileMenuOpen(false)}
              className={`flex items-center overflow-hidden rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${desktopCollapsed ? "lg:hidden" : ""
                }`}
            >
              <Image
                src="/kisan_nexus_sidebar_image.png"
                alt={tCommon("logoAlt")}
                width={561}
                height={260}
                priority
                className="h-11 w-auto max-w-40 object-contain transition-transform duration-200 hover:scale-[1.02] sm:h-12"
              />
            </Link>

            {desktopCollapsed && (
              <Link
                href="/farmer/dashboard"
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
              className="flex h-9 w-9 items-center justify-center rounded-xl text-[#64748B] transition-colors hover:bg-[#EAF7EF] hover:text-[#174B35] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] lg:hidden"
            >
              <PanelLeftClose className="h-5 w-5" />
            </button>

            {!desktopCollapsed && (
              <button
                type="button"
                onClick={() => setDesktopCollapsed(true)}
                aria-label={tPortal("collapseSidebar")}
                title={tPortal("collapseSidebar")}
                className="hidden h-8 w-8 shrink-0 items-center justify-center rounded-lg text-[#64748B] transition-colors hover:bg-[#EAF7EF] hover:text-[#174B35] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] lg:flex"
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
                className="flex h-8 w-8 items-center justify-center rounded-lg text-[#64748B] transition-colors hover:bg-[#EAF7EF] hover:text-[#174B35] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653]"
              >
                <PanelLeftOpen className="h-4.5 w-4.5" />
              </button>
            </div>
          )}

          {/* Collapsible 9-Group Navigation */}
          <nav
            aria-label={tPortal("portalName")}
            className="kn-farmer-nav-scroll flex-1 space-y-2 overflow-y-auto px-3 py-3.5"
          >
            {visibleNavGroups.map((group) => {
              const isActiveGroup = activeMatch.group?.id === group.id;
              const defaultExpanded =
                group.id === "overview" || isActiveGroup;
              const isExpanded = desktopCollapsed
                ? false
                : (groupOverrides[group.id] ?? defaultExpanded);

              if (desktopCollapsed) {
                return (
                  <div
                    key={group.id}
                    className="hidden flex-col items-center gap-1 border-b border-[#E5EAE5]/70 pb-2 last:border-b-0 lg:flex"
                  >
                    {group.items.map((item) => {
                      const Icon = item.action === "logout" ? LogOut : item.icon;
                      const active = isFarmerNavItemActive(pathname, item.href);

                      if (item.action === "logout") {
                        return (
                          <button
                            key={item.id}
                            type="button"
                            onClick={handleLogout}
                            title={tPortal(item.labelKey)}
                            aria-label={tPortal(item.labelKey)}
                            className="flex h-9 w-9 items-center justify-center rounded-xl text-[#64748B] transition-colors hover:bg-rose-50 hover:text-rose-600 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500"
                          >
                            <Icon className="h-4.5 w-4.5" />
                          </button>
                        );
                      }

                      return (
                        <Link
                          key={item.id}
                          href={item.href ?? "/farmer/dashboard"}
                          title={tPortal(item.labelKey)}
                          aria-label={tPortal(item.labelKey)}
                          aria-current={active ? "page" : undefined}
                          className={`flex h-9 w-9 items-center justify-center rounded-xl transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${active
                              ? "bg-[#EAF7EF] text-[#174B35] ring-1 ring-[#168653]/25"
                              : "text-[#64748B] hover:bg-[#F6F8F5] hover:text-[#174B35]"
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
                    className={`flex w-full items-center justify-between rounded-xl px-3 py-2 text-left text-[11px] font-bold uppercase tracking-[0.07em] transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${isActiveGroup
                        ? "bg-[#103D30] text-white shadow-xs ring-1 ring-[#0A2920]"
                        : "bg-[#1E2D27] text-[#E6F2EC] hover:bg-[#174B35] hover:text-white"
                      }`}
                  >
                    <span className="truncate">{tPortal(group.labelKey)}</span>
                    <ChevronDown
                      aria-hidden="true"
                      className={`h-3.5 w-3.5 shrink-0 transition-transform duration-200 ${isExpanded ? "rotate-180" : ""
                        } ${isActiveGroup ? "text-[#86EFAC]" : "text-[#A7C4B5]"}`}
                    />
                  </button>

                  {isExpanded && (
                    <div className="space-y-1 rounded-xl border border-[#C3E3D0] bg-[#E8F5ED] p-1.5 shadow-[inset_0_1px_2px_rgba(16,61,48,0.06)]">
                      {group.items.map((item) => {
                        const Icon = item.action === "logout" ? LogOut : item.icon;
                        const active = isFarmerNavItemActive(pathname, item.href);

                        if (item.action === "logout") {
                          return (
                            <button
                              key={item.id}
                              type="button"
                              onClick={handleLogout}
                              className="group flex min-h-9.5 w-full items-center gap-2.5 rounded-lg px-2.5 py-1.5 text-left text-[13px] font-medium text-rose-700 transition-colors hover:bg-rose-100/80 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500"
                            >
                              <Icon className="h-4 w-4 shrink-0" />
                              <span className="truncate">{tPortal(item.labelKey)}</span>
                            </button>
                          );
                        }

                        return (
                          <Link
                            key={item.id}
                            href={item.href ?? "/farmer/dashboard"}
                            aria-current={active ? "page" : undefined}
                            onClick={() => setMobileMenuOpen(false)}
                            className={`group relative flex min-h-9.5 items-center gap-2.5 rounded-lg px-2.5 py-1.5 text-[13px] transition-all duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${active
                                ? "bg-[#087C53] font-semibold text-white shadow-xs"
                                : "font-medium text-[#17352A] hover:bg-white hover:text-[#103D30] hover:shadow-xs"
                              }`}
                          >
                            <Icon
                              className={`h-4 w-4 shrink-0 transition-transform duration-150 group-hover:scale-105 ${active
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

          {/* Bottom Farmer Identity Footer */}
          <div
            className={`shrink-0 border-t border-[#E5EAE5] p-3 ${desktopCollapsed ? "lg:hidden" : ""
              }`}
          >
            <div className="flex items-center gap-2.5 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-2.5">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[#EAF7EF] text-[#168653] ring-1 ring-[#168653]/15">
                <UserCircle className="h-5 w-5" />
              </div>

              <div className="min-w-0 flex-1">
                <p className="truncate text-xs font-semibold text-[#1E2933]">
                  {displayName}
                </p>
                <p className="truncate text-[11px] text-[#64748B]">
                  {tCommon("roles.farmer")}
                </p>
              </div>

              <button
                type="button"
                disabled={loggingOut}
                onClick={handleLogout}
                title={tCommon("navigation.logout")}
                aria-label={tCommon("navigation.logout")}
                className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg text-[#64748B] transition-colors hover:bg-rose-50 hover:text-rose-600 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-rose-500 disabled:opacity-50"
              >
                <LogOut className="h-4 w-4" />
              </button>
            </div>
          </div>
        </aside>

        {/* Main Content Wrapper */}
        <div
          className={`flex min-h-svh min-w-0 flex-col transition-[padding-left] duration-300 ease-[cubic-bezier(0.22,1,0.36,1)] ${desktopCollapsed ? "lg:pl-19" : "lg:pl-66"
            }`}
        >
          {/* Top Global Header */}
          <header className="sticky top-0 z-30 flex min-h-16 items-center justify-between gap-2 border-b border-[#E5EAE5] bg-white/95 px-3 py-2 backdrop-blur-md sm:min-h-17 sm:px-6 sm:py-2.5 lg:px-8">
            {/* Left: mobile drawer button + brand + Farmer Portal identification */}
            <div className="flex min-w-0 items-center gap-2.5 sm:gap-3">
              <button
                type="button"
                onClick={() => {
                  setMobileMenuOpen(true);
                  setNotificationsOpen(false);
                  setProfileMenuOpen(false);
                }}
                aria-expanded={mobileMenuOpen}
                aria-controls="farmer-sidebar"
                className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl text-[#1E2933] transition-colors hover:bg-[#EAF7EF] active:scale-95 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] lg:hidden"
                aria-label={tCommon("navigation.openNavMenu")}
              >
                <Menu className="h-5 w-5" />
              </button>

              <Link
                href="/farmer/dashboard"
                className="flex min-w-0 items-center gap-2.5 rounded-xl py-0.5 pr-1 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653]"
              >
                <Image
                  src="/kisan_nexus_web_logo.png"
                  alt={tCommon("logoAlt")}
                  width={40}
                  height={40}
                  className="h-9 w-9 shrink-0 rounded-lg object-contain shadow-xs sm:h-10 sm:w-10"
                />
                <div className="hidden min-w-0 min-[370px]:block">
                  <p className="truncate text-sm font-bold leading-snug text-[#1E2933] sm:text-base">
                    {tCommon("brandName")}
                  </p>
                  <p className="mt-0.5 truncate text-[10px] font-semibold uppercase leading-normal tracking-wider text-[#168653]">
                    {tPortal("portalName")}
                  </p>
                </div>
              </Link>
            </div>

            {/* Right: Language switcher, notifications, profile menu */}
            <div
              ref={headerControlsRef}
              className="relative flex shrink-0 items-center gap-1.5 sm:gap-2.5"
            >
              <LanguageSwitcher
                variant="light"
                className="[&_select]:h-9 [&_select]:min-w-20.5 sm:[&_select]:min-w-24 [&_select]:border-[#E5EAE5] [&_select]:text-[#174B35] [&_select]:hover:bg-[#EAF7EF]/60 [&_select]:focus-visible:ring-[#168653]/50"
              />

              {/* Notifications Menu */}
              <div className="relative">
                <button
                  type="button"
                  onClick={() => {
                    setNotificationsOpen((prev) => !prev);
                    setProfileMenuOpen(false);
                  }}
                  aria-expanded={notificationsOpen}
                  aria-haspopup="dialog"
                  aria-label={tCommon("navigation.notifications")}
                  className={`relative flex h-9 w-9 items-center justify-center rounded-xl border transition-all duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] sm:h-10 sm:w-10 ${notificationsOpen
                      ? "border-[#168653]/40 bg-[#EAF7EF] text-[#174B35]"
                      : "border-[#E5EAE5] bg-white text-[#64748B] hover:border-[#168653]/30 hover:bg-[#F6F8F5] hover:text-[#174B35]"
                    }`}
                >
                  <Bell className="h-4.5 w-4.5" />
                  {unreadCount > 0 && (
                    <span
                      aria-label={String(unreadCount)}
                      className="absolute -right-1 -top-1 flex h-4 min-w-4 items-center justify-center rounded-full bg-[#168653] px-1 text-[10px] font-bold text-white"
                    >
                      {unreadCount > 9 ? "9+" : unreadCount}
                    </span>
                  )}
                </button>

                {notificationsOpen && (
                  <div
                    role="dialog"
                    aria-label={tCommon("navigation.notifications")}
                    className="kn-dropdown-in fixed left-3 right-3 top-16 z-50 rounded-2xl border border-[#E5EAE5] bg-white p-4 shadow-[0_18px_40px_-14px_rgba(23,75,53,0.22)] sm:absolute sm:left-auto sm:right-0 sm:top-full sm:mt-2 sm:w-80"
                  >
                    <div className="flex items-center justify-between border-b border-[#E5EAE5] pb-3">
                      <p className="text-sm font-semibold text-[#1E2933]">
                        {tCommon("navigation.notifications")}
                      </p>
                      {unreadCount > 0 && (
                        <button
                          type="button"
                          onClick={() => void handleMarkAllRead()}
                          className="text-xs font-semibold text-[#168653] hover:underline"
                        >
                          {tPortal("markAllRead")}
                        </button>
                      )}
                    </div>

                    {notificationsLoading ? (
                      <div className="space-y-2 py-4">
                        <div className="h-12 animate-pulse rounded-xl bg-[#F6F8F5]" />
                        <div className="h-12 animate-pulse rounded-xl bg-[#F6F8F5]" />
                      </div>
                    ) : notifications.length === 0 ? (
                      <div className="py-5 text-center">
                        <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#168653]">
                          <Bell className="h-4 w-4" />
                        </div>
                        <p className="mt-3 text-sm font-semibold text-[#1E2933]">
                          {tCommon("navigation.noNotificationsTitle")}
                        </p>
                        <p className="mt-1 text-xs leading-relaxed text-[#64748B]">
                          {tCommon("navigation.noNotificationsSubtitle")}
                        </p>
                      </div>
                    ) : (
                      <div className="mt-2 max-h-68 space-y-2 overflow-y-auto pr-1">
                        {notifications.slice(0, 6).map((item) => {
                          const isUnread = !item.readAt;
                          return (
                            <button
                              key={item.id}
                              type="button"
                              onClick={() => void handleMarkNotificationRead(item)}
                              className={`w-full rounded-xl border p-2.5 text-left transition-colors ${isUnread
                                  ? "border-[#168653]/25 bg-[#EAF7EF]/60 hover:bg-[#EAF7EF]"
                                  : "border-[#E5EAE5] bg-[#F6F8F5]/70 hover:bg-[#F6F8F5]"
                                }`}
                            >
                              <div className="flex items-start justify-between gap-2">
                                <p className="text-xs font-semibold text-[#1E2933]">
                                  {item.title}
                                </p>
                                {isUnread && (
                                  <span
                                    aria-hidden="true"
                                    className="mt-1 h-2 w-2 shrink-0 rounded-full bg-[#168653]"
                                  />
                                )}
                              </div>
                              <p className="mt-1 text-xs text-[#64748B]">{item.body}</p>
                              <p className="mt-1 text-[11px] text-[#64748B]">
                                {formatShortDate(item.createdAt, locale)}
                              </p>
                            </button>
                          );
                        })}
                      </div>
                    )}

                    <div className="border-t border-[#E5EAE5] pt-2.5">
                      <Link
                        href="/farmer/notifications"
                        onClick={() => setNotificationsOpen(false)}
                        className="flex items-center justify-between rounded-xl px-3 py-2 text-xs font-semibold text-[#168653] transition-colors hover:bg-[#EAF7EF]"
                      >
                        <span>{tPortal("openNotificationsCenter")}</span>
                        <ArrowRight className="h-3.5 w-3.5" />
                      </Link>
                    </div>
                  </div>
                )}
              </div>

              {/* Profile Dropdown */}
              <div className="relative">
                <button
                  type="button"
                  onClick={() => {
                    setProfileMenuOpen((prev) => !prev);
                    setNotificationsOpen(false);
                  }}
                  aria-expanded={profileMenuOpen}
                  aria-haspopup="menu"
                  aria-label={tCommon("navigation.accountMenu")}
                  className={`flex h-9 items-center gap-2 rounded-xl border px-1.5 transition-all duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] sm:h-10 sm:px-2.5 ${profileMenuOpen
                      ? "border-[#168653]/35 bg-[#EAF7EF] text-[#174B35]"
                      : "border-transparent hover:border-[#E5EAE5] hover:bg-[#F6F8F5]"
                    }`}
                >
                  <div className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-[#EAF7EF] text-[#168653] ring-1 ring-[#168653]/20 sm:h-8 sm:w-8">
                    <UserCircle className="h-4 w-4 sm:h-4.5 sm:w-4.5" />
                  </div>

                  <div className="hidden text-left md:block">
                    <p className="max-w-32 truncate text-sm font-semibold leading-tight text-[#1E2933]">
                      {displayName}
                    </p>
                    <p className="text-[11px] leading-tight text-[#64748B]">
                      {tCommon("roles.farmer")}
                    </p>
                  </div>

                  <ChevronDown
                    aria-hidden="true"
                    className={`hidden h-4 w-4 text-[#64748B] transition-transform duration-150 sm:block ${profileMenuOpen ? "rotate-180 text-[#174B35]" : ""
                      }`}
                  />
                </button>

                {profileMenuOpen && (
                  <div
                    role="menu"
                    aria-label={tCommon("navigation.accountMenu")}
                    className="kn-dropdown-in absolute right-0 top-full z-50 mt-2 w-60 max-w-[calc(100vw-1.5rem)] rounded-2xl border border-[#E5EAE5] bg-white p-2 shadow-[0_18px_40px_-14px_rgba(23,75,53,0.22)]"
                  >
                    <div className="border-b border-[#E5EAE5] px-3 py-2.5">
                      <p className="truncate text-sm font-semibold text-[#1E2933]">
                        {displayName}
                      </p>
                      <p className="mt-0.5 truncate text-xs text-[#64748B]">
                        {profileSecondaryText}
                      </p>
                    </div>

                    <div className="space-y-0.5 py-1.5">
                      <Link
                        role="menuitem"
                        href="/farmer/profile"
                        onClick={() => setProfileMenuOpen(false)}
                        className="flex min-h-9.5 items-center gap-2.5 rounded-xl px-3 py-1.5 text-sm font-medium text-[#1E2933] transition-colors hover:bg-[#EAF7EF]/70 hover:text-[#174B35]"
                      >
                        <UserCircle className="h-4 w-4 text-[#168653]" />
                        {tPortal("items.farmerProfile")}
                      </Link>
                      <Link
                        role="menuitem"
                        href="/farmer/settings"
                        onClick={() => setProfileMenuOpen(false)}
                        className="flex min-h-9.5 items-center gap-2.5 rounded-xl px-3 py-1.5 text-sm font-medium text-[#1E2933] transition-colors hover:bg-[#EAF7EF]/70 hover:text-[#174B35]"
                      >
                        <Settings className="h-4 w-4 text-[#168653]" />
                        {tPortal("items.settings")}
                      </Link>
                      <Link
                        role="menuitem"
                        href="/farmer/security"
                        onClick={() => setProfileMenuOpen(false)}
                        className="flex min-h-9.5 items-center gap-2.5 rounded-xl px-3 py-1.5 text-sm font-medium text-[#1E2933] transition-colors hover:bg-[#EAF7EF]/70 hover:text-[#174B35]"
                      >
                        <Lock className="h-4 w-4 text-[#168653]" />
                        {tPortal("items.security")}
                      </Link>
                      {!DEMO_MVP_MODE && (
                        <Link
                          role="menuitem"
                          href="/farmer/support"
                          onClick={() => setProfileMenuOpen(false)}
                          className="flex min-h-9.5 items-center gap-2.5 rounded-xl px-3 py-1.5 text-sm font-medium text-[#1E2933] transition-colors hover:bg-[#EAF7EF]/70 hover:text-[#174B35]"
                        >
                          <HelpCircle className="h-4 w-4 text-[#168653]" />
                          {tPortal("items.helpSupport")}
                        </Link>
                      )}
                    </div>

                    <div className="border-t border-[#E5EAE5] pt-1.5">
                      <button
                        role="menuitem"
                        type="button"
                        onClick={handleLogout}
                        className="flex min-h-9.5 w-full items-center gap-2.5 rounded-xl px-3 py-1.5 text-left text-sm font-medium text-rose-600 transition-colors hover:bg-rose-50"
                      >
                        <LogOut className="h-4 w-4" />
                        {tPortal("items.logout")}
                      </button>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </header>

          {/* Global Portal Breadcrumb Bar */}
          <div className="border-b border-[#E5EAE5]/75 bg-white/60 px-4 py-2.5 sm:px-6 lg:px-8">
            <FarmerBreadcrumbs items={breadcrumbItems} />
          </div>

          {/* Main Scrollable Content Area */}
          <main className="flex min-w-0 flex-1 flex-col bg-[#F6F8F5]">
            {routeAllowed ? (
              children
            ) : (
              <DemoModuleUnavailable
                portalName="Farmer"
                dashboardHref="/farmer/dashboard"
                requestedPath={pathname}
              />
            )}
          </main>
        </div>
      </div>
    </RequireAuth>
  );
}
