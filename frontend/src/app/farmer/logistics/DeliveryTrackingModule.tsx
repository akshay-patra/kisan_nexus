"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { CheckCircle2, Download, RefreshCw, Truck } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  downloadFarmerDeliveryProof,
  getFarmerOrdersDashboard,
  recordDeliveryMilestone,
  type OrderDetailDto,
  type ShipmentEventType,
} from "@/lib/farmerStage7Api";
import {
  OrderStatusBadge,
  formatDateTime,
  getShipmentEventLabel,
} from "@/components/farmer/OrdersFulfilmentUi";

export default function DeliveryTrackingModule() {
  const t = useTranslations();
  const [orders, setOrders] = useState<OrderDetailDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [selectedId, setSelectedId] = useState<number | "">("");
  const [eventType, setEventType] = useState<ShipmentEventType>("PICKED_UP");
  const [locationText, setLocationText] = useState("");
  const [description, setDescription] = useState("");
  const [deliveredQuantity, setDeliveredQuantity] = useState("");
  const [deliveryRemarks, setDeliveryRemarks] = useState("");
  const [proofFile, setProofFile] = useState<File | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerOrdersDashboard();
      const eligible = (res.orders ?? []).filter((o) => o.status !== "CANCELLED");
      setOrders(eligible);
      if (eligible.length > 0) {
        setSelectedId((prev) => (prev === "" ? eligible[0].orderId : prev));
      }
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

  async function handleDownloadProof(orderId: number) {
    setError(null);
    try {
      await downloadFarmerDeliveryProof(orderId);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    }
  }

  return () => {
      cancelled = true;
    };
  }, [load]);

  const selectedOrder = useMemo(
    () => orders.find((o) => o.orderId === Number(selectedId)) ?? null,
    [orders, selectedId]
  );

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!selectedOrder) return;
    setSaving(true);
    setError(null);
    try {
      const updated = await recordDeliveryMilestone(
        selectedOrder.orderId,
        {
          eventType,
          locationText: locationText.trim() || undefined,
          description: description.trim() || undefined,
          deliveredQuantity: deliveredQuantity ? Number(deliveredQuantity) : undefined,
          deliveryRemarks: deliveryRemarks.trim() || undefined,
        },
        proofFile
      );
      setOrders((prev) =>
        prev.map((o) => (o.orderId === updated.orderId ? updated : o))
      );
      setLocationText("");
      setDescription("");
      setDeliveredQuantity("");
      setDeliveryRemarks("");
      setProofFile(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSaving(false);
    }
  }

  async function handleDownloadProof(orderId: number) {
    setError(null);
    try {
      await downloadFarmerDeliveryProof(orderId);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#103D30]">
            {t("farmer.stage7.logistics.trackingTitle")}
          </h1>
          <p className="mt-1 text-sm text-[#5D7067]">
            {t("farmer.stage7.logistics.trackingSubtitle")}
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
          <Truck className="mx-auto h-10 w-10 text-[#087C53]/60" />
          <p className="mt-3 text-sm font-medium text-[#17251F]">
            {t("farmer.stage7.orders.emptyActive")}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
          <div className="space-y-3">
            {orders.map((o) => {
              const active = o.orderId === Number(selectedId);
  
  async function handleDownloadProof(orderId: number) {
    setError(null);
    try {
      await downloadFarmerDeliveryProof(orderId);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    }
  }

  return (
                <button
                  key={o.orderId}
                  type="button"
                  onClick={() => setSelectedId(o.orderId)}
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
                  {o.shipment?.trackingReference && (
                    <p className="mt-1 text-xs text-[#5D7067]">
                      {t("farmer.stage7.logistics.trackingRef")}: {o.shipment.trackingReference}
                    </p>
                  )}
                </button>
              );
            })}
          </div>

          {selectedOrder && (
            <div className="space-y-6 lg:col-span-2">
              {selectedOrder.status !== "COMPLETED" && (
                <form
                  onSubmit={(e) => void handleSubmit(e)}
                  className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-4"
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
                      {t("farmer.stage7.logistics.eventType")}
                      <select
                        value={eventType}
                        onChange={(e) => setEventType(e.target.value as ShipmentEventType)}
                        className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                      >
                        <option value="PICKED_UP">{t("farmer.stage7.shipmentEvent.PICKED_UP")}</option>
                        <option value="IN_TRANSIT">{t("farmer.stage7.shipmentEvent.IN_TRANSIT")}</option>
                        <option value="ARRIVED_HUB">{t("farmer.stage7.shipmentEvent.ARRIVED_HUB")}</option>
                        <option value="OUT_FOR_DELIVERY">
                          {t("farmer.stage7.shipmentEvent.OUT_FOR_DELIVERY")}
                        </option>
                        <option value="DELIVERED">{t("farmer.stage7.shipmentEvent.DELIVERED")}</option>
                        <option value="DELAY_REPORTED">
                          {t("farmer.stage7.shipmentEvent.DELAY_REPORTED")}
                        </option>
                      </select>
                    </label>

                    <label className="block text-xs font-semibold text-[#5D7067]">
                      {t("farmer.stage7.logistics.locationText")}
                      <input
                        type="text"
                        value={locationText}
                        onChange={(e) => setLocationText(e.target.value)}
                        className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                      />
                    </label>

                    <label className="block text-xs font-semibold text-[#5D7067]">
                      {t("farmer.stage7.logistics.deliveredQty")}
                      <input
                        type="number"
                        step="0.001"
                        min="0"
                        value={deliveredQuantity}
                        onChange={(e) => setDeliveredQuantity(e.target.value)}
                        className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                      />
                    </label>

                    <label className="block text-xs font-semibold text-[#5D7067]">
                      {t("farmer.stage7.logistics.proofUpload")}
                      <input
                        type="file"
                        accept="image/*,.pdf"
                        onChange={(e) => setProofFile(e.target.files?.[0] ?? null)}
                        className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-1.5 text-xs text-[#17251F]"
                      />
                    </label>
                  </div>

                  <label className="block text-xs font-semibold text-[#5D7067]">
                    {t("farmer.stage7.logistics.milestoneDesc")}
                    <input
                      type="text"
                      value={description}
                      onChange={(e) => setDescription(e.target.value)}
                      className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                    />
                  </label>

                  <label className="block text-xs font-semibold text-[#5D7067]">
                    {t("farmer.stage7.logistics.deliveryRemarks")}
                    <input
                      type="text"
                      value={deliveryRemarks}
                      onChange={(e) => setDeliveryRemarks(e.target.value)}
                      className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                    />
                  </label>

                  <button
                    type="submit"
                    disabled={saving}
                    className="rounded-xl bg-[#087C53] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
                  >
                    {saving
                      ? t("farmer.stage7.common.submitting")
                      : t("farmer.stage7.logistics.recordMilestone")}
                  </button>
                </form>
              )}

              <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3">
                <div className="flex items-center justify-between">
                  <h3 className="text-base font-bold text-[#103D30]">
                    {t("farmer.stage7.logistics.shipmentEvents")}
                  </h3>
                  {selectedOrder.shipment?.hasDeliveryProof && (
                    <button
                      type="button"
                      onClick={() => void handleDownloadProof(selectedOrder.orderId)}
                      className="inline-flex items-center gap-1.5 rounded-full bg-[#DFF8EA] px-3 py-1 text-xs font-semibold text-[#087C53] hover:bg-[#CBEFD9]"
                    >
                      <CheckCircle2 className="h-3.5 w-3.5" />
                      <Download className="h-3.5 w-3.5" />
                      {t("farmer.stage7.logistics.proofUploaded")}
                    </button>
                  )}
                </div>
                {!selectedOrder.shipment || selectedOrder.shipment.events.length === 0 ? (
                  <p className="text-sm text-[#5D7067]">{t("farmer.stage7.common.noRecords")}</p>
                ) : (
                  <ol className="space-y-2.5">
                    {selectedOrder.shipment.events.map((ev) => (
                      <li
                        key={ev.id}
                        className="rounded-xl border border-[#E3EFE7] bg-[#F9FCFA] p-3 text-sm"
                      >
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <span className="font-semibold text-[#17251F]">
                            {getShipmentEventLabel(t, ev.eventType)}
                          </span>
                          <span className="text-xs text-[#5D7067]">
                            {formatDateTime(ev.eventTime)}
                          </span>
                        </div>
                        {ev.locationText && (
                          <p className="text-xs text-[#087C53]">{ev.locationText}</p>
                        )}
                        {ev.description && (
                          <p className="text-xs text-[#5D7067]">{ev.description}</p>
                        )}
                      </li>
                    ))}
                  </ol>
                )}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
