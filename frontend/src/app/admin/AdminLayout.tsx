"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useState } from "react";
import { LogOut } from "lucide-react";
import { RequireAuth } from "@/components/auth/RequireAuth";
import { DemoModuleUnavailable } from "@/components/DemoModuleUnavailable";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { useTranslations } from "@/i18n/I18nProvider";
import { useAuth } from "@/lib/auth/AuthContext";
import { getVisibleAdminNavItems, isAdminRouteVisible } from "@/lib/mvpVisibility";

export default function AdminLayout({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { user, logout } = useAuth();
  const [loggingOut, setLoggingOut] = useState(false);
  const t = useTranslations("admin.layout");
  const tCommon = useTranslations("common");

  const visibleNavItems = getVisibleAdminNavItems();
  const routeAllowed = isAdminRouteVisible(pathname);

  // Commented by agent, reason: Replaced static admin nav links with centralized DEMO_MVP_MODE visibility config
  // <Link href="/admin/users" ...>{t("nav.users")}</Link>
  // <Link href="/admin/orders" ...>{t("nav.orders")}</Link>
  // <Link href="/admin/impact" ...>{t("nav.impact")}</Link>
  // <Link href="/admin/profile" ...>{t("nav.profile")}</Link>
  // End commented by agent

  const handleLogout = async () => {
    if (loggingOut) return;
    setLoggingOut(true);
    await logout();
    router.replace("/login");
  };

  return (
    <RequireAuth allowedRoles={["ADMIN"]}>
      <div className="min-h-screen bg-gray-50 flex flex-col md:flex-row">
        {/* Sidebar Navigation */}
        <aside className="w-full md:w-64 bg-gray-800 text-white shadow-md shrink-0 flex flex-col justify-between">
          <div>
            <div className="p-4 bg-gray-900 font-bold text-xl">{t("portalTitle")}</div>
            <nav className="p-4 space-y-2 flex flex-col">
              {visibleNavItems.map((item) => (
                <Link
                  key={item.id}
                  href={item.href}
                  className="px-4 py-2 hover:bg-gray-700 rounded block"
                >
                  {t(item.labelKey)}
                </Link>
              ))}
            </nav>
          </div>
          <div className="p-4 border-t border-gray-700">
            {user && (
              <div className="mb-3 text-xs text-gray-300 truncate">
                {user.fullName}
              </div>
            )}
            <button
              type="button"
              disabled={loggingOut}
              onClick={handleLogout}
              className="flex w-full items-center gap-2 rounded px-4 py-2 text-sm font-medium text-gray-200 hover:bg-red-900/50 hover:text-white disabled:opacity-60"
            >
              <LogOut className="h-4 w-4" />
              {loggingOut ? tCommon("actions.loading") : tCommon("navigation.logout")}
            </button>
          </div>
        </aside>

        {/* Main Content Area */}
        <div className="flex-1 flex flex-col min-w-0">
          <header className="bg-white shadow p-4 flex items-center justify-between gap-3 sticky top-0 z-10">
            <h1 className="text-xl font-bold text-gray-800">{tCommon("brandName")}</h1>
            <div className="flex items-center gap-3">
              <LanguageSwitcher variant="light" />
              <span className="bg-gray-200 text-gray-800 px-3 py-1 rounded-full text-sm font-medium">
                {user?.fullName ? `${user.fullName} (${tCommon("roles.admin")})` : tCommon("roles.admin")}
              </span>
            </div>
          </header>
          <main className="flex-1 p-6 overflow-auto">
            {routeAllowed ? (
              children
            ) : (
              <DemoModuleUnavailable
                portalName="Admin"
                dashboardHref="/admin/dashboard"
                requestedPath={pathname}
              />
            )}
          </main>
        </div>
      </div>
    </RequireAuth>
  );
}
