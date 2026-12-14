"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { useAuth } from "@/lib/auth/AuthContext";
import { apiClient } from "@/lib/api/apiClient";
import { DEMO_MVP_MODE } from "@/lib/mvpVisibility";

interface AdminPlatformOverview {
  totalUsers: number;
  farmersCount: number;
  buyersCount: number;
  fposCount: number;
  activeSupplyListings: number;
  pendingSupplyVerification: number;
  buyerRequirementsCount: number;
  totalOrders: number;
  completedOrders: number;
  totalPayments: number;
  totalSettlements: number;
  openSupportTickets: number;
  openDisputesCount: number;
}

export default function AdminDashboard() {
  const { user, activeRole } = useAuth();
  const t = useTranslations("admin.dashboard");
  const [overview, setOverview] = useState<AdminPlatformOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setOverview(await apiClient.request<AdminPlatformOverview>("/api/admin/overview"));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load platform overview");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await load();
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  const metrics = overview
    ? [
        { label: "Total Registered Users", value: overview.totalUsers },
        { label: "Farmers", value: overview.farmersCount },
        { label: "Buyers", value: overview.buyersCount },
        { label: "Registered FPOs", value: overview.fposCount },
        { label: "Active Supplies", value: overview.activeSupplyListings },
        { label: "Pending Verification", value: overview.pendingSupplyVerification },
        { label: "Buyer Requirements", value: overview.buyerRequirementsCount },
        { label: "Total Orders", value: overview.totalOrders },
        { label: "Completed Orders", value: overview.completedOrders },
        { label: "Payments Recorded", value: overview.totalPayments },
        { label: "Settlements", value: overview.totalSettlements },
        { label: "Open Support Tickets", value: overview.openSupportTickets },
        { label: "Active Financial Disputes", value: overview.openDisputesCount },
      ]
    : [];

  return (
    <div className="p-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("heading")}</h1>
          <p className="text-[#64748B] mt-1">{t("subtitle")}</p>
          {user && (
            <p className="text-sm text-[#64748B] mt-1">
              {user.fullName} ({activeRole ?? "ADMIN"})
            </p>
          )}
        </div>
        <button
          type="button"
          onClick={() => void load()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          Refresh
        </button>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">
        {metrics.map((m) => (
          <div key={m.label} className="rounded-2xl border border-[#E5EAE5] bg-white p-4 shadow-xs">
            <p className="text-xs font-medium text-[#64748B]">{m.label}</p>
            <p className="mt-2 text-2xl font-bold text-[#174B35]">{m.value}</p>
          </div>
        ))}
      </div>

      <div className="flex flex-wrap gap-3 text-sm">
        {!DEMO_MVP_MODE && (
          <Link href="/admin/users" className="rounded-xl border border-[#E5EAE5] bg-white px-4 py-2 font-semibold text-[#174B35] hover:bg-[#EAF7EF]">
            Manage Users
          </Link>
        )}
        <Link href="/admin/listings" className="rounded-xl border border-[#E5EAE5] bg-white px-4 py-2 font-semibold text-[#174B35] hover:bg-[#EAF7EF]">
          Supply Verification
        </Link>
        {!DEMO_MVP_MODE && (
          <Link href="/admin/orders" className="rounded-xl border border-[#E5EAE5] bg-white px-4 py-2 font-semibold text-[#174B35] hover:bg-[#EAF7EF]">
            Monitor Orders
          </Link>
        )}
      </div>
    </div>
  );
}
