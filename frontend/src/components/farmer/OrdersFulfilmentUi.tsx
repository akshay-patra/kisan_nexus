"use client";

import React from "react";
import Link from "next/link";
import {
  ArrowRight,
  Calendar,
  CheckCircle2,
  Clock,
  Handshake,
  MapPin,
  Package,
  Truck,
  AlertTriangle,
} from "lucide-react";
import type {
  OfferDto,
  OfferEventType,
  OfferHistoryEventDto,
  OfferStatus,
  OrderDetailDto,
  OrderIssueCategory,
  OrderIssueStatus,
  OrderStatus,
  OrderStatusHistoryDto,
  PreparationStatus,
  ShipmentEventType,
} from "@/lib/farmerStage7Api";

type Translator = (key: string, values?: Record<string, string | number>) => string;

export function formatInr(amount: number | null | undefined, currency = "INR"): string {
  if (amount == null || Number.isNaN(Number(amount))) return "—";
  try {
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: currency || "INR",
      maximumFractionDigits: 2,
    }).format(Number(amount));
  } catch {
    return `₹${Number(amount).toFixed(2)}`;
  }
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return "—";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function getOfferStatusLabel(t: Translator, status: OfferStatus): string {
  switch (status) {
    case "PENDING":
      return t("farmer.stage7.offerStatus.PENDING");
    case "COUNTERED":
      return t("farmer.stage7.offerStatus.COUNTERED");
    case "ACCEPTED":
      return t("farmer.stage7.offerStatus.ACCEPTED");
    case "REJECTED":
      return t("farmer.stage7.offerStatus.REJECTED");
    case "WITHDRAWN":
      return t("farmer.stage7.offerStatus.WITHDRAWN");
    case "EXPIRED":
      return t("farmer.stage7.offerStatus.EXPIRED");
    case "CONVERTED_TO_ORDER":
      return t("farmer.stage7.offerStatus.CONVERTED_TO_ORDER");
  }
}

export function getOfferEventLabel(t: Translator, eventType: OfferEventType): string {
  switch (eventType) {
    case "CREATED":
      return t("farmer.stage7.offerEvent.CREATED");
    case "COUNTER_OFFER":
      return t("farmer.stage7.offerEvent.COUNTER_OFFER");
    case "MESSAGE":
      return t("farmer.stage7.offerEvent.MESSAGE");
    case "ACCEPTED":
      return t("farmer.stage7.offerEvent.ACCEPTED");
    case "REJECTED":
      return t("farmer.stage7.offerEvent.REJECTED");
    case "WITHDRAWN":
      return t("farmer.stage7.offerEvent.WITHDRAWN");
    case "EXPIRED":
      return t("farmer.stage7.offerEvent.EXPIRED");
    case "ORDER_CREATED":
      return t("farmer.stage7.offerEvent.ORDER_CREATED");
  }
}

export function getOrderStatusLabel(t: Translator, status: OrderStatus): string {
  switch (status) {
    case "PENDING":
      return t("farmer.stage7.orderStatus.PENDING");
    case "CONFIRMED":
      return t("farmer.stage7.orderStatus.CONFIRMED");
    case "AGGREGATING":
      return t("farmer.stage7.orderStatus.AGGREGATING");
    case "PREPARING":
      return t("farmer.stage7.orderStatus.PREPARING");
    case "READY_FOR_PICKUP":
      return t("farmer.stage7.orderStatus.READY_FOR_PICKUP");
    case "PICKUP_SCHEDULED":
      return t("farmer.stage7.orderStatus.PICKUP_SCHEDULED");
    case "PICKED_UP":
      return t("farmer.stage7.orderStatus.PICKED_UP");
    case "IN_TRANSIT":
      return t("farmer.stage7.orderStatus.IN_TRANSIT");
    case "DELIVERED":
      return t("farmer.stage7.orderStatus.DELIVERED");
    case "COMPLETED":
      return t("farmer.stage7.orderStatus.COMPLETED");
    case "CANCELLATION_REQUESTED":
      return t("farmer.stage7.orderStatus.CANCELLATION_REQUESTED");
    case "CANCELLED":
      return t("farmer.stage7.orderStatus.CANCELLED");
    case "DELIVERY_FAILED":
      return t("farmer.stage7.orderStatus.DELIVERY_FAILED");
    case "DISPUTED":
      return t("farmer.stage7.orderStatus.DISPUTED");
    case "ON_HOLD":
      return t("farmer.stage7.orderStatus.ON_HOLD");
  }
}

