"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import {
  CheckCircle2,
  Clock,
  Package,
  RefreshCw,
  Search,
  ShoppingBag,
  Truck,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  getFarmerOrdersDashboard,
  type OrderStatus,
  type OrdersDashboardResponse,
} from "@/lib/farmerStage7Api";
import { OrderCard, Stage7KpiCard } from "@/components/farmer/OrdersFulfilmentUi";

const ACTIVE_STATUSES = new Set<OrderStatus>([
  "PENDING",
  "CONFIRMED",
  "PREPARING",
  "READY_FOR_PICKUP",
  "PICKUP_SCHEDULED",
  "PICKED_UP",
  "IN_TRANSIT",
  "DELIVERED",
  "CANCELLATION_REQUESTED",
  "DISPUTED",
  "ON_HOLD",
]);

const PAGE_SIZE = 6;

export default function FarmerOrders() {
  const t = useTranslations();
  const [data, setData] = useState<OrdersDashboardResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState<OrderStatus | "ALL">("ALL");
  const [page, setPage] = useState(1);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerOrdersDashboard();
      setData(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) {
        await load();
      }
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  const activeOrders = useMemo(() => {
    const q = search.trim().toLowerCase();
    return (data?.orders ?? []).filter((o) => {
      if (!ACTIVE_STATUSES.has(o.status)) return false;
      if (statusFilter !== "ALL" && o.status !== statusFilter) return false;
      if (!q) return true;
      return (
        o.orderNumber.toLowerCase().includes(q) ||
        o.buyerDisplayName.toLowerCase().includes(q) ||
        o.items.some((i) => i.productName.toLowerCase().includes(q))
      );
    });
  }, [data, search, statusFilter]);

  const totalPages = Math.max(1, Math.ceil(activeOrders.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const pageItems = activeOrders.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#103D30]">{t("farmer.stage7.orders.title")}</h1>
          <p className="mt-1 text-sm text-[#5D7067]">{t("farmer.stage7.orders.subtitle")}</p>
        </div>
        <div className="flex flex-wrap items-center gap-2.5">
          <Link
            href="/farmer/orders/history"
            className="inline-flex items-center gap-2 rounded-xl border border-[#D4E6DA] bg-white px-4 py-2 text-sm font-semibold text-[#103D30] hover:bg-[#F4F8F5]"
          >
            {t("farmer.portal.items.orderHistory")}
          </Link>
          <button
            type="button"
            onClick={() => void load()}
            disabled={loading}
            className="inline-flex items-center gap-2 rounded-xl bg-[#087C53] px-4 py-2 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            {t("farmer.stage7.common.refresh")}
          </button>
        </div>
      </div>

      {data && (
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
          <Stage7KpiCard
            label={t("farmer.stage7.orders.kpiTotal")}
            value={data.summary.totalOrders}
            icon={<ShoppingBag className="h-4 w-4" />}
          />
          <Stage7KpiCard
            label={t("farmer.stage7.orders.kpiConfirmed")}
            value={data.summary.confirmed}
            icon={<CheckCircle2 className="h-4 w-4" />}
            tone="green"
          />
          <Stage7KpiCard
            label={t("farmer.stage7.orders.kpiPreparing")}
            value={data.summary.preparing}
            icon={<Package className="h-4 w-4" />}
            tone="amber"
          />
          <Stage7KpiCard
            label={t("farmer.stage7.orders.kpiPickup")}
            value={data.summary.pickupScheduled}
            icon={<Clock className="h-4 w-4" />}
          />
          <Stage7KpiCard
            label={t("farmer.stage7.orders.kpiInTransit")}
            value={data.summary.inTransit}
            icon={<Truck className="h-4 w-4" />}
          />
          <Stage7KpiCard
            label={t("farmer.stage7.orders.kpiDelivered")}
            value={data.summary.delivered}
            icon={<CheckCircle2 className="h-4 w-4" />}
            tone="green"
          />
        </div>
      )}

      <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-[#E3EFE7] bg-white p-4">
        <div className="relative min-w-55 flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#718078]" />
          <input
            type="text"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(1);
            }}
            placeholder={t("farmer.stage7.common.searchPlaceholder")}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] py-2 pl-9 pr-3 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
          />
        </div>
        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value as OrderStatus | "ALL");
            setPage(1);
          }}
          className="rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
        >
          <option value="ALL">{t("farmer.stage7.common.allStatuses")}</option>
          <option value="PENDING">{t("farmer.stage7.orderStatus.PENDING")}</option>
          <option value="CONFIRMED">{t("farmer.stage7.orderStatus.CONFIRMED")}</option>
          <option value="PREPARING">{t("farmer.stage7.orderStatus.PREPARING")}</option>
          <option value="READY_FOR_PICKUP">{t("farmer.stage7.orderStatus.READY_FOR_PICKUP")}</option>
          <option value="PICKUP_SCHEDULED">{t("farmer.stage7.orderStatus.PICKUP_SCHEDULED")}</option>
          <option value="PICKED_UP">{t("farmer.stage7.orderStatus.PICKED_UP")}</option>
          <option value="IN_TRANSIT">{t("farmer.stage7.orderStatus.IN_TRANSIT")}</option>
          <option value="DELIVERED">{t("farmer.stage7.orderStatus.DELIVERED")}</option>
          <option value="CANCELLATION_REQUESTED">{t("farmer.stage7.orderStatus.CANCELLATION_REQUESTED")}</option>
          <option value="DISPUTED">{t("farmer.stage7.orderStatus.DISPUTED")}</option>
          <option value="ON_HOLD">{t("farmer.stage7.orderStatus.ON_HOLD")}</option>
        </select>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading && !data ? (
        <div className="rounded-2xl border border-[#E3EFE7] bg-white p-8 text-center text-sm text-[#5D7067]">
          {t("farmer.stage7.common.loading")}
        </div>
      ) : pageItems.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <ShoppingBag className="mx-auto h-10 w-10 text-[#087C53]/60" />
          <p className="mt-3 text-sm font-medium text-[#17251F]">
            {t("farmer.stage7.orders.emptyActive")}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {pageItems.map((order) => (
            <OrderCard key={order.orderId} order={order} t={t} />
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <div className="flex items-center justify-between rounded-2xl border border-[#E3EFE7] bg-white px-4 py-3 text-sm">
          <button
            type="button"
            disabled={safePage <= 1}
            onClick={() => setPage((p) => Math.max(1, p - 1))}
            className="rounded-xl border border-[#D4E6DA] px-3 py-1.5 font-medium text-[#103D30] disabled:opacity-40"
          >
            {t("farmer.stage7.common.previous")}
          </button>
          <span className="text-[#5D7067]">
            {t("farmer.stage7.common.pageOf", { page: safePage, total: totalPages })}
          </span>
          <button
            type="button"
            disabled={safePage >= totalPages}
            onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
            className="rounded-xl border border-[#D4E6DA] px-3 py-1.5 font-medium text-[#103D30] disabled:opacity-40"
          >
            {t("farmer.stage7.common.next")}
          </button>
        </div>
      )}
    </div>
  );
}
