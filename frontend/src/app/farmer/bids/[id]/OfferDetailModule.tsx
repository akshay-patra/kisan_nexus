"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { ArrowLeft, CheckCircle2, Handshake, RotateCcw, XCircle } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  acceptOffer,
  counterOffer,
  getFarmerOfferDetail,
  rejectOffer,
  withdrawOffer,
  type OfferDto,
} from "@/lib/farmerStage7Api";
import {
  NegotiationTimeline,
  OfferComparisonBox,
  OfferStatusBadge,
  formatDateTime,
  formatInr,
} from "@/components/farmer/OrdersFulfilmentUi";

export default function OfferDetailModule({
  offerId,
  backHref = "/farmer/bids",
}: {
  offerId: number;
  backHref?: string;
}) {
  const t = useTranslations();
  const [offer, setOffer] = useState<OfferDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [counterPrice, setCounterPrice] = useState("");
  const [counterQty, setCounterQty] = useState("");
  const [counterTerms, setCounterTerms] = useState("");
  const [counterMsg, setCounterMsg] = useState("");
  const [decisionNote, setDecisionNote] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerOfferDetail(offerId);
      setOffer(res);
      setCounterPrice(String(res.currentProposedPrice ?? ""));
      setCounterQty(String(res.currentProposedQuantity ?? ""));
      setCounterTerms(res.deliveryTerms ?? "");
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [offerId, t]);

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

  const isTerminal =
    !offer ||
    offer.expired ||
    offer.status === "REJECTED" ||
    offer.status === "WITHDRAWN" ||
    offer.status === "EXPIRED" ||
    offer.status === "CONVERTED_TO_ORDER" ||
    offer.status === "ACCEPTED";

  // Commented by agent, reason: Prevent farmer from seeing Accept/Counter controls while waiting on buyer response for farmer-initiated or countered offer
  // const canFarmerAcceptOrCounter =
  //   Boolean(offer) &&
  //   !isTerminal &&
  //   (offer?.status === "PENDING" ||
  //     (offer?.status === "COUNTERED" && offer?.farmerAcceptedAt == null));
  // End commented by agent
  const canFarmerAcceptOrCounter =
    Boolean(offer) &&
    !isTerminal &&
    ((offer?.status === "PENDING" && offer?.farmerAcceptedAt == null) ||
      (offer?.status === "COUNTERED" && offer?.farmerAcceptedAt == null));

  const canFarmerWithdraw =
    Boolean(offer) && !isTerminal && offer?.initiatedBy === "FARMER";

  async function handleAccept() {
    if (!offer) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await acceptOffer(offer.offerId, decisionNote.trim() || undefined);
      setOffer(updated);
      setDecisionNote("");
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleReject() {
    if (!offer) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await rejectOffer(offer.offerId, decisionNote.trim() || undefined);
      setOffer(updated);
      setDecisionNote("");
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleWithdraw() {
    if (!offer) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await withdrawOffer(offer.offerId, decisionNote.trim() || undefined);
      setOffer(updated);
      setDecisionNote("");
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleCounter(e: React.FormEvent) {
    e.preventDefault();
    if (!offer) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await counterOffer(offer.offerId, {
        proposedPricePerUnit: Number(counterPrice),
        proposedQuantity: counterQty ? Number(counterQty) : undefined,
        deliveryTerms: counterTerms.trim() || undefined,
        message: counterMsg.trim(),
      });
      setOffer(updated);
      setCounterMsg("");
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  if (loading && !offer) {
    return (
      <div className="rounded-2xl border border-[#E3EFE7] bg-white p-8 text-center text-sm text-[#5D7067]">
        {t("farmer.stage7.common.loading")}
      </div>
    );
  }

  if (!offer) {
    return (
      <div className="space-y-4">
        <Link href={backHref} className="inline-flex items-center gap-1.5 text-sm font-semibold text-[#087C53]">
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
            href={backHref}
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#087C53] hover:underline"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            {t("farmer.stage7.common.backToList")}
          </Link>
          <div className="mt-1.5 flex flex-wrap items-center gap-3">
            <h1 className="text-2xl font-bold text-[#103D30]">
              {offer.cropName}
              {offer.cropVariety ? ` (${offer.cropVariety})` : ""}
            </h1>
            <OfferStatusBadge status={offer.status} t={t} />
          </div>
          <p className="mt-1 text-sm text-[#5D7067]">
            {t("farmer.stage7.common.offerId")}: #{offer.offerId} • {t("farmer.stage7.common.buyer")}:{" "}
            <span className="font-semibold text-[#17251F]">{offer.buyerDisplayName}</span>
          </p>
        </div>

        {offer.createdOrderId && (
          <Link
            href={`/farmer/orders/${offer.createdOrderId}`}
            className="inline-flex items-center gap-2 rounded-xl bg-[#087C53] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#103D30]"
          >
            {t("farmer.stage7.bids.viewOrder")} #{offer.createdOrderId}
          </Link>
        )}
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {offer.expired && (
        <div className="rounded-2xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-800">
          {t("farmer.stage7.bids.expiredNotice")}
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <div className="space-y-6 lg:col-span-2">
          <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-4">
            <OfferComparisonBox offer={offer} t={t} />
            <div className="grid grid-cols-2 gap-4 text-sm sm:grid-cols-4">
              <div>
                <p className="text-xs text-[#5D7067]">{t("farmer.stage7.common.quantity")}</p>
                <p className="font-semibold text-[#17251F]">
                  {offer.currentProposedQuantity} {offer.unit}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#5D7067]">{t("farmer.stage7.common.totalValue")}</p>
                <p className="font-bold text-[#103D30]">
                  {formatInr(offer.proposedTotalValue, offer.currency)}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#5D7067]">{t("farmer.stage7.common.createdAt")}</p>
                <p className="font-medium text-[#17251F]">{formatDateTime(offer.createdAt)}</p>
              </div>
              <div>
                <p className="text-xs text-[#5D7067]">{t("farmer.stage7.common.expiresAt")}</p>
                <p className="font-medium text-[#17251F]">{formatDateTime(offer.expiresAt)}</p>
              </div>
            </div>
            {offer.deliveryTerms && (
              <div className="rounded-xl bg-[#F9FCFA] p-3 text-sm text-[#17251F]">
                <span className="font-semibold">{t("farmer.stage7.common.deliveryTerms")}:</span>{" "}
                {offer.deliveryTerms}
              </div>
            )}
          </div>

          <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5">
            <h2 className="mb-4 text-base font-bold text-[#103D30]">
              {t("farmer.stage7.negotiations.timelineTitle")}
            </h2>
            <NegotiationTimeline events={offer.history} t={t} currency={offer.currency} />
          </div>
        </div>

        <div className="space-y-6">
          {(canFarmerAcceptOrCounter || canFarmerWithdraw) && (
            <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-4">
              <label className="block text-xs font-semibold text-[#5D7067]">
                {t("farmer.stage7.bids.decisionNoteLabel")}
                <input
                  type="text"
                  value={decisionNote}
                  onChange={(e) => setDecisionNote(e.target.value)}
                  className="mt-1.5 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                />
              </label>

              {canFarmerAcceptOrCounter && (
                <div className="flex flex-col gap-2.5">
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() => void handleAccept()}
                    className="inline-flex items-center justify-center gap-2 rounded-xl bg-[#087C53] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
                  >
                    <CheckCircle2 className="h-4 w-4" />
                    {t("farmer.stage7.bids.acceptAction")}
                  </button>
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() => void handleReject()}
                    className="inline-flex items-center justify-center gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-60"
                  >
                    <XCircle className="h-4 w-4" />
                    {t("farmer.stage7.bids.rejectAction")}
                  </button>
                </div>
              )}

              {canFarmerWithdraw && (
                <button
                  type="button"
                  disabled={submitting}
                  onClick={() => void handleWithdraw()}
                  className="inline-flex w-full items-center justify-center gap-2 rounded-xl border border-[#D4E6DA] bg-white px-4 py-2 text-sm font-semibold text-[#17251F] hover:bg-[#F4F8F5] disabled:opacity-60"
                >
                  <RotateCcw className="h-4 w-4" />
                  {t("farmer.stage7.bids.withdrawAction")}
                </button>
              )}
            </div>
          )}

          {canFarmerAcceptOrCounter && (
            <form
              onSubmit={(e) => void handleCounter(e)}
              className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3"
            >
              <h3 className="flex items-center gap-2 text-base font-bold text-[#103D30]">
                <Handshake className="h-4 w-4 text-[#087C53]" />
                {t("farmer.stage7.bids.counterAction")}
              </h3>
              <label className="block text-xs font-semibold text-[#5D7067]">
                {t("farmer.stage7.bids.counterPriceLabel")}
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  required
                  value={counterPrice}
                  onChange={(e) => setCounterPrice(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                />
              </label>
              <label className="block text-xs font-semibold text-[#5D7067]">
                {t("farmer.stage7.bids.counterQuantityLabel")} ({offer.unit})
                <input
                  type="number"
                  step="0.001"
                  min="0.001"
                  value={counterQty}
                  onChange={(e) => setCounterQty(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                />
              </label>
              <label className="block text-xs font-semibold text-[#5D7067]">
                {t("farmer.stage7.common.deliveryTerms")}
                <input
                  type="text"
                  value={counterTerms}
                  onChange={(e) => setCounterTerms(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                />
              </label>
              <label className="block text-xs font-semibold text-[#5D7067]">
                {t("farmer.stage7.bids.counterMessageLabel")}
                <textarea
                  rows={3}
                  required
                  value={counterMsg}
                  onChange={(e) => setCounterMsg(e.target.value)}
                  className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
                />
              </label>
              <button
                type="submit"
                disabled={submitting}
                className="w-full rounded-xl bg-[#103D30] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#087C53] disabled:opacity-60"
              >
                {submitting ? t("farmer.stage7.common.submitting") : t("farmer.stage7.bids.counterAction")}
              </button>
            </form>
          )}
        </div>
      </div>
    </div>
  );
}
