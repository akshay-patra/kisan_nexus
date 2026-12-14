"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import {
  AlertTriangle,
  ArrowLeft,
  CheckCircle2,
  ClipboardList,
  Download,
  Package,
  PackageCheck,
  Truck,
} from "lucide-react";
import { BuyerButton, BuyerErrorState, BuyerSectionHeader, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import {
  cancelBuyerOrder,
  confirmBuyerDelivery,
  downloadBuyerDeliveryProof,
  downloadBuyerStage7IssueEvidence,
  fetchBuyerOfferDetail,
  fetchBuyerOrderDetail,
  reportBuyerStage7Issue,
  resolveBuyerStage7Issue,
  type OfferDto,
  type OrderDetailDto,
} from "@/lib/buyerPortalApi";
import type { OrderIssueCategory } from "@/lib/farmerStage7Api";
import { useTranslations } from "@/i18n/I18nProvider";

export default function BuyerOrderDetail({ orderId }: { orderId: string }) {
  const t = useTranslations("buyer.portal.stage7");
  const [order, setOrder] = useState<OrderDetailDto | null>(null);
  const [offer, setOffer] = useState<OfferDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [cancelling, setCancelling] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  const [deliveredQty, setDeliveredQty] = useState("");
  const [deliveryRemarks, setDeliveryRemarks] = useState("");
  const [confirming, setConfirming] = useState(false);

  const [issueCategory, setIssueCategory] = useState<OrderIssueCategory>("QUALITY_MISMATCH");
  const [issueDescription, setIssueDescription] = useState("");
  const [issueFile, setIssueFile] = useState<File | null>(null);
  const [submittingIssue, setSubmittingIssue] = useState(false);
  const [resolutionNotes, setResolutionNotes] = useState<Record<number, string>>({});
  const [resolvingIssueId, setResolvingIssueId] = useState<number | null>(null);

  const load = useCallback(async () => {
    const id = Number(orderId);
    if (!Number.isSafeInteger(id) || id <= 0) {
      setError(t("invalidOrder"));
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const result = await fetchBuyerOrderDetail(id);
      setOrder(result);
      const totalOrderedQty = result.items.reduce((sum, item) => sum + Number(item.quantity || 0), 0);
      setDeliveredQty(totalOrderedQty > 0 ? String(totalOrderedQty) : "");
      if (result.sourceOfferId != null) {
        setOffer(await fetchBuyerOfferDetail(result.sourceOfferId));
      } else {
        setOffer(null);
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : t("loadError"));
    } finally {
      setLoading(false);
    }
  }, [orderId, t]);

  useEffect(() => { void Promise.resolve().then(() => load()); }, [load]);

  const canCancel = order != null && [
    "PENDING",
    "CONFIRMED",
    "PREPARING",
    "READY_FOR_PICKUP",
    "PICKUP_SCHEDULED",
  ].includes(order.status);

  const handleCancel = async () => {
    if (!order || !window.confirm(t(order.status === "PENDING" ? "confirmCancelOrder" : "confirmCancellationRequest"))) {
      return;
    }
    setCancelling(true);
    setActionError(null);
    setActionSuccess(null);
    try {
      setOrder(await cancelBuyerOrder(order.orderId));
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : t("cancelError"));
    } finally {
      setCancelling(false);
    }
  };

  // Commented by agent, reason: Restrict buyer delivery receipt confirmation strictly to DELIVERED orders
  // const canConfirmDelivery =
  //   order != null && (order.status === "DELIVERED" || order.status === "IN_TRANSIT");
  // End commented by agent
  const canConfirmDelivery = order != null && order.status === "DELIVERED";

  const handleConfirmDelivery = async (event: FormEvent) => {
    event.preventDefault();
    if (!order) return;
    const parsedQty = Number(deliveredQty);
    if (!Number.isFinite(parsedQty) || parsedQty <= 0) {
      setActionError(t("deliveryConfirmError"));
      return;
    }
    setConfirming(true);
    setActionError(null);
    setActionSuccess(null);
    try {
      const updated = await confirmBuyerDelivery(order.orderId, {
        deliveredQuantity: parsedQty,
        deliveryRemarks: deliveryRemarks.trim() || undefined,
      });
      setOrder(updated);
      setActionSuccess(t("deliveryConfirmedSuccess"));
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : t("deliveryConfirmError"));
    } finally {
      setConfirming(false);
    }
  };

  const handleDownloadProof = async () => {
    if (!order) return;
    setActionError(null);
    try {
      await downloadBuyerDeliveryProof(order.orderId);
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : t("loadError"));
    }
  };

  const handleReportIssue = async (event: FormEvent) => {
    event.preventDefault();
    if (!order || !issueDescription.trim()) return;
    setSubmittingIssue(true);
    setActionError(null);
    setActionSuccess(null);
    try {
      await reportBuyerStage7Issue(
        order.orderId,
        { category: issueCategory, description: issueDescription.trim() },
        issueFile
      );
      setIssueDescription("");
      setIssueFile(null);
      setActionSuccess(t("issueReportedSuccess"));
      await load();
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : t("actionFailed"));
    } finally {
      setSubmittingIssue(false);
    }
  };

  const handleResolveFarmerIssue = async (
    issueId: number,
    status: "RESOLUTION_PROPOSED" | "RESOLVED"
  ) => {
    const remarks = (resolutionNotes[issueId] ?? "").trim();
    if (!remarks) return;
    setResolvingIssueId(issueId);
    setActionError(null);
    setActionSuccess(null);
    try {
      await resolveBuyerStage7Issue(issueId, { status, resolutionRemarks: remarks });
      setActionSuccess(t("issueUpdatedSuccess"));
      await load();
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : t("actionFailed"));
    } finally {
      setResolvingIssueId(null);
    }
  };

  const handleDownloadIssueEvidence = async (issueId: number) => {
    setActionError(null);
    try {
      await downloadBuyerStage7IssueEvidence(issueId);
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : t("loadError"));
    }
  };

  if (loading) return <main className="mx-auto max-w-5xl p-6"><div className="h-80 animate-pulse rounded-2xl bg-[#E5EAE5]" /></main>;
  if (!order) return <main className="mx-auto max-w-5xl space-y-4 p-6"><BuyerErrorState message={error ?? t("orderUnavailable")} retryLabel={t("retry")} onRetry={() => void load()} /><BuyerButton href="/buyer/orders" variant="secondary">{t("backToOrders")}</BuyerButton></main>;

  return (
    <main className="mx-auto max-w-5xl space-y-5 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader
        eyebrow={t("orderNumber", { number: order.orderNumber })}
        title={order.items.map((item) => item.productName).join(", ") || t("orderDetails")}
        subtitle={t("orderPlaced", { date: formatDate(order.placedAt) })}
        badge={<BuyerStatusBadge status={order.status} />}
        action={<BuyerButton href="/buyer/orders" variant="secondary" size="sm"><ArrowLeft className="h-4 w-4" />{t("backToOrders")}</BuyerButton>}
      />
      {error && <BuyerErrorState message={error} retryLabel={t("retry")} onRetry={() => void load()} />}
      {actionError && <BuyerErrorState message={actionError} />}
      {actionSuccess && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm font-medium text-emerald-800">
          {actionSuccess}
        </div>
      )}

      <section className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Metric label={t("totalValue")} value={formatMoney(order.totalOrderValue, order.currency)} />
        <Metric label={t("expectedDate")} value={order.expectedPickupOrDeliveryDate ?? t("notRecorded")} />
        <Metric label={t("supplier")} value={offer?.farmerName ?? t("notRecorded")} />
        <Metric label={t("acceptedOffer")} value={order.sourceOfferId == null ? t("notRecorded") : `#${order.sourceOfferId}`} />
      </section>

      <section className="grid gap-5 lg:grid-cols-2">
        <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <h2 className="flex items-center gap-2 font-bold text-[#174B35]"><PackageCheck className="h-5 w-5" />{t("commercialSummary")}</h2>
          <div className="space-y-3">
            {order.items.map((item) => (
              <article key={item.id} className="rounded-xl bg-[#F6F8F5] p-3">
                <p className="font-semibold text-[#174B35]">{item.productName}</p>
                <p className="mt-1 text-xs text-[#64748B]">{t("quantity")}: {item.quantity} {item.unit} · {t("unitPrice")}: {formatMoney(item.unitPrice, order.currency)}</p>
                <p className="mt-1 text-xs text-[#64748B]">{t("grade")}: {item.qualityGrade ?? t("notRecorded")} · {t("lineTotal")}: {formatMoney(item.lineTotal, order.currency)}</p>
              </article>
            ))}
          </div>
          <Detail label={t("deliveryAddress")} value={order.deliveryAddressSnapshot} />
          <Detail label={t("deliveryTerms")} value={order.deliveryTerms} />
          <Detail label={t("paymentTerms")} value={order.paymentTerms} />
          {order.sourceOfferId != null && (
            <BuyerButton href={`/buyer/offers/${order.sourceOfferId}`} variant="secondary" size="sm">{t("viewAcceptedOffer")}</BuyerButton>
          )}
        </section>

        <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <h2 className="flex items-center gap-2 font-bold text-[#174B35]"><ClipboardList className="h-5 w-5" />{t("orderTimeline")}</h2>
          {order.timeline.length === 0 ? <p className="text-sm text-[#64748B]">{t("noHistory")}</p> :
            <ol className="space-y-3">
              {order.timeline.map((event) => (
                <li key={event.id} className="border-l-2 border-[#D3DED4] pl-3">
                  <p className="text-sm font-semibold text-[#174B35]">{event.newStatus.replaceAll("_", " ")}</p>
                  <p className="text-xs text-[#64748B]">{formatDate(event.changedAt)} · {event.changedByName}</p>
                  {event.note && <p className="mt-1 text-xs text-[#475569]">{event.note}</p>}
                </li>
              ))}
            </ol>}
        </section>
      </section>

      {order.negotiationHistory.length > 0 && (
        <section className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <h2 className="font-bold text-[#174B35]">{t("negotiationHistory")}</h2>
          {order.negotiationHistory.map((event) => (
            <article key={event.id} className="border-l-2 border-[#D3DED4] pl-3">
              <p className="text-sm font-semibold text-[#174B35]">{event.eventType.replaceAll("_", " ")} · {event.actorName || event.actorRole}</p>
              <p className="text-xs text-[#64748B]">{formatDate(event.createdAt)}</p>
              {event.message && <p className="mt-1 text-sm text-[#475569]">{event.message}</p>}
            </article>
          ))}
        </section>
      )}

      {canConfirmDelivery && (
        <section className="rounded-2xl border border-[#168653]/30 bg-[#F4FBF7] p-5 space-y-4">
          <div className="flex items-start gap-3">
            <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-[#168653]" />
            <div>
              <h2 className="text-base font-bold text-[#174B35]">{t("confirmDeliveryTitle")}</h2>
              <p className="text-xs text-[#475569]">{t("confirmDeliveryDesc")}</p>
            </div>
          </div>
          <form onSubmit={handleConfirmDelivery} className="grid gap-3 sm:grid-cols-2">
            <label className="block text-xs font-semibold text-[#475569]">
              {t("deliveredQtyLabel")} ({order.items[0]?.unit ?? "KG"})
              <input
                type="number"
                min="0.001"
                step="0.001"
                value={deliveredQty}
                onChange={(e) => setDeliveredQty(e.target.value)}
                required
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-white px-3 py-2 text-sm text-[#1E2933]"
              />
            </label>
            <label className="block text-xs font-semibold text-[#475569]">
              {t("deliveryRemarksLabel")}
              <input
                type="text"
                maxLength={1000}
                value={deliveryRemarks}
                onChange={(e) => setDeliveryRemarks(e.target.value)}
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-white px-3 py-2 text-sm text-[#1E2933]"
              />
            </label>
            <div className="sm:col-span-2">
              <BuyerButton type="submit" variant="primary" disabled={confirming}>
                {confirming ? t("confirmingDelivery") : t("confirmDeliveryBtn")}
              </BuyerButton>
            </div>
          </form>
        </section>
      )}

      {(order.preparation || order.shipment) && (
        <section className="grid gap-5 lg:grid-cols-2">
          {order.preparation && (
            <section className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-5">
              <div className="flex items-center justify-between gap-2">
                <h2 className="flex items-center gap-2 font-bold text-[#174B35]">
                  <Package className="h-5 w-5" />
                  {t("fulfilmentPrep")}
                </h2>
                <BuyerStatusBadge status={order.preparation.preparationStatus} />
              </div>
              <Detail
                label={t("preparedQty")}
                value={`${order.preparation.preparedQuantity} / ${order.preparation.confirmedQuantity} ${order.preparation.unit}`}
              />
              {order.preparation.packagingNotes && (
                <Detail label={t("grade")} value={order.preparation.packagingNotes} />
              )}
              {order.preparation.remarks && (
                <p className="text-xs text-[#64748B]">{order.preparation.remarks}</p>
              )}
            </section>
          )}

          {order.shipment && (
            <section className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-5">
              <div className="flex items-center justify-between gap-2">
                <h2 className="flex items-center gap-2 font-bold text-[#174B35]">
                  <Truck className="h-5 w-5" />
                  {t("shipmentTracking")}
                </h2>
                <BuyerStatusBadge status={order.shipment.shipmentStatus} />
              </div>
              {order.shipment.trackingReference && (
                <Detail label={t("trackingRef")} value={order.shipment.trackingReference} />
              )}
              {(order.shipment.plannedPickupAt || order.shipment.pickupWindow) && (
                <Detail
                  label={t("pickupWindow")}
                  value={[
                    order.shipment.plannedPickupAt ? formatDate(order.shipment.plannedPickupAt) : null,
                    order.shipment.pickupWindow,
                  ]
                    .filter(Boolean)
                    .join(" · ")}
                />
              )}
              {(order.shipment.carrierName || order.shipment.vehicleNumber) && (
                <Detail
                  label={t("carrierDetails")}
                  value={[order.shipment.carrierName, order.shipment.vehicleType, order.shipment.vehicleNumber]
                    .filter(Boolean)
                    .join(" · ")}
                />
              )}
              {order.shipment.hasDeliveryProof && (
                <div>
                  <BuyerButton
                    type="button"
                    variant="secondary"
                    size="sm"
                    onClick={() => void handleDownloadProof()}
                  >
                    <Download className="h-4 w-4" />
                    {t("downloadProof")}
                  </BuyerButton>
                </div>
              )}
              {order.shipment.events.length > 0 && (
                <ol className="space-y-2 border-t border-[#E5EAE5] pt-3">
                  {order.shipment.events.map((ev) => (
                    <li key={ev.id} className="border-l-2 border-[#D3DED4] pl-3 text-xs">
                      <p className="font-semibold text-[#174B35]">
                        {ev.eventType.replaceAll("_", " ")} · {formatDate(ev.eventTime)}
                      </p>
                      {ev.locationText && <p className="text-[#168653]">{ev.locationText}</p>}
                      {ev.description && <p className="text-[#64748B]">{ev.description}</p>}
                    </li>
                  ))}
                </ol>
              )}
            </section>
          )}
        </section>
      )}

      <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-5">
        <h2 className="flex items-center gap-2 font-bold text-[#174B35]">
          <AlertTriangle className="h-5 w-5" />
          {t("issuesTitle")}
        </h2>
        {order.issues.length === 0 ? (
          <p className="text-sm text-[#64748B]">{t("noIssues")}</p>
        ) : (
          <div className="space-y-3">
            {order.issues.map((issue) => (
              <article key={issue.id} className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3.5 text-sm space-y-2">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="font-semibold text-[#174B35]">
                    {issue.category.replaceAll("_", " ")} · {issue.reportedByRole}
                  </span>
                  <BuyerStatusBadge status={issue.status} />
                </div>
                <p className="text-xs text-[#475569]">{issue.description}</p>
                {issue.resolutionRemarks && (
                  <p className="text-xs font-medium text-[#174B35]">{issue.resolutionRemarks}</p>
                )}
                {issue.hasEvidence && (
                  <BuyerButton
                    type="button"
                    variant="secondary"
                    size="sm"
                    onClick={() => void handleDownloadIssueEvidence(issue.id)}
                  >
                    <Download className="h-3.5 w-3.5" />
                    {t("issueEvidenceDownload")}
                  </BuyerButton>
                )}
                {issue.reportedByRole === "FARMER" &&
                  !["RESOLVED", "REJECTED", "CLOSED"].includes(issue.status) && (
                    <div className="space-y-2 border-t border-[#D5E4DA] pt-2">
                      <input
                        type="text"
                        value={resolutionNotes[issue.id] ?? ""}
                        onChange={(e) =>
                          setResolutionNotes((prev) => ({
                            ...prev,
                            [issue.id]: e.target.value,
                          }))
                        }
                        placeholder={t("resolutionRemarksLabel")}
                        className="w-full rounded-lg border border-[#D4E6DA] bg-white px-3 py-1.5 text-xs text-[#1E2933]"
                      />
                      <div className="flex flex-wrap gap-2">
                        <BuyerButton
                          type="button"
                          variant="secondary"
                          size="sm"
                          disabled={resolvingIssueId === issue.id}
                          onClick={() => void handleResolveFarmerIssue(issue.id, "RESOLUTION_PROPOSED")}
                        >
                          {t("proposeResolution")}
                        </BuyerButton>
                        <BuyerButton
                          type="button"
                          variant="primary"
                          size="sm"
                          disabled={resolvingIssueId === issue.id}
                          onClick={() => void handleResolveFarmerIssue(issue.id, "RESOLVED")}
                        >
                          {t("markResolved")}
                        </BuyerButton>
                      </div>
                    </div>
                  )}
              </article>
            ))}
          </div>
        )}

        {!["COMPLETED", "CANCELLED"].includes(order.status) && (
          <form onSubmit={handleReportIssue} className="grid gap-3 border-t border-[#E5EAE5] pt-4 sm:grid-cols-2">
            <div className="sm:col-span-2">
              <h3 className="text-sm font-bold text-[#174B35]">{t("reportIssueTitle")}</h3>
            </div>
            <label className="block text-xs font-semibold text-[#475569]">
              {t("issueCategory")}
              <select
                value={issueCategory}
                onChange={(e) => setIssueCategory(e.target.value as OrderIssueCategory)}
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-white px-3 py-2 text-sm text-[#1E2933]"
              >
                <option value="QUALITY_MISMATCH">QUALITY MISMATCH</option>
                <option value="MISSING_QUANTITY">MISSING QUANTITY</option>
                <option value="DAMAGED_PRODUCE">DAMAGED PRODUCE</option>
                <option value="DELIVERY_DELAY">DELIVERY DELAY</option>
                <option value="PICKUP_DELAY">PICKUP DELAY</option>
                <option value="INCORRECT_PRODUCT">INCORRECT PRODUCT</option>
                <option value="OTHER">OTHER</option>
              </select>
            </label>
            <label className="block text-xs font-semibold text-[#475569]">
              {t("issueEvidenceFile")}
              <input
                type="file"
                accept="image/*,application/pdf"
                onChange={(e) => setIssueFile(e.target.files?.[0] ?? null)}
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-white px-3 py-1.5 text-xs text-[#1E2933]"
              />
            </label>
            <label className="block text-xs font-semibold text-[#475569] sm:col-span-2">
              {t("issueDescription")}
              <textarea
                rows={2}
                maxLength={1500}
                value={issueDescription}
                onChange={(e) => setIssueDescription(e.target.value)}
                required
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-white px-3 py-2 text-sm text-[#1E2933]"
              />
            </label>
            <div className="sm:col-span-2">
              <BuyerButton
                type="submit"
                variant="secondary"
                size="sm"
                disabled={submittingIssue || !issueDescription.trim()}
              >
                {submittingIssue ? t("submittingIssue") : t("submitIssueBtn")}
              </BuyerButton>
            </div>
          </form>
        )}
      </section>

      <section className="flex flex-col gap-3 rounded-xl bg-[#F6F8F5] p-4 sm:flex-row sm:items-center sm:justify-between">
        <p className="text-xs leading-5 text-[#64748B]">{t("orderActionsNote")}</p>
        {canCancel && (
          <BuyerButton
            variant="danger"
            size="sm"
            disabled={cancelling}
            onClick={() => void handleCancel()}
          >
            {cancelling ? t("cancelling") : order.status === "PENDING" ? t("cancelOrder") : t("requestCancellation")}
          </BuyerButton>
        )}
      </section>
    </main>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  // Commented by agent, reason: Replaced break-words with Tailwind v4 canonical class wrap-break-word
  // return <div className="rounded-xl border border-[#E5EAE5] bg-white p-4"><p className="text-[11px] font-semibold uppercase text-[#64748B]">{label}</p><p className="mt-1 break-words text-base font-bold text-[#174B35]">{value}</p></div>;
  // End commented by agent
  return <div className="rounded-xl border border-[#E5EAE5] bg-white p-4"><p className="text-[11px] font-semibold uppercase text-[#64748B]">{label}</p><p className="mt-1 wrap-break-word text-base font-bold text-[#174B35]">{value}</p></div>;
}

function Detail({ label, value }: { label: string; value: string | null }) {
  return <p className="text-sm"><span className="font-semibold text-[#475569]">{label}: </span>{value || "—"}</p>;
}

function formatMoney(value: number, currency: string) {
  return new Intl.NumberFormat("en-IN", { style: "currency", currency: currency || "INR", maximumFractionDigits: 2 }).format(value);
}

function formatDate(value: string) {
  return new Date(value).toLocaleString();
}