export function getPrepStatusLabel(t: Translator, status: PreparationStatus): string {
  switch (status) {
    case "NOT_STARTED":
      return t("farmer.stage7.prepStatus.NOT_STARTED");
    case "IN_PROGRESS":
      return t("farmer.stage7.prepStatus.IN_PROGRESS");
    case "READY":
      return t("farmer.stage7.prepStatus.READY");
  }
}

export function getShipmentEventLabel(t: Translator, eventType: ShipmentEventType): string {
  switch (eventType) {
    case "CREATED":
      return t("farmer.stage7.shipmentEvent.CREATED");
    case "PICKUP_SCHEDULED":
      return t("farmer.stage7.shipmentEvent.PICKUP_SCHEDULED");
    case "PICKUP_REQUESTED":
      return t("farmer.stage7.shipmentEvent.PICKUP_REQUESTED");
    case "PICKUP_RESCHEDULE_REQUESTED":
      return t("farmer.stage7.shipmentEvent.PICKUP_RESCHEDULE_REQUESTED");
    case "PICKUP_CONFIRMED":
      return t("farmer.stage7.shipmentEvent.PICKUP_CONFIRMED");
    case "PICKUP_RESCHEDULED":
      return t("farmer.stage7.shipmentEvent.PICKUP_RESCHEDULED");
    case "PICKUP_CANCELLED":
      return t("farmer.stage7.shipmentEvent.PICKUP_CANCELLED");
    case "PICKUP_STARTED":
      return t("farmer.stage7.shipmentEvent.PICKUP_STARTED");
    case "PICKED_UP":
      return t("farmer.stage7.shipmentEvent.PICKED_UP");
    case "IN_TRANSIT":
      return t("farmer.stage7.shipmentEvent.IN_TRANSIT");
    case "ARRIVED_HUB":
      return t("farmer.stage7.shipmentEvent.ARRIVED_HUB");
    case "OUT_FOR_DELIVERY":
      return t("farmer.stage7.shipmentEvent.OUT_FOR_DELIVERY");
    case "DELIVERED":
      return t("farmer.stage7.shipmentEvent.DELIVERED");
    case "DELAY_REPORTED":
      return t("farmer.stage7.shipmentEvent.DELAY_REPORTED");
    case "CANCELLED":
      return t("farmer.stage7.shipmentEvent.CANCELLED");
  }
}

export function getIssueCategoryLabel(t: Translator, category: OrderIssueCategory): string {
  switch (category) {
    case "MISSING_QUANTITY":
      return t("farmer.stage7.issueCategory.MISSING_QUANTITY");
    case "DAMAGED_PRODUCE":
      return t("farmer.stage7.issueCategory.DAMAGED_PRODUCE");
    case "QUALITY_MISMATCH":
      return t("farmer.stage7.issueCategory.QUALITY_MISMATCH");
    case "PICKUP_DELAY":
      return t("farmer.stage7.issueCategory.PICKUP_DELAY");
    case "DELIVERY_DELAY":
      return t("farmer.stage7.issueCategory.DELIVERY_DELAY");
    case "INCORRECT_PRODUCT":
      return t("farmer.stage7.issueCategory.INCORRECT_PRODUCT");
    case "CANCELLATION_REQUEST":
      return t("farmer.stage7.issueCategory.CANCELLATION_REQUEST");
    case "OTHER":
      return t("farmer.stage7.issueCategory.OTHER");
    default:
      return category;
  }
}

