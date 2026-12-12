"use client";

import { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { CreditCard, Package, Plus, RefreshCw, ShoppingBag } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { apiClient } from "@/lib/api/apiClient";
import type { OrdersDashboardResponse } from "@/lib/farmerStage7Api";
import type { PaymentDto } from "@/lib/farmerStage8Api";
import { formatInr, FinanceStatusBadge } from "@/components/farmer/FinanceUi";

interface BuyerRequirementSummary {
  id: number;
  productName?: string;
  requestedQuantity?: number;
  unit?: string;
  status?: string;
}

export default function BuyerDashboard() {
  const t = useTranslations("buyer.dashboard");
  const [requirements, setRequirements] = useState<BuyerRequirementSummary[]>([]);
  const [orders, setOrders] = useState<OrdersDashboardResponse | null>(null);
  const [payments, setPayments] = useState<PaymentDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [reqs, ord, pay] = await Promise.all([
        apiClient.request<BuyerRequirementSummary[]>("/api/buyer/requirements").catch(() => []),
        apiClient.request<OrdersDashboardResponse>("/api/buyer/stage7/orders"),
        apiClient.request<PaymentDto[]>("/api/buyer/finance/payments"),
      ]);
      setRequirements(Array.isArray(reqs) ? reqs : []);
      setOrders(ord);
      setPayments(Array.isArray(pay) ? pay : []);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load buyer dashboard");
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

  const totalSpend = payments
    .filter((p) => p.status === "SUCCESSFUL" || p.status === "PARTIALLY_REFUNDED")
    .reduce((acc, p) => acc + Number(p.paymentAmount) - Number(p.refundedAmount ?? 0), 0);

  return (
    <div className="p-6 lg:p-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="text-xs font-semibold uppercase tracking-wider text-[#168653]">{t("eyebrow")}</p>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("greeting")}</h1>
          <p className="text-sm text-[#64748B] mt-1">{t("subtitle")}</p>
        </div>
        <div className="flex items-center gap-2">
          <Link
            href="/buyer/requirements/create"
            className="inline-flex items-center gap-2 rounded-xl bg-[#174B35] px-4 py-2 text-sm font-semibold text-white hover:bg-[#168653]"
          >
            <Plus className="h-4 w-4" />
            {t("createRequirement")}
          </Link>
          <button
            type="button"
            onClick={() => void load()}
            disabled={loading}
            className="inline-flex items-center gap-2 rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2 text-sm font-semibold text-[#174B35]"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          </button>
        </div>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <p className="text-xs text-[#64748B]">{t("stats.activeRequirements")}</p>
          <p className="mt-2 text-2xl font-bold text-[#174B35]">{requirements.length}</p>
        </div>
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <p className="text-xs text-[#64748B]">{t("stats.activeOrders")}</p>
          <p className="mt-2 text-2xl font-bold text-[#174B35]">{orders?.summary.totalOrders ?? 0}</p>
        </div>
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <p className="text-xs text-[#64748B]">{t("stats.totalProcurement")}</p>
          <p className="mt-2 text-2xl font-bold text-[#168653]">{formatInr(totalSpend)}</p>
        </div>
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <p className="text-xs text-[#64748B]">Payments Recorded</p>
          <p className="mt-2 text-2xl font-bold text-[#174B35]">{payments.length}</p>
        </div>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="flex items-center gap-2 text-base font-bold text-[#174B35]">
              <ShoppingBag className="h-4 w-4 text-[#168653]" />
              Recent Orders
            </h2>
            <Link href="/buyer/orders" className="text-xs font-semibold text-[#168653] hover:underline">View All</Link>
          </div>
          {!orders || orders.orders.length === 0 ? (
            <p className="text-sm text-[#64748B]">No buyer orders placed yet.</p>
          ) : (
            <div className="space-y-2">
              {orders.orders.slice(0, 5).map((o) => (
                <div key={o.orderId} className="flex items-center justify-between rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3 text-sm">
                  <div>
                    <p className="font-mono text-xs font-bold text-[#174B35]">{o.orderNumber}</p>
                    <p className="text-xs text-[#64748B]">{o.items[0]?.productName ?? "Produce"}</p>
                  </div>
                  <div className="text-right">
                    <p className="font-bold text-[#174B35]">{formatInr(o.totalOrderValue, o.currency)}</p>
                    <FinanceStatusBadge status={o.status} />
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="flex items-center gap-2 text-base font-bold text-[#174B35]">
              <CreditCard className="h-4 w-4 text-[#168653]" />
              Recent Payments
            </h2>
            <Link href="/buyer/marketplace" className="text-xs font-semibold text-[#168653] hover:underline">Marketplace</Link>
          </div>
          {payments.length === 0 ? (
            <p className="text-sm text-[#64748B]">No payments initiated yet.</p>
          ) : (
            <div className="space-y-2">
              {payments.slice(0, 5).map((p) => (
                <div key={p.id} className="flex items-center justify-between rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3 text-sm">
                  <div>
                    <p className="font-mono text-xs font-bold">{p.paymentReference}</p>
                    <p className="text-xs text-[#64748B]">{p.orderNumber}</p>
                  </div>
                  <div className="text-right">
                    <p className="font-bold">{formatInr(p.paymentAmount, p.currency)}</p>
                    <FinanceStatusBadge status={p.status} />
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      <div className="flex flex-wrap gap-3 text-sm">
        <Link href="/buyer/marketplace" className="inline-flex items-center gap-2 rounded-xl border border-[#E5EAE5] bg-white px-4 py-2 font-semibold text-[#174B35]">
          <Package className="h-4 w-4 text-[#168653]" /> Explore Marketplace
        </Link>
      </div>
    </div>
  );
}
