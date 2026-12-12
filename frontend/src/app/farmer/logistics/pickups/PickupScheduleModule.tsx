"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { CalendarClock, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  getFarmerOrdersDashboard,
  scheduleOrderPickup,
  type OrderDetailDto,
} from "@/lib/farmerStage7Api";
import { OrderStatusBadge, formatDateTime } from "@/components/farmer/OrdersFulfilmentUi";

function toLocalDateTimeInput(iso?: string | null): string {
  const d = iso ? new Date(iso) : new Date(Date.now() + 24 * 3600 * 1000);
  if (Number.isNaN(d.getTime())) return "";
  const pad = (n: number) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(
    d.getHours()
  )}:${pad(d.getMinutes())}`;
}

export default function PickupScheduleModule() {
  const t = useTranslations();
  const [orders, setOrders] = useState<OrderDetailDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [selectedId, setSelectedId] = useState<number | "">("");
  const [plannedPickupAt, setPlannedPickupAt] = useState("");
  const [pickupWindow, setPickupWindow] = useState("09:00 AM - 12:00 PM");
  const [collectionCentre, setCollectionCentre] = useState("");
  const [carrierName, setCarrierName] = useState("");
  const [vehicleType, setVehicleType] = useState("");
  const [vehicleNumber, setVehicleNumber] = useState("");
  const [pickupInstructions, setPickupInstructions] = useState("");
  const [estimatedDeliveryAt, setEstimatedDeliveryAt] = useState("");

  const syncForm = useCallback((order: OrderDetailDto | null) => {
    if (!order) return;
    const s = order.shipment;
    setPlannedPickupAt(toLocalDateTimeInput(s?.plannedPickupAt));
    setPickupWindow(s?.pickupWindow ?? "09:00 AM - 12:00 PM");
    setCollectionCentre(s?.collectionCentre ?? "");
    setCarrierName(s?.carrierName ?? "");
    setVehicleType(s?.vehicleType ?? "");
    setVehicleNumber(s?.vehicleNumber ?? "");
    setPickupInstructions(s?.pickupInstructions ?? "");
    setEstimatedDeliveryAt(s?.estimatedDeliveryAt ? toLocalDateTimeInput(s.estimatedDeliveryAt) : "");
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerOrdersDashboard();
      const eligible = (res.orders ?? []).filter(
        (o) =>
          o.status !== "CANCELLED" &&
          o.status !== "COMPLETED" &&
          o.status !== "DELIVERED"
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
    setSaving(true);
    setError(null);
    try {
      const updated = await scheduleOrderPickup(selectedOrder.orderId, {
        plannedPickupAt: new Date(plannedPickupAt).toISOString(),
        pickupWindow: pickupWindow.trim(),
        collectionCentre: collectionCentre.trim() || undefined,
        carrierName: carrierName.trim() || undefined,
        vehicleType: vehicleType.trim() || undefined,
        vehicleNumber: vehicleNumber.trim() || undefined,
        pickupInstructions: pickupInstructions.trim() || undefined,
        estimatedDeliveryAt: estimatedDeliveryAt
          ? new Date(estimatedDeliveryAt).toISOString()
          : undefined,
      });
      setOrders((prev) =>
        prev.map((o) => (o.orderId === updated.orderId ? updated : o))
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#103D30]">
            {t("farmer.stage7.logistics.pickupTitle")}
          </h1>
          <p className="mt-1 text-sm text-[#5D7067]">
            {t("farmer.stage7.logistics.pickupSubtitle")}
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
          <CalendarClock className="mx-auto h-10 w-10 text-[#087C53]/60" />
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
                    {o.items[0]?.productName} — {o.buyerDisplayName}
                  </p>
                  {o.shipment?.plannedPickupAt && (
                    <p className="mt-1 text-xs text-[#087C53]">
                      {formatDateTime(o.shipment.plannedPickupAt)}
                      {o.shipment.rescheduleCount
                        ? ` (${t("farmer.stage7.logistics.rescheduleCount")}: ${o.shipment.rescheduleCount})`
                        : ""}
                    </p>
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
              <div className="flex items-center justify-between border-b border-[#EDF4EF] pb-3">
                <h2 className="font-mono text-lg font-bold text-[#103D30]">
                  {selectedOrder.orderNumber}
                </h2>
                <Link
                  href={`/farmer/orders/${selectedOrder.orderId}`}
                  className="text-xs font-semibold text-[#087C53] hover:underline"
                >
                  {t("farmer.stage7.common.viewDetails")}
                </Link>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.plannedPickupAt")}
                  <input
                    type="datetime-local"
                    required
                    value={plannedPickupAt}
                    onChange={(e) => setPlannedPickupAt(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.pickupWindow")}
                  <input
                    type="text"
                    required
                    value={pickupWindow}
                    onChange={(e) => setPickupWindow(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.collectionCentre")}
                  <input
                    type="text"
                    value={collectionCentre}
                    onChange={(e) => setCollectionCentre(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.estimatedDeliveryAt")}
                  <input
                    type="datetime-local"
                    value={estimatedDeliveryAt}
                    onChange={(e) => setEstimatedDeliveryAt(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.carrierName")}
                  <input
                    type="text"
                    value={carrierName}
                    onChange={(e) => setCarrierName(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.vehicleType")}
                  <input
                    type="text"
                    value={vehicleType}
                    onChange={(e) => setVehicleType(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>

                <label className="block text-xs font-semibold text-[#5D7067]">
                  {t("farmer.stage7.logistics.vehicleNumber")}
                  <input
                    type="text"
                    value={vehicleNumber}
                    onChange={(e) => setVehicleNumber(e.target.value)}
                    className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                  />
                </label>
              </div>

              <label className="block text-xs font-semibold text-[#5D7067]">
                {t("farmer.stage7.logistics.pickupInstructions")}
                <textarea
                  rows={2}
                  value={pickupInstructions}
                  onChange={(e) => setPickupInstructions(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                />
              </label>

              <button
                type="submit"
                disabled={saving}
                className="rounded-xl bg-[#087C53] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
              >
                {saving
                  ? t("farmer.stage7.common.saving")
                  : t("farmer.stage7.logistics.savePickup")}
              </button>
            </form>
          )}
        </div>
      )}
    </div>
  );
}
