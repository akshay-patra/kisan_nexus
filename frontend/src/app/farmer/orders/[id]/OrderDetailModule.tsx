"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { ArrowLeft, Calendar, CheckCircle2, Download, Info, Package, Truck } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  downloadFarmerDeliveryProof,
  downloadFarmerOrderIssueEvidence,
  getFarmerOrderDetail,
  transitionFarmerOrderStatus,
  updateOrderIssue,
  type OrderDetailDto,
  type OrderStatus,
} from "@/lib/farmerStage7Api";
import {
  IssueStatusBadge,
  NegotiationTimeline,
  OrderStatusBadge,
  OrderStatusTimeline,
  PrepStatusBadge,
  formatDateTime,
  formatInr,
  getIssueCategoryLabel,
  getShipmentEventLabel,
} from "@/components/farmer/OrdersFulfilmentUi";

export default function OrderDetailModule({ orderId }: { orderId: number }) {
  const t = useTranslations();
  const [order, setOrder] = useState<OrderDetailDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [updating, setUpdating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [note, setNote] = useState("");
  const [issueResolutionNotes, setIssueResolutionNotes] = useState<Record<number, string>>({});
  const [resolvingIssueId, setResolvingIssueId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerOrderDetail(orderId);
      setOrder(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [orderId, t]);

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

  async function handleStatusTransition(nextStatus: OrderStatus) {
    if (!order) return;
    setUpdating(true);
    setError(null);
    try {
      const updated = await transitionFarmerOrderStatus(
        order.orderId,
        nextStatus,
        note.trim() || undefined
      );
      setOrder(updated);
      setNote("");
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setUpdating(false);
    }
  }

  async function handleDownloadProof(targetOrderId: number) {
    setError(null);
    try {
      await downloadFarmerDeliveryProof(targetOrderId);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    }
  }

  async function handleDownloadIssueEvidence(issueId: number) {
    setError(null);
    try {
      await downloadFarmerOrderIssueEvidence(issueId);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    }
  }

  async function handleResolveBuyerIssue(issueId: number, status: "RESOLUTION_PROPOSED" | "RESOLVED") {
    const remarks = (issueResolutionNotes[issueId] ?? "").trim();
    if (!remarks) {
      setError("Please enter resolution remarks before updating the issue.");
      return;
    }
    setResolvingIssueId(issueId);
    setError(null);
    try {
      await updateOrderIssue(issueId, { status, resolutionRemarks: remarks });
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setResolvingIssueId(null);
    }
  }

  // Commented by agent, reason: Moved JSX trackingReference fallback outside JSX return per strict React/JSX rule
  // <h2 ...>{t("farmer.stage7.logistics.trackingTitle")} ({order.shipment.trackingReference})</h2>
  // End commented by agent
  const trackingHeaderSuffix = order?.shipment?.trackingReference
    ? ` (${order.shipment.trackingReference})`
    : "";

  if (loading && !order) {
    return (
      <div className="rounded-2xl border border-[#E3EFE7] bg-white p-8 text-center text-sm text-[#5D7067]">
        {t("farmer.stage7.common.loading")}
      </div>
    );
  }

  if (!order) {
    return (
      <div className="space-y-4">
        <Link href="/farmer/orders" className="inline-flex items-center gap-1.5 text-sm font-semibold text-[#087C53]">
          <ArrowLeft className="h-4 w-4" />
          {t("farmer.stage7.common.backToList")}
        </Link>
        <div className="rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-700">
          {error ?? t("farmer.stage7.common.noRecords")}
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            href="/farmer/orders"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#087C53] hover:underline"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            {t("farmer.portal.items.activeOrders")}
          </Link>
          <div className="mt-1.5 flex flex-wrap items-center gap-3">
            <h1 className="font-mono text-2xl font-bold text-[#103D30]">{order.orderNumber}</h1>
            <OrderStatusBadge status={order.status} t={t} />
          </div>
          <p className="mt-1 text-sm text-[#5D7067]">
            {t("farmer.stage7.common.buyer")}:{" "}
            <span className="font-semibold text-[#17251F]">{order.buyerDisplayName}</span>
            {order.buyerCategory ? ` • ${order.buyerCategory}` : ""}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Link
            href="/farmer/logistics/preparation"
            className="rounded-xl border border-[#D4E6DA] bg-white px-3.5 py-2 text-xs font-semibold text-[#103D30] hover:bg-[#F4F8F5]"
          >
            {t("farmer.portal.items.orderPreparation")}
          </Link>
          <Link
            href="/farmer/logistics/pickups"
            className="rounded-xl border border-[#D4E6DA] bg-white px-3.5 py-2 text-xs font-semibold text-[#103D30] hover:bg-[#F4F8F5]"
          >
            {t("farmer.portal.items.pickupSchedule")}
          </Link>
          <Link
            href="/farmer/logistics"
            className="rounded-xl border border-[#D4E6DA] bg-white px-3.5 py-2 text-xs font-semibold text-[#103D30] hover:bg-[#F4F8F5]"
          >
            {t("farmer.portal.items.deliveryTracking")}
          </Link>
        </div>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-4">
            <h2 className="text-base font-bold text-[#103D30]">
              {t("farmer.stage7.orders.summaryItems")}
            </h2>
            <div className="divide-y divide-[#EDF4EF]">
              {order.items.map((item) => (
                <div key={item.id} className="flex flex-wrap items-center justify-between gap-3 py-3">
                  <div>
                    <p className="font-semibold text-[#17251F]">{item.productName}</p>
                    <p className="text-xs text-[#5D7067]">
                      {item.quantity} {item.unit} @ {formatInr(item.unitPrice, order.currency)}
                      {item.qualityGrade ? ` • ${item.qualityGrade}` : ""}
                    </p>
                  </div>
                  <p className="text-base font-bold text-[#103D30]">
                    {formatInr(item.lineTotal, order.currency)}
                  </p>
                </div>
              ))}
            </div>
            <div className="flex flex-wrap items-center justify-between gap-4 border-t border-[#EDF4EF] pt-3 text-sm">
              <span className="font-semibold text-[#5D7067]">
                {t("farmer.stage7.common.totalValue")}
              </span>
              <span className="text-xl font-bold text-[#103D30]">
                {formatInr(order.totalOrderValue, order.currency)}
              </span>
            </div>
            <div className="flex items-start gap-2 rounded-xl bg-[#F7FAF6] p-3 text-xs text-[#5D7067]">
              <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#087C53]" />
              <div>
                <p className="font-semibold text-[#17251F]">
                  {t("farmer.stage7.common.paymentStatus")}:{" "}
                  <span className="text-[#087C53]">{order.paymentStatus ?? "PENDING"}</span>
                </p>
                <p className="mt-0.5">{t("farmer.stage7.common.paymentPendingNote")}</p>
              </div>
            </div>
          </div>

          <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3">
            <h2 className="text-base font-bold text-[#103D30]">
              {t("farmer.stage7.orders.commercialTerms")}
            </h2>
            <div className="grid grid-cols-1 gap-3 text-sm sm:grid-cols-2">
              <div>
                <p className="text-xs text-[#5D7067]">{t("farmer.stage7.orders.deliveryAddress")}</p>
                <p className="font-medium text-[#17251F]">{order.deliveryAddressSnapshot}</p>
              </div>
              <div>
                <p className="text-xs text-[#5D7067]">{t("farmer.stage7.common.deliveryTerms")}</p>
                <p className="font-medium text-[#17251F]">{order.deliveryTerms ?? "—"}</p>
              </div>
              <div>
                <p className="text-xs text-[#5D7067]">{t("farmer.stage7.common.paymentTerms")}</p>
                <p className="font-medium text-[#17251F]">{order.paymentTerms ?? "—"}</p>
              </div>
              <div>
                <p className="text-xs text-[#5D7067]">{t("farmer.stage7.orders.expectedDate")}</p>
                <p className="font-medium text-[#17251F]">
                  {order.expectedPickupOrDeliveryDate ?? "—"}
                </p>
              </div>
            </div>
          </div>

          {order.preparation && (
            <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-2">
              <div className="flex items-center justify-between gap-2">
                <h2 className="flex items-center gap-2 text-base font-bold text-[#103D30]">
                  <Package className="h-4 w-4 text-[#087C53]" />
                  {t("farmer.stage7.logistics.prepTitle")}
                </h2>
                <PrepStatusBadge status={order.preparation.preparationStatus} t={t} />
              </div>
              <p className="text-sm text-[#17251F]">
                {t("farmer.stage7.logistics.preparedQty")}:{" "}
                <strong>
                  {order.preparation.preparedQuantity} / {order.preparation.confirmedQuantity}{" "}
                  {order.preparation.unit}
                </strong>
              </p>
              {order.preparation.packagingNotes && (
                <p className="text-xs text-[#5D7067]">{order.preparation.packagingNotes}</p>
              )}
            </div>
          )}

          {order.shipment && (
            <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="flex items-center gap-2 text-base font-bold text-[#103D30]">
                  <Truck className="h-4 w-4 text-[#087C53]" />
                  {t("farmer.stage7.logistics.trackingTitle")}
                  {trackingHeaderSuffix}
                </h2>
                <span className="rounded-full bg-[#DFF8EA] px-2.5 py-0.5 text-xs font-semibold text-[#087C53]">
                  {order.shipment.shipmentStatus}
                </span>
              </div>
              {order.shipment.plannedPickupAt && (
                <p className="flex items-center gap-1.5 text-xs text-[#5D7067]">
                  <Calendar className="h-3.5 w-3.5 text-[#087C53]" />
                  {t("farmer.stage7.logistics.plannedPickupAt")}:{" "}
                  {formatDateTime(order.shipment.plannedPickupAt)} ({order.shipment.pickupWindow})
                </p>
              )}
              {order.shipment.hasDeliveryProof && (
                <div>
                  <button
                    type="button"
                    onClick={() => void handleDownloadProof(order.orderId)}
                    className="inline-flex items-center gap-1.5 rounded-xl border border-[#D4E6DA] bg-[#F4FBF7] px-3 py-1.5 text-xs font-semibold text-[#087C53] hover:bg-[#DFF8EA]"
                  >
                    <Download className="h-3.5 w-3.5" />
                    {t("farmer.stage7.logistics.proofUploaded")}
                  </button>
                </div>
              )}
              {order.shipment.events.length > 0 && (
                <ul className="space-y-2 pt-2">
                  {order.shipment.events.map((ev) => (
                    <li
                      key={ev.id}
                      className="rounded-xl border border-[#E3EFE7] bg-[#F9FCFA] p-3 text-xs"
                    >
                      <div className="flex items-center justify-between font-semibold text-[#17251F]">
                        <span>{getShipmentEventLabel(t, ev.eventType)}</span>
                        <span className="text-[#5D7067]">{formatDateTime(ev.eventTime)}</span>
                      </div>
                      {ev.locationText && <p className="text-[#087C53]">{ev.locationText}</p>}
                      {ev.description && <p className="text-[#5D7067]">{ev.description}</p>}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}

          {order.issues.length > 0 && (
            <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3">
              <h2 className="text-base font-bold text-[#103D30]">
                {t("farmer.stage7.logistics.issuesTitle")}
              </h2>
              <div className="space-y-3">
                {order.issues.map((issue) => (
                  <div
                    key={issue.id}
                    className="rounded-xl border border-[#E3EFE7] bg-[#F9FCFA] p-3 text-sm"
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-semibold text-[#17251F]">
                        {getIssueCategoryLabel(t, issue.category)}
                      </span>
                      <IssueStatusBadge status={issue.status} t={t} />
                    </div>
                    <p className="mt-1 text-xs text-[#5D7067]">{issue.description}</p>
                    {issue.hasEvidence && (
                      <button
                        type="button"
                        onClick={() => void handleDownloadIssueEvidence(issue.id)}
                        className="mt-2 inline-flex items-center gap-1.5 rounded-lg border border-[#D4E6DA] bg-white px-2.5 py-1 text-xs font-semibold text-[#087C53] hover:bg-[#F4FBF7]"
                      >
                        <Download className="h-3.5 w-3.5" />
                        {t("farmer.stage7.logistics.evidenceUpload")}
                      </button>
                    )}
                    {issue.resolutionRemarks && (
                      <p className="mt-2 text-xs font-medium text-[#103D30]">
                        {issue.resolutionRemarks}
                      </p>
                    )}
                    {issue.reportedByRole === "BUYER" &&
                      !["RESOLVED", "REJECTED", "CLOSED"].includes(issue.status) && (
                        <div className="mt-3 space-y-2 border-t border-[#E3EFE7] pt-2">
                          <input
                            type="text"
                            value={issueResolutionNotes[issue.id] ?? ""}
                            onChange={(e) =>
                              setIssueResolutionNotes((prev) => ({
                                ...prev,
                                [issue.id]: e.target.value,
                              }))
                            }
                            placeholder={t("farmer.stage7.logistics.resolutionRemarks")}
                            className="w-full rounded-lg border border-[#D4E6DA] bg-white px-2.5 py-1.5 text-xs text-[#17251F]"
                          />
                          <div className="flex flex-wrap gap-2">
                            <button
                              type="button"
                              disabled={resolvingIssueId === issue.id}
                              onClick={() => void handleResolveBuyerIssue(issue.id, "RESOLUTION_PROPOSED")}
                              className="rounded-lg border border-[#D4E6DA] bg-white px-2.5 py-1 text-xs font-semibold text-[#103D30] hover:bg-[#F4F8F5] disabled:opacity-60"
                            >
                              {t("farmer.stage7.logistics.proposeResolution")}
                            </button>
                            <button
                              type="button"
                              disabled={resolvingIssueId === issue.id}
                              onClick={() => void handleResolveBuyerIssue(issue.id, "RESOLVED")}
                              className="rounded-lg bg-[#087C53] px-2.5 py-1 text-xs font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
                            >
                              {t("farmer.stage7.logistics.markResolved")}
                            </button>
                          </div>
                        </div>
                      )}
                  </div>
                ))}
              </div>
            </div>
          )}

          {order.negotiationHistory.length > 0 && (
            <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3">
              <h2 className="text-base font-bold text-[#103D30]">
                {t("farmer.stage7.negotiations.timelineTitle")}
              </h2>
              <NegotiationTimeline
                events={order.negotiationHistory}
                t={t}
                currency={order.currency}
              />
            </div>
          )}
        </div>

        <div className="space-y-6">
          <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3">
            <h2 className="text-base font-bold text-[#103D30]">
              {t("farmer.stage7.orders.timeline")}
            </h2>
            <OrderStatusTimeline timeline={order.timeline} t={t} />
          </div>

          {order.status !== "COMPLETED" && order.status !== "CANCELLED" && (
            <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3">
              <label className="block text-xs font-semibold text-[#5D7067]">
                {t("farmer.stage7.common.note")}
                <input
                  type="text"
                  value={note}
                  onChange={(e) => setNote(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                />
              </label>

              <div className="flex flex-col gap-2">
                {order.status === "CONFIRMED" && (
                  <button
                    type="button"
                    disabled={updating}
                    onClick={() => void handleStatusTransition("PREPARING")}
                    className="rounded-xl bg-[#087C53] px-4 py-2 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
                  >
                    {t("farmer.stage7.orders.markPreparing")}
                  </button>
                )}
                {order.status === "PREPARING" && (
                  <button
                    type="button"
                    disabled={updating}
                    onClick={() => void handleStatusTransition("READY_FOR_PICKUP")}
                    className="rounded-xl bg-[#087C53] px-4 py-2 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
                  >
                    {t("farmer.stage7.orders.markReady")}
                  </button>
                )}
                {(order.status === "READY_FOR_PICKUP" || order.status === "PICKUP_SCHEDULED") && (
                  <button
                    type="button"
                    disabled={updating}
                    onClick={() => void handleStatusTransition("PICKED_UP")}
                    className="rounded-xl bg-[#087C53] px-4 py-2 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
                  >
                    {t("farmer.stage7.orders.markPickedUp")}
                  </button>
                )}
                {order.status === "PICKED_UP" && (
                  <button
                    type="button"
                    disabled={updating}
                    onClick={() => void handleStatusTransition("IN_TRANSIT")}
                    className="rounded-xl bg-[#087C53] px-4 py-2 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
                  >
                    {t("farmer.stage7.orders.markInTransit")}
                  </button>
                )}
                {order.status === "IN_TRANSIT" && (
                  <button
                    type="button"
                    disabled={updating}
                    onClick={() => void handleStatusTransition("DELIVERED")}
                    className="rounded-xl bg-[#087C53] px-4 py-2 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
                  >
                    {t("farmer.stage7.orders.markDelivered")}
                  </button>
                )}
                {(order.status === "CONFIRMED" || order.status === "PREPARING") && (
                  <button
                    type="button"
                    disabled={updating}
                    onClick={() => void handleStatusTransition("CANCELLATION_REQUESTED")}
                    className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-2 text-sm font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-60"
                  >
                    {t("farmer.stage7.orders.requestCancel")}
                  </button>
                )}
                {order.status === "CANCELLATION_REQUESTED" && (
                  <button
                    type="button"
                    disabled={updating}
                    onClick={() => void handleStatusTransition("CANCELLED")}
                    className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-2 text-sm font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-60"
                  >
                    {t("farmer.stage7.orders.confirmCancellation")}
                  </button>
                )}
              </div>

              <p className="flex items-start gap-1.5 rounded-xl bg-[#F7FAF6] p-2.5 text-xs text-[#5D7067]">
                <CheckCircle2 className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[#087C53]" />
                {t("farmer.stage7.orders.confirmRuleNote")}
              </p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
