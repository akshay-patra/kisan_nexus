"use client";

import { useTranslations } from "@/i18n/I18nProvider";
import { useAuth } from "@/lib/auth/AuthContext";

export default function AdminDashboard() {
  const { user, activeRole } = useAuth();
  const t = useTranslations("admin.dashboard");

  return (
    <div className="p-8 space-y-4">
      <div>
        <h1 className="text-2xl font-bold text-gray-900">{t("heading")}</h1>
        <p className="text-gray-600 mt-1">{t("subtitle")}</p>
        {user && (
          <p className="text-sm text-gray-500 mt-1">
            {user.fullName} ({activeRole ?? "ADMIN"})
          </p>
        )}
      </div>
      <div className="rounded-xl border border-gray-200 bg-white p-5 shadow-xs text-sm text-gray-700 space-y-1">
        <p><span className="font-medium text-gray-900">Email:</span> {user?.email ?? "—"}</p>
        <p><span className="font-medium text-gray-900">Mobile:</span> {user?.mobileNumber ?? "—"}</p>
        <p><span className="font-medium text-gray-900">Identity Status:</span> {user?.identityStatus ?? "ACTIVE"}</p>
      </div>
    </div>
  );
}
