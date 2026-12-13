"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { MapPin, Truck } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { getFpoLogisticsOrders, type FpoOrderDto } from "@/lib/fpoStage9Api";

export default function FpoLogistics() {
  const { formatDate, formatQuantity, translateStatus } = useI18n();
  const t = useTranslations("fpo.logistics");
  const [orders, setOrders] = useState<FpoOrderDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setOrders(await getFpoLogisticsOrders());
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to load logistics orders.");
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
        if (active) setError(reason instanceof Error ? reason.message : "Unable to load logistics orders.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const activeOrders = useMemo(
    () => orders.filter((order) => !["COMPLETED", "CANCELLED"].includes(order.status)),
    [orders]
  );

  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="px-6 py-6 lg:px-8">
          <p className="text-sm font-medium text-green-600">{t("eyebrow")}</p>
          <h1 className="mt-1 text-2xl font-bold text-slate-900 md:text-3xl">{t("heading")}</h1>
          <p className="mt-1 text-sm text-slate-500">Logistics view of existing FPO-linked orders. No route, carrier or live-location integration is connected.</p>
        </div>
      </header>

      <div className="space-y-5 px-6 py-6 lg:px-8">
        {error && <div role="alert" className="flex items-center justify-between gap-3 rounded-xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700"><span>{error}</span><button type="button" onClick={reload} className="font-semibold underline">Retry</button></div>}
        <section className="rounded-2xl border border-blue-100 bg-blue-50 p-5">
          <div className="flex items-start gap-3"><MapPin className="mt-0.5 h-5 w-5 shrink-0 text-blue-700" /><div><h2 className="font-semibold text-blue-900">Tracking integration unavailable</h2><p className="mt-1 text-sm text-blue-800">This page shows order statuses recorded in Kisan Nexus. It does not show GPS positions, planned routes, drivers, vehicle assignments, delivery distances or on-time performance.</p></div></div>
        </section>
        <section className="space-y-3">
          <h2 className="font-bold text-slate-900">Active shared orders</h2>
          {loading ? <div className="h-32 animate-pulse rounded-2xl bg-white" /> : activeOrders.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-8 text-center text-sm text-slate-500">No active shared orders to coordinate.</div>
          ) : activeOrders.map((order) => (
            <article key={order.id} className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm">
              <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
                <div className="flex items-start gap-3"><div className="rounded-xl bg-green-50 p-3 text-green-700"><Truck className="h-5 w-5" /></div><div><div className="flex flex-wrap items-center gap-2"><h3 className="font-bold text-slate-900">{order.orderNumber}</h3><span className="rounded-full bg-slate-100 px-2.5 py-1 text-xs font-semibold text-slate-700">{translateStatus(order.status)}</span></div><p className="mt-1 text-sm text-slate-600">{order.items.map((item) => `${item.productNameSnapshot} · ${formatQuantity(`${item.quantity} ${item.unit}`)}`).join(", ")}</p><p className="mt-1 text-xs text-slate-500">Order placed {formatDate(order.placedAt)}</p></div></div>
                <span className="text-xs text-slate-500">No tracking reference</span>
              </div>
            </article>
          ))}
        </section>
      </div>
    </div>
  );
}
