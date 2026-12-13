"use client";

import { useCallback, useEffect, useState } from "react";
import { ArrowLeft, ClipboardList, PackageCheck } from "lucide-react";
import { BuyerButton, BuyerErrorState, BuyerSectionHeader, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import {
  cancelBuyerOrder,
  fetchBuyerOfferDetail,
  fetchBuyerOrderDetail,
  type OfferDto,
  type OrderDetailDto,
} from "@/lib/buyerPortalApi";
import { useTranslations } from "@/i18n/I18nProvider";

export default function BuyerOrderDetail({ orderId }: { orderId: string }) {
  const t = useTranslations("buyer.portal.stage7");
  const [order, setOrder] = useState<OrderDetailDto | null>(null);
  const [offer, setOffer] = useState<OfferDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [cancelling, setCancelling] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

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
    try {
      setOrder(await cancelBuyerOrder(order.orderId));
    } catch (reason) {
      setActionError(reason instanceof Error ? reason.message : t("cancelError"));
    } finally {
      setCancelling(false);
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
  return <div className="rounded-xl border border-[#E5EAE5] bg-white p-4"><p className="text-[11px] font-semibold uppercase text-[#64748B]">{label}</p><p className="mt-1 break-words text-base font-bold text-[#174B35]">{value}</p></div>;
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
