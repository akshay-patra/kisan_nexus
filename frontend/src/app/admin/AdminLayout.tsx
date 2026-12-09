"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { LogOut } from "lucide-react";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";

export default function AdminLayout({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const { logout } = useI18n();
  const t = useTranslations("admin.layout");
  const tCommon = useTranslations("common");

  const handleLogout = async () => {
    await logout();
    router.push("/login");
  };

  return (
    <div className="min-h-screen bg-gray-50 flex flex-col md:flex-row">
      {/* Sidebar Navigation */}
      <aside className="w-full md:w-64 bg-gray-800 text-white shadow-md shrink-0 flex flex-col">
        <div className="p-4 bg-gray-900 font-bold text-xl">{t("portalTitle")}</div>
        <nav className="p-4 space-y-2 flex flex-col flex-1">
          <Link href="/admin/dashboard" className="px-4 py-2 hover:bg-gray-700 rounded block">
            {t("nav.dashboard")}
          </Link>
          <Link href="/admin/users" className="px-4 py-2 hover:bg-gray-700 rounded block">
            {t("nav.users")}
          </Link>
          <Link href="/admin/listings" className="px-4 py-2 hover:bg-gray-700 rounded block">
            {t("nav.listings")}
          </Link>
          <Link href="/admin/orders" className="px-4 py-2 hover:bg-gray-700 rounded block">
            {t("nav.orders")}
          </Link>
          <Link href="/admin/impact" className="px-4 py-2 hover:bg-gray-700 rounded block">
            {t("nav.impact")}
          </Link>
          <Link href="/admin/profile" className="px-4 py-2 hover:bg-gray-700 rounded block">
            {t("nav.profile")}
          </Link>
        </nav>
        <div className="p-4 border-t border-gray-700">
          <button
            type="button"
            onClick={handleLogout}
            className="w-full flex items-center gap-2 px-4 py-2 rounded text-left text-gray-200 hover:bg-red-950/60 hover:text-red-300 transition"
          >
            <LogOut className="h-4 w-4" />
            {tCommon("navigation.logout")}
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
              {tCommon("roles.admin")}
            </span>
          </div>
        </header>
        <main className="flex-1 p-6 overflow-auto">{children}</main>
      </div>
    </div>
  );
}