export function getIssueStatusLabel(t: Translator, status: OrderIssueStatus): string {
  switch (status) {
    case "SUBMITTED":
      return t("farmer.stage7.issueStatus.SUBMITTED");
    case "UNDER_REVIEW":
      return t("farmer.stage7.issueStatus.UNDER_REVIEW");
    case "AWAITING_RESPONSE":
      return t("farmer.stage7.issueStatus.AWAITING_RESPONSE");
    case "RESOLUTION_PROPOSED":
      return t("farmer.stage7.issueStatus.RESOLUTION_PROPOSED");
    case "RESOLVED":
      return t("farmer.stage7.issueStatus.RESOLVED");
    case "REJECTED":
      return t("farmer.stage7.issueStatus.REJECTED");
    case "CLOSED":
      return t("farmer.stage7.issueStatus.CLOSED");
  }
}

export function OfferStatusBadge({ status, t }: { status: OfferStatus; t: Translator }) {
  const tone =
    status === "CONVERTED_TO_ORDER"
      ? "bg-[#DFF8EA] text-[#087C53] border-[#B6EBD0]"
      : status === "ACCEPTED"
      ? "bg-emerald-50 text-emerald-700 border-emerald-200"
      : status === "COUNTERED"
      ? "bg-amber-50 text-amber-800 border-amber-200"
      : status === "REJECTED" || status === "WITHDRAWN" || status === "EXPIRED"
      ? "bg-rose-50 text-rose-700 border-rose-200"
      : "bg-sky-50 text-sky-700 border-sky-200";

  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${tone}`}>
      {getOfferStatusLabel(t, status)}
    </span>
  );
}

export function OrderStatusBadge({ status, t }: { status: OrderStatus; t: Translator }) {
  const tone =
    status === "COMPLETED" || status === "DELIVERED"
      ? "bg-[#DFF8EA] text-[#087C53] border-[#B6EBD0]"
      : status === "CONFIRMED" || status === "READY_FOR_PICKUP" || status === "PICKUP_SCHEDULED"
      ? "bg-emerald-50 text-emerald-700 border-emerald-200"
      : status === "PREPARING" || status === "PICKED_UP" || status === "IN_TRANSIT"
      ? "bg-sky-50 text-sky-700 border-sky-200"
      : status === "CANCELLED" || status === "DELIVERY_FAILED" || status === "DISPUTED"
      ? "bg-rose-50 text-rose-700 border-rose-200"
      : "bg-amber-50 text-amber-800 border-amber-200";

  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${tone}`}>
      {getOrderStatusLabel(t, status)}
    </span>
  );
}

export function PrepStatusBadge({ status, t }: { status: PreparationStatus; t: Translator }) {
  const tone =
    status === "READY"
      ? "bg-[#DFF8EA] text-[#087C53] border-[#B6EBD0]"
      : status === "IN_PROGRESS"
      ? "bg-amber-50 text-amber-800 border-amber-200"
      : "bg-slate-100 text-slate-700 border-slate-200";
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${tone}`}>
      {getPrepStatusLabel(t, status)}
    </span>
  );
}

export function IssueStatusBadge({ status, t }: { status: OrderIssueStatus; t: Translator }) {
  const tone =
    status === "RESOLVED" || status === "CLOSED"
      ? "bg-[#DFF8EA] text-[#087C53] border-[#B6EBD0]"
      : status === "RESOLUTION_PROPOSED" || status === "UNDER_REVIEW"
      ? "bg-amber-50 text-amber-800 border-amber-200"
      : status === "REJECTED"
      ? "bg-rose-50 text-rose-700 border-rose-200"
      : "bg-sky-50 text-sky-700 border-sky-200";
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${tone}`}>
      {getIssueStatusLabel(t, status)}
    </span>
  );
}

