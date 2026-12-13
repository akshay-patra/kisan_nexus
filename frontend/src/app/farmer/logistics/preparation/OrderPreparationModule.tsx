"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { PackageCheck, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  getFarmerOrdersDashboard,
  updateOrderPreparation,
  type OrderDetailDto,
  type PreparationStatus,
  type QualityGrade,
} from "@/lib/farmerStage7Api";
import { OrderStatusBadge, PrepStatusBadge } from "@/components/farmer/OrdersFulfilmentUi";

export default function OrderPreparationModule() {
  const t = useTranslations();
  const [orders, setOrders] = useState<OrderDetailDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [savingId, setSavingId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);

  const [selectedId, setSelectedId] = useState<number | "">("");
  const [preparedQty, setPreparedQty] = useState("");
  const [grade, setGrade] = useState<QualityGrade>("A");
  const [packagingNotes, setPackagingNotes] = useState("");
  const [prepStatus, setPrepStatus] = useState<PreparationStatus>("IN_PROGRESS");
  const [remarks, setRemarks] = useState("");

  const toValidGrade = (val: string | null | undefined): QualityGrade =>
    val === "B" || val === "C" ? val : "A";

  const syncForm = useCallback((order: OrderDetailDto | null) => {
    if (!order) return;
    const totalQty = order.items.reduce((acc, i) => acc + Number(i.quantity), 0);
    setPreparedQty(String(order.preparation?.preparedQuantity ?? totalQty));
    setGrade(
      toValidGrade(
        order.preparation?.qualityGradeConfirmed ?? order.items[0]?.qualityGrade
      )
    );
    setPackagingNotes(order.preparation?.packagingNotes ?? "");
    setPrepStatus(order.preparation?.preparationStatus ?? "IN_PROGRESS");
    setRemarks(order.preparation?.remarks ?? "");
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerOrdersDashboard();
      const eligible = (res.orders ?? []).filter(
        (o) => o.status !== "CANCELLED" && o.status !== "COMPLETED"
      );
      setOrders(eligible);
      if (eligible.length > 0) {
        const current = eligible.find((o) => o.orderId === Number(selectedId)) ?? eligible[0];
        setSelectedId(current.orderId);
        syncForm(current);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [selectedId, syncForm, t]);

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

  const selectedOrder = useMemo(
    () => orders.find((o) => o.orderId === Number(selectedId)) ?? null,
    [orders, selectedId]
  );

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    if (!selectedOrder) return;
    setSavingId(selectedOrder.orderId);
    setError(null);
    try {
      const updated = await updateOrderPreparation(selectedOrder.orderId, {
        preparedQuantity: Number(preparedQty),
        qualityGradeConfirmed: grade || undefined,
        packagingNotes: packagingNotes.trim() || undefined,
        preparationStatus: prepStatus,
        remarks: remarks.trim() || undefined,
      });
      setOrders((prev) =>
        prev.map((o) => (o.orderId === updated.orderId ? updated : o))
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSavingId(null);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#103D30]">
            {t("farmer.stage7.logistics.prepTitle")}
          </h1>
          <p className="mt-1 text-sm text-[#5D7067]">
            {t("farmer.stage7.logistics.prepSubtitle")}
          </p>
        </div>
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

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading && orders.length === 0 ? (
        <div className="rounded-2xl border border-[#E3EFE7] bg-white p-8 text-center text-sm text-[#5D7067]">
          {t("farmer.stage7.common.loading")}
        </div>
      ) : orders.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <PackageCheck className="mx-auto h-10 w-10 text-[#087C53]/60" />
          <p className="mt-3 text-sm font-medium text-[#17251F]">
            {t("farmer.stage7.orders.emptyActive")}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          <div className="space-y-3">
            {orders.map((o) => {
              const active = o.orderId === Number(selectedId);
              return (
                <button
                  key={o.orderId}
                  type="button"
                  onClick={() => {
                    setSelectedId(o.orderId);
                    syncForm(o);
                  }}
                  className={`w-full rounded-2xl border p-4 text-left transition ${
                    active
                      ? "border-[#087C53] bg-[#F4FBF7]"
                      : "border-[#E3EFE7] bg-white hover:border-[#087C53]/40"
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-xs font-bold text-[#103D30]">
                      {o.orderNumber}
                    </span>
                    <OrderStatusBadge status={o.status} t={t} />
                  </div>
                  <p className="mt-1 text-sm font-semibold text-[#17251F]">
                    {o.items[0]?.productName ?? "—"} — {o.buyerDisplayName}
                  </p>
                  {o.preparation && (
                    <div className="mt-2">
                      <PrepStatusBadge status={o.preparation.preparationStatus} t={t} />
                    </div>
                  )}
                </button>
              );
            })}
          </div>

          {selectedOrder && (
            <form
              onSubmit={(e) => void handleSave(e)}
              className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-4 lg:col-span-2"
            >
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#EDF4EF] pb-3">
                <div>
                  <h2 className="font-mono text-lg font-bold text-[#103D30]">
                    {selectedOrder.orderNumber}
                  </h2>
                  <p className="text-xs text-[#5D7067]">
                    {selectedOrder.items[0]?.productName} •{" "}
                    {selectedOrder.items.reduce((acc, i) => acc + Number(i.quantity), 0)}{" "}
                    {selectedOrder.items[0]?.unit}
                  </p>
                </div>
                <Link
                  href={`/farmer/orders/${selectedOrder.orderId}`}
                  className="text-xs font-semibold text-[#087C53] hover:underline"
                >
                  {t("farmer.stage7.common.viewDetails")}
                </Link>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.preparedQty")} ({selectedOrder.items[0]?.unit})
                  <input
                    type="number"
                    step="0.001"
                    min="0"
                    required
                    value={preparedQty}
                    onChange={(e) => setPreparedQty(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.prepStatusLabel")}
                  <select
                    value={prepStatus}
                    onChange={(e) => setPrepStatus(e.target.value as PreparationStatus)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  >
                    <option value="NOT_STARTED">{t("farmer.stage7.prepStatus.NOT_STARTED")}</option>
                    <option value="IN_PROGRESS">{t("farmer.stage7.prepStatus.IN_PROGRESS")}</option>
                    <option value="READY">{t("farmer.stage7.prepStatus.READY")}</option>
                  </select>
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.confirmedGrade")}
                  <select
                    value={grade}
                    onChange={(e) => setGrade(toValidGrade(e.target.value))}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  >
                    <option value="A">A</option>
                    <option value="B">B</option>
                    <option value="C">C</option>
                  </select>
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.packagingNotes")}
                  <input
                    type="text"
                    value={packagingNotes}
                    onChange={(e) => setPackagingNotes(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>
              </div>

              <label className="block text-xs font-semibold text-[#5D7067]">
                {t("farmer.stage7.logistics.remarksLabel")}
                <textarea
                  rows={2}
                  value={remarks}
                  onChange={(e) => setRemarks(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                />
              </label>

              <button
                type="submit"
                disabled={savingId === selectedOrder.orderId}
                className="rounded-xl bg-[#087C53] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
              >
                {savingId === selectedOrder.orderId
                  ? t("farmer.stage7.common.saving")
                  : t("farmer.stage7.logistics.savePrep")}
              </button>
            </form>
          )}
        </div>
      )}
    </div>
  );
}
