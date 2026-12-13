"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { Package } from "lucide-react";
import { BuyerButton, BuyerErrorState, BuyerSectionHeader, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import { fetchBuyerOrdersDashboard, type OrderDetailDto, type OrdersDashboardResponse } from "@/lib/buyerPortalApi";
import { useTranslations } from "@/i18n/I18nProvider";

const PAGE_SIZE = 10;

export default function BuyerOrders() {
  const t = useTranslations("buyer.portal.stage7");
  const [dashboard, setDashboard] = useState<OrdersDashboardResponse | null>(null);
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("ALL");
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setDashboard(await fetchBuyerOrdersDashboard());
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : t("loadError"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => { void Promise.resolve().then(() => load()); }, [load]);

  const filtered = useMemo(() => {
    const needle = query.trim().toLowerCase();
    return (dashboard?.orders ?? []).filter((order) => {
      if (status !== "ALL" && order.status !== status) return false;
      return !needle || [order.orderNumber, order.orderId, ...order.items.map((item) => item.productName)]
        .some((value) => String(value ?? "").toLowerCase().includes(needle));
    }).sort((a, b) => Date.parse(b.placedAt) - Date.parse(a.placedAt));
  }, [dashboard, query, status]);
  const pageCount = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const visible = filtered.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE);

  return (
    <main className="mx-auto max-w-[1440px] space-y-5 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader title={t("ordersTitle")} subtitle={t("ordersSubtitle")} />
      {error && <BuyerErrorState message={error} retryLabel={t("retry")} onRetry={() => void load()} />}
      <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-5">
        <div className="grid gap-3 sm:grid-cols-[1fr_auto]">
          <input value={query} onChange={(event) => { setQuery(event.target.value); setPage(0); }}
            placeholder={t("searchOrders")} className="h-10 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3 text-sm outline-none focus:border-[#168653]" />
          <select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }}
            className="h-10 rounded-xl border border-[#E5EAE5] bg-white px-3 text-sm">
            <option value="ALL">{t("allStatuses")}</option>
            {["PENDING", "CONFIRMED", "AGGREGATING", "PREPARING", "READY_FOR_PICKUP", "PICKUP_SCHEDULED", "PICKED_UP", "DISPATCHED", "IN_TRANSIT", "DELIVERED", "COMPLETED", "CANCELLATION_REQUESTED", "CANCELLED", "DELIVERY_FAILED", "DISPUTED", "ON_HOLD"].map((item) =>
              <option key={item} value={item}>{item.replaceAll("_", " ")}</option>)}
          </select>
        </div>
        {loading ? <div className="h-36 animate-pulse rounded-xl bg-[#F6F8F5]" /> :
          visible.length === 0 ? (
            <div className="rounded-xl border border-dashed border-[#D3DED4] p-8 text-center">
              <Package className="mx-auto h-8 w-8 text-[#168653]" />
              <h2 className="mt-3 font-semibold text-[#174B35]">{t("noOrdersTitle")}</h2>
              <p className="mt-1 text-sm text-[#64748B]">{t("noOrdersDescription")}</p>
            </div>
          ) : (
            <div className="space-y-3">
              {visible.map((order) => <OrderCard key={order.orderId} order={order} />)}
            </div>
          )}
        {!loading && filtered.length > PAGE_SIZE && (
          <div className="flex items-center justify-between border-t border-[#E5EAE5] pt-3">
            <button type="button" disabled={page === 0} onClick={() => setPage((value) => Math.max(0, value - 1))} className="rounded-lg border px-3 py-2 text-sm disabled:opacity-40">{t("previous")}</button>
            <span className="text-xs text-[#64748B]">{t("pageOf", { page: page + 1, total: pageCount })}</span>
            <button type="button" disabled={page + 1 >= pageCount} onClick={() => setPage((value) => Math.min(pageCount - 1, value + 1))} className="rounded-lg border px-3 py-2 text-sm disabled:opacity-40">{t("next")}</button>
          </div>
        )}
      </section>
    </main>
  );
}

function OrderCard({ order }: { order: OrderDetailDto }) {
  const t = useTranslations("buyer.portal.stage7");
  const product = order.items.map((item) => item.productName).join(", ");
  const quantity = order.items.map((item) => `${item.quantity} ${item.unit}`).join(", ");
  return (
    <article className="grid gap-3 rounded-xl border border-[#E5EAE5] p-4 sm:grid-cols-[1fr_auto] sm:items-center">
      <div className="min-w-0">
        <div className="flex flex-wrap items-center gap-2">
          <h2 className="font-bold text-[#174B35]">{order.orderNumber}</h2>
          <BuyerStatusBadge status={order.status} />
        </div>
        <p className="mt-1 text-sm text-[#1E2933]">{product || t("notRecorded")}</p>
        <div className="mt-2 grid gap-2 text-xs text-[#64748B] sm:grid-cols-3">
          <span>{t("quantity")}: {quantity}</span>
          <span>{t("totalValue")}: {formatMoney(order.totalOrderValue, order.currency)}</span>
          <span>{t("expectedDate")}: {order.expectedPickupOrDeliveryDate ?? t("notRecorded")}</span>
        </div>
      </div>
      <BuyerButton href={`/buyer/orders/${order.orderId}`} variant="secondary" size="sm">{t("viewOrder")}</BuyerButton>
    </article>
  );
}

function formatMoney(value: number, currency: string) {
  return new Intl.NumberFormat("en-IN", { style: "currency", currency: currency || "INR", maximumFractionDigits: 2 }).format(value);
}