export function Stage7KpiCard({
  label,
  value,
  icon,
  tone = "default",
}: {
  label: string;
  value: number | string;
  icon?: React.ReactNode;
  tone?: "default" | "green" | "amber";
}) {
  const accent =
    tone === "green"
      ? "bg-[#DFF8EA] text-[#087C53]"
      : tone === "amber"
      ? "bg-amber-50 text-amber-700"
      : "bg-[#F4F8F5] text-[#103D30]";
  return (
    <div className="rounded-2xl border border-[#E3EFE7] bg-white p-4 shadow-xs">
      <div className="flex items-center justify-between gap-3">
        <p className="text-xs font-medium text-[#5D7067]">{label}</p>
        {icon && <div className={`flex h-8 w-8 items-center justify-center rounded-xl ${accent}`}>{icon}</div>}
      </div>
      <p className="mt-2 text-2xl font-bold text-[#17251F]">{value}</p>
    </div>
  );
}

export function OfferComparisonBox({ offer, t }: { offer: OfferDto; t: Translator }) {
  const asking = offer.originalAskingPrice ?? null;
  const proposed = offer.currentProposedPrice;
  const diff = asking != null ? Number(proposed) - Number(asking) : null;

  return (
    <div className="grid grid-cols-1 gap-3 rounded-xl border border-[#E3EFE7] bg-[#F7FAF6] p-4 sm:grid-cols-3">
      <div>
        <p className="text-xs text-[#5D7067]">{t("farmer.stage7.bids.originalPrice")}</p>
        <p className="mt-0.5 text-base font-semibold text-[#17251F]">
          {asking != null ? `${formatInr(asking, offer.currency)} / ${offer.unit}` : "—"}
        </p>
      </div>
      <div>
        <p className="text-xs text-[#5D7067]">{t("farmer.stage7.bids.buyerOffer")}</p>
        <p className="mt-0.5 text-base font-bold text-[#087C53]">
          {formatInr(proposed, offer.currency)} / {offer.unit}
        </p>
      </div>
      <div>
        <p className="text-xs text-[#5D7067]">{t("farmer.stage7.bids.difference")}</p>
        <p
          className={`mt-0.5 text-base font-semibold ${
            diff == null
              ? "text-[#5D7067]"
              : diff >= 0
              ? "text-[#087C53]"
              : "text-amber-700"
          }`}
        >
          {diff == null ? "—" : `${diff >= 0 ? "+" : ""}${formatInr(diff, offer.currency)}`}
        </p>
      </div>
    </div>
  );
}

