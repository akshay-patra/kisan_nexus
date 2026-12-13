"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { Package } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { getFpoLogisticsOrders, type FpoOrderDto } from "@/lib/fpoStage9Api";

export default function FpoOrders() {
  const { formatDate, formatQuantity } = useI18n();
  const t = useTranslations("fpo.orders");
  const [orders, setOrders] = useState<FpoOrderDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setOrders(await getFpoLogisticsOrders());
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to load FPO orders.");
    } finally {
      setLoading(false);
    }
  }, []);

  const reload = () => { void load(); };

  useEffect(() => {
    let active = true;
    getFpoLogisticsOrders()
      .then((result) => {
        if (active) setOrders(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Unable to load FPO orders.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const summary = useMemo(() => ({
    total: orders.length,
    active: orders.filter((order) => !["COMPLETED", "CANCELLED"].includes(order.status)).length,
    delivered: orders.filter((order) => ["DELIVERED", "COMPLETED"].includes(order.status)).length,
  }), [orders]);

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="px-6 py-6 lg:px-8">
          <p className="text-sm font-medium text-green-600">{t("eyebrow")}</p>
          <h1 className="mt-1 text-2xl font-bold text-slate-900 md:text-3xl">{t("heading")}</h1>
          <p className="mt-1 text-sm text-slate-500">Shared orders linked to your FPO membership; data is loaded from the authenticated order API.</p>
        </div>
      </header>

      <div className="space-y-5 px-6 py-6 lg:px-8">
        {error && <div role="alert" className="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700"><span>{error}</span><button type="button" onClick={reload} className="font-semibold underline">Retry</button></div>}
        <div className="grid gap-4 sm:grid-cols-3">
          <Stat label={t("totalOrders")} value={String(summary.total)} />
          <Stat label={t("activeOrders")} value={String(summary.active)} />
          <Stat label={t("deliveredOrders")} value={String(summary.delivered)} />
        </div>
        {loading ? <div className="h-48 animate-pulse rounded-2xl bg-white" /> : orders.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center">
            <Package className="mx-auto h-8 w-8 text-green-600" />
            <h2 className="mt-3 font-semibold text-slate-900">No shared orders</h2>
            <p className="mt-1 text-sm text-slate-500">Orders involving this FPO will appear here when available.</p>
          </div>
        ) : orders.map((order) => (
          <article key={order.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
            <div className="flex flex-col gap-3 sm:flex-row sm:items-start sm:justify-between">
              <div>
                <div className="flex flex-wrap items-center gap-2"><h2 className="font-bold text-slate-900">{order.orderNumber}</h2><Status status={order.status} /></div>
                <p className="mt-1 text-sm text-slate-600">{order.items.map((item) => `${item.productNameSnapshot} · ${formatQuantity(`${item.quantity} ${item.unit}`)}`).join(", ")}</p>
                <p className="mt-1 text-xs text-slate-500">Placed {formatDate(order.placedAt)}</p>
              </div>
              <p className="text-sm font-semibold text-slate-800">{formatMoney(order.totalAmount, order.currency)}</p>
            </div>
            <p className="mt-4 border-t border-slate-100 pt-3 text-xs text-slate-500">Order status comes from the shared order record. Carrier, route and pickup details are not inferred here.</p>
          </article>
        ))}
      </div>
    </div>
  );
}

function Stat({ label, value }: { label: string; value: string }) {
  return <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"><p className="text-sm text-slate-500">{label}</p><p className="mt-1 text-2xl font-bold text-slate-900">{value}</p></div>;
}

function Status({ status }: { status: string }) {
  const { translateStatus } = useI18n();
  return <span className="rounded-full bg-green-50 px-2.5 py-1 text-[10px] font-bold text-green-700">{translateStatus(status)}</span>;
}

function formatMoney(value: number, currency: string) {
  return new Intl.NumberFormat("en-IN", { style: "currency", currency: currency || "INR", maximumFractionDigits: 2 }).format(value);
}