export function OfferCard({
  offer,
  t,
  detailHref,
}: {
  offer: OfferDto;
  t: Translator;
  detailHref: string;
}) {
  return (
    <div className="rounded-2xl border border-[#E3EFE7] bg-white p-4 shadow-xs transition hover:border-[#087C53]/40 sm:p-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs font-semibold text-[#5D7067]">#{offer.offerId}</span>
            <OfferStatusBadge status={offer.status} t={t} />
            {offer.expired && offer.status !== "EXPIRED" && (
              <span className="rounded-full bg-rose-50 px-2 py-0.5 text-xs font-medium text-rose-700">
                {t("farmer.stage7.offerStatus.EXPIRED")}
              </span>
            )}
          </div>
          <h3 className="mt-1.5 text-base font-bold text-[#17251F]">
            {offer.cropName}
            {offer.cropVariety ? ` (${offer.cropVariety})` : ""}
          </h3>
          <p className="mt-0.5 text-sm text-[#5D7067]">
            {t("farmer.stage7.common.buyer")}:{" "}
            <span className="font-medium text-[#17251F]">{offer.buyerDisplayName}</span>
            {offer.buyerCategory ? ` • ${offer.buyerCategory}` : ""}
          </p>
        </div>

        <div className="text-right">
          <p className="text-xs text-[#5D7067]">{t("farmer.stage7.common.totalValue")}</p>
          <p className="text-lg font-bold text-[#103D30]">
            {formatInr(offer.proposedTotalValue, offer.currency)}
          </p>
          <p className="text-xs text-[#5D7067]">
            {offer.currentProposedQuantity} {offer.unit} @ {formatInr(offer.currentProposedPrice, offer.currency)}/{offer.unit}
          </p>
        </div>
      </div>

      {offer.deliveryTerms && (
        <p className="mt-3 flex items-center gap-1.5 text-xs text-[#5D7067]">
          <Truck className="h-3.5 w-3.5 text-[#087C53]" />
          {offer.deliveryTerms}
        </p>
      )}

      <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-[#EDF4EF] pt-3">
        <div className="flex flex-wrap items-center gap-4 text-xs text-[#5D7067]">
          <span className="inline-flex items-center gap-1">
            <Clock className="h-3.5 w-3.5" />
            {formatDateTime(offer.createdAt)}
          </span>
          {offer.expiresAt && (
            <span className="inline-flex items-center gap-1">
              <Calendar className="h-3.5 w-3.5" />
              {t("farmer.stage7.common.expiresAt")}: {formatDateTime(offer.expiresAt)}
            </span>
          )}
        </div>
        <div className="flex items-center gap-2">
          {offer.createdOrderId && (
            <Link
              href={`/farmer/orders/${offer.createdOrderId}`}
              className="inline-flex items-center gap-1 rounded-xl border border-[#087C53] px-3 py-1.5 text-xs font-semibold text-[#087C53] hover:bg-[#DFF8EA]"
            >
              {t("farmer.stage7.bids.viewOrder")}
            </Link>
          )}
          <Link
            href={detailHref}
            className="inline-flex items-center gap-1.5 rounded-xl bg-[#087C53] px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-[#103D30]"
          >
            {t("farmer.stage7.common.viewDetails")}
            <ArrowRight className="h-3.5 w-3.5" />
          </Link>
        </div>
      </div>
    </div>
  );
}

export function NegotiationTimeline({
  events,
  t,
  currency = "INR",
}: {
  events: OfferHistoryEventDto[];
  t: Translator;
  currency?: string;
}) {
  if (!events || events.length === 0) {
    return <p className="text-sm text-[#5D7067]">{t("farmer.stage7.common.noRecords")}</p>;
  }

  return (
    <ol className="space-y-3">
      {events.map((ev) => (
        <li
          key={ev.id}
          className="rounded-xl border border-[#E3EFE7] bg-[#F9FCFA] p-3.5"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex items-center gap-2">
              <Handshake className="h-4 w-4 text-[#087C53]" />
              <span className="text-sm font-semibold text-[#17251F]">
                {getOfferEventLabel(t, ev.eventType)}
              </span>
              <span className="rounded-full bg-white px-2 py-0.5 text-xs font-medium text-[#5D7067] border border-[#E3EFE7]">
                {ev.actorName} ({ev.actorRole})
              </span>
            </div>
            <span className="text-xs text-[#5D7067]">{formatDateTime(ev.createdAt)}</span>
          </div>
          {(ev.proposedPricePerUnit != null || ev.proposedQuantity != null) && (
            <p className="mt-1.5 text-xs font-medium text-[#103D30]">
              {ev.proposedPricePerUnit != null ? formatInr(ev.proposedPricePerUnit, currency) : "—"}
              {ev.unit ? ` / ${ev.unit}` : ""}
              {ev.proposedQuantity != null ? ` • ${ev.proposedQuantity} ${ev.unit ?? ""}` : ""}
            </p>
          )}
          {ev.deliveryTerms && (
            <p className="mt-1 text-xs text-[#5D7067]">
              {t("farmer.stage7.common.deliveryTerms")}: {ev.deliveryTerms}
            </p>
          )}
          {ev.message && <p className="mt-1.5 text-sm text-[#17251F]">{ev.message}</p>}
        </li>
      ))}
    </ol>
  );
}

export function OrderCard({ order, t }: { order: OrderDetailDto; t: Translator }) {
  const firstItem = order.items[0];
  return (
    <div className="rounded-2xl border border-[#E3EFE7] bg-white p-4 shadow-xs transition hover:border-[#087C53]/40 sm:p-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <span className="font-mono text-xs font-semibold text-[#103D30]">
              {order.orderNumber}
            </span>
            <OrderStatusBadge status={order.status} t={t} />
            {order.issues && order.issues.some((i) => i.status !== "RESOLVED" && i.status !== "CLOSED") && (
              <span className="inline-flex items-center gap-1 rounded-full bg-rose-50 px-2 py-0.5 text-xs font-semibold text-rose-700">
                <AlertTriangle className="h-3 w-3" />
                {t("farmer.stage7.logistics.issuesTitle")}
              </span>
            )}
          </div>
          <h3 className="mt-1.5 text-base font-bold text-[#17251F]">
            {firstItem ? firstItem.productName : `Order #${order.orderId}`}
            {order.items.length > 1 ? ` +${order.items.length - 1}` : ""}
          </h3>
          <p className="mt-0.5 text-sm text-[#5D7067]">
            {t("farmer.stage7.common.buyer")}:{" "}
            <span className="font-medium text-[#17251F]">{order.buyerDisplayName}</span>
            {order.buyerCategory ? ` • ${order.buyerCategory}` : ""}
          </p>
        </div>

        <div className="text-right">
          <p className="text-xs text-[#5D7067]">{t("farmer.stage7.common.totalValue")}</p>
          <p className="text-lg font-bold text-[#103D30]">
            {formatInr(order.totalOrderValue, order.currency)}
          </p>
          {firstItem && (
            <p className="text-xs text-[#5D7067]">
              {firstItem.quantity} {firstItem.unit} @ {formatInr(firstItem.unitPrice, order.currency)}
            </p>
          )}
        </div>
      </div>

      <div className="mt-3 flex flex-wrap items-center gap-4 text-xs text-[#5D7067]">
        <span className="inline-flex items-center gap-1">
          <MapPin className="h-3.5 w-3.5 text-[#087C53]" />
          {order.deliveryAddressSnapshot}
        </span>
        {order.shipment?.trackingReference && (
          <span className="inline-flex items-center gap-1">
            <Package className="h-3.5 w-3.5 text-[#087C53]" />
            {order.shipment.trackingReference}
          </span>
        )}
      </div>

      <div className="mt-4 flex flex-wrap items-center justify-between gap-3 border-t border-[#EDF4EF] pt-3">
        <span className="text-xs text-[#5D7067]">
          {t("farmer.stage7.common.createdAt")}: {formatDateTime(order.placedAt)}
        </span>
        <Link
          href={`/farmer/orders/${order.orderId}`}
          className="inline-flex items-center gap-1.5 rounded-xl bg-[#087C53] px-3.5 py-1.5 text-xs font-semibold text-white hover:bg-[#103D30]"
        >
          {t("farmer.stage7.common.viewDetails")}
          <ArrowRight className="h-3.5 w-3.5" />
        </Link>
      </div>
    </div>
  );
}

export function OrderStatusTimeline({
  timeline,
  t,
}: {
  timeline: OrderStatusHistoryDto[];
  t: Translator;
}) {
  if (!timeline || timeline.length === 0) {
    return <p className="text-sm text-[#5D7067]">{t("farmer.stage7.common.noRecords")}</p>;
  }
  return (
    <ol className="space-y-3">
      {timeline.map((step) => (
        <li
          key={step.id}
          className="flex items-start gap-3 rounded-xl border border-[#E3EFE7] bg-[#F9FCFA] p-3"
        >
          <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#087C53]" />
          <div className="min-w-0 flex-1">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-sm font-semibold text-[#17251F]">
                {getOrderStatusLabel(t, step.newStatus)}
              </span>
              <span className="text-xs text-[#5D7067]">{formatDateTime(step.changedAt)}</span>
            </div>
            <p className="text-xs text-[#5D7067]">{step.changedByName}</p>
            {step.note && <p className="mt-1 text-xs text-[#17251F]">{step.note}</p>}
          </div>
        </li>
      ))}
    </ol>
  );
}
