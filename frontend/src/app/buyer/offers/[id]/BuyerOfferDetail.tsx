"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import { ArrowLeft, Check, Clock3, Handshake, X } from "lucide-react";
import { BuyerButton, BuyerErrorState, BuyerSectionHeader, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import {
  acceptBuyerOffer,
  fetchBuyerOfferDetail,
  rejectBuyerOffer,
  submitBuyerCounterOffer,
  withdrawBuyerOffer,
  type OfferDto,
} from "@/lib/buyerPortalApi";
import { useTranslations } from "@/i18n/I18nProvider";

export default function BuyerOfferDetail({ offerId }: { offerId: string }) {
  const t = useTranslations("buyer.portal.stage7");
  const [offer, setOffer] = useState<OfferDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [counterOpen, setCounterOpen] = useState(false);
  const [price, setPrice] = useState("");
  const [quantity, setQuantity] = useState("");
  const [terms, setTerms] = useState("");
  const [message, setMessage] = useState("");
  const [note, setNote] = useState("");

  const load = useCallback(async () => {
    const id = Number(offerId);
    if (!Number.isSafeInteger(id) || id <= 0) {
      setError(t("invalidOffer"));
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const result = await fetchBuyerOfferDetail(id);
      setOffer(result);
      setPrice(String(result.currentProposedPrice));
      setQuantity(String(result.currentProposedQuantity));
      setTerms(result.deliveryTerms ?? "");
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : t("loadError"));
    } finally {
      setLoading(false);
    }
  }, [offerId, t]);

  useEffect(() => { void Promise.resolve().then(() => load()); }, [load]);

  const runAction = async (action: () => Promise<OfferDto>) => {
    if (busy) return;
    setBusy(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await action();
      setOffer(updated);
      setFeedback(t("actionSaved"));
      setCounterOpen(false);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : t("actionFailed"));
    } finally {
      setBusy(false);
    }
  };

  const submitCounter = (event: FormEvent) => {
    event.preventDefault();
    if (!offer || !message.trim()) return;
    void runAction(() => submitBuyerCounterOffer(offer.offerId, {
      proposedPricePerUnit: Number(price),
      proposedQuantity: Number(quantity),
      deliveryTerms: terms.trim() || undefined,
      message: message.trim(),
    }));
  };

  if (loading) return <main className="mx-auto max-w-5xl p-6"><div className="h-80 animate-pulse rounded-2xl bg-[#E5EAE5]" /></main>;
  if (!offer) return <main className="mx-auto max-w-5xl space-y-4 p-6"><BuyerErrorState message={error ?? t("offerUnavailable")} retryLabel={t("retry")} onRetry={() => void load()} /><BuyerButton href="/buyer/offers" variant="secondary">{t("backToOffers")}</BuyerButton></main>;

  const active = !offer.expired && ["PENDING", "COUNTERED"].includes(offer.status) && !offer.createdOrderId;
  const buyerTurn = active && offer.farmerAcceptedAt !== null && offer.buyerAcceptedAt === null;
  const canWithdraw = active && offer.initiatedBy === "BUYER";
  const submitter = offer.initiatedBy === "FARMER" ? offer.farmerName : offer.buyerDisplayName;

  return (
    <main className="mx-auto max-w-5xl space-y-5 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader
        eyebrow={t("offerNumber", { id: offer.offerId })}
        title={`${offer.cropName}${offer.cropVariety ? ` · ${offer.cropVariety}` : ""}`}
        subtitle={t("offerParties", { buyer: offer.buyerDisplayName, supplier: offer.farmerName })}
        badge={<BuyerStatusBadge status={offer.expired ? "EXPIRED" : offer.status} />}
        action={<BuyerButton href="/buyer/offers" variant="secondary" size="sm"><ArrowLeft className="h-4 w-4" />{t("backToOffers")}</BuyerButton>}
      />
      {error && <BuyerErrorState message={error} />}
      {feedback && <p role="status" className="rounded-xl border border-[#168653]/25 bg-[#EAF7EF] p-3 text-sm text-[#174B35]">{feedback}</p>}

      <section className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
        <Metric label={t("quantity")} value={`${offer.currentProposedQuantity} ${offer.unit}`} />
        <Metric label={t("price")} value={`${formatMoney(offer.currentProposedPrice)} / ${offer.unit}`} />
        <Metric label={t("proposedValue")} value={formatMoney(offer.proposedTotalValue)} />
        <Metric label={t("offerExpiry")} value={formatDate(offer.expiresAt)} />
      </section>

      <section className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-5">
        <h2 className="font-bold text-[#174B35]">{t("offerTerms")}</h2>
        <div className="grid gap-3 text-sm sm:grid-cols-2">
          <Detail label={t("supplier")} value={offer.farmerName} />
          <Detail label={t("buyer")} value={offer.buyerDisplayName} />
          <Detail label={t("originalAskingPrice")} value={`${formatMoney(offer.originalAskingPrice)} / ${offer.unit}`} />
          <Detail label={t("deliveryTerms")} value={offer.deliveryTerms} />
          <Detail label={t("pickupLocation")} value={offer.pickupLocation} />
          <Detail label={t("requirementId")} value={offer.requirementId == null ? t("notRecorded") : `#${offer.requirementId}`} />
          <Detail label={t("createdAt")} value={formatDate(offer.createdAt)} />
          <Detail label={t("lastUpdated")} value={formatDate(offer.updatedAt)} />
        </div>
        {offer.buyerMessage && <p className="rounded-xl bg-[#F6F8F5] p-3 text-sm text-[#475569]">{offer.buyerMessage}</p>}
        <div className="flex items-start gap-2 rounded-xl bg-[#F6F8F5] p-3 text-xs text-[#475569]">
          <Clock3 className="mt-0.5 h-4 w-4 shrink-0 text-[#168653]" />
          {buyerTurn ? t("yourTurn") : active ? t("waitingForSupplier") : t("offerNotActionable")}
          {offer.farmerAcceptedAt && offer.buyerAcceptedAt && <span className="font-semibold">{t("bothAccepted")}</span>}
        </div>
      </section>

      {offer.createdOrderId && (
        <BuyerButton href={`/buyer/orders/${offer.createdOrderId}`} variant="primary">
          {t("openCreatedOrder", { id: offer.createdOrderId })}
        </BuyerButton>
      )}

      {buyerTurn && (
        <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <h2 className="flex items-center gap-2 font-bold text-[#174B35]"><Handshake className="h-5 w-5" />{t("respondToOffer")}</h2>
          <div className="flex flex-wrap gap-2">
            <BuyerButton disabled={busy} onClick={() => void runAction(() => acceptBuyerOffer(offer.offerId, note.trim() || undefined))}>
              <Check className="h-4 w-4" />{t("acceptOffer")}
            </BuyerButton>
            <BuyerButton variant="secondary" disabled={busy} onClick={() => setCounterOpen((value) => !value)}>
              {t("counterOffer")}
            </BuyerButton>
            <BuyerButton variant="danger" disabled={busy} onClick={() => void runAction(() => rejectBuyerOffer(offer.offerId, note.trim() || undefined))}>
              <X className="h-4 w-4" />{t("rejectOffer")}
            </BuyerButton>
          </div>
          <label className="block text-xs font-semibold text-[#475569]">{t("decisionNote")}
            <input value={note} maxLength={500} onChange={(event) => setNote(event.target.value)} className="mt-1 w-full rounded-xl border border-[#E5EAE5] px-3 py-2 text-sm" />
          </label>
          {counterOpen && (
            <form onSubmit={submitCounter} className="grid gap-3 border-t border-[#E5EAE5] pt-4 sm:grid-cols-2">
              <Field label={t("counterPrice")} type="number" min="0.01" step="0.01" value={price} onChange={setPrice} required />
              <Field label={t("counterQuantity")} type="number" min="0.001" max={offer.supplyRemainingQuantity ?? undefined} step="0.001" value={quantity} onChange={setQuantity} required />
              <Field label={t("deliveryTerms")} value={terms} onChange={setTerms} maxLength={500} />
              <Field label={t("counterMessage")} value={message} onChange={setMessage} maxLength={1200} required />
              <div className="sm:col-span-2">
                <button type="submit" disabled={busy || Number(price) <= 0 || Number(quantity) <= 0 || !message.trim()}
                  className="min-h-10 rounded-xl bg-[#174B35] px-4 text-sm font-semibold text-white disabled:opacity-50">
                  {busy ? t("sendingOffer") : t("sendCounter")}
                </button>
              </div>
            </form>
          )}
        </section>
      )}
      {canWithdraw && (
        <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <BuyerButton variant="danger" disabled={busy} onClick={() => void runAction(() => withdrawBuyerOffer(offer.offerId, note.trim() || undefined))}>
            {t("withdrawOffer")}
          </BuyerButton>
        </section>
      )}

      <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-5">
        <h2 className="font-bold text-[#174B35]">{t("negotiationTimeline")}</h2>
        {offer.history.length === 0 ? <p className="text-sm text-[#64748B]">{t("noHistory")}</p> :
          <ol className="space-y-4">
            {offer.history.map((event) => (
              <li key={event.id} className="relative border-l-2 border-[#D3DED4] pl-4">
                <span className="absolute -left-[5px] top-1 h-2 w-2 rounded-full bg-[#168653]" />
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="text-sm font-semibold text-[#174B35]">{event.eventType.replaceAll("_", " ")} · {event.actorName || event.actorRole}</p>
                  <time className="text-xs text-[#64748B]">{formatDate(event.createdAt)}</time>
                </div>
                {(event.proposedQuantity != null || event.proposedPricePerUnit != null) && (
                  <p className="mt-1 text-xs text-[#475569]">
                    {event.proposedQuantity ?? "—"} {event.unit ?? offer.unit} · {event.proposedPricePerUnit == null ? "—" : `${formatMoney(event.proposedPricePerUnit)} / ${event.unit ?? offer.unit}`}
                  </p>
                )}
                {event.deliveryTerms && <p className="mt-1 text-xs text-[#475569]">{event.deliveryTerms}</p>}
                {event.message && <p className="mt-1 whitespace-pre-wrap text-sm text-[#475569]">{event.message}</p>}
              </li>
            ))}
          </ol>}
        <p className="text-xs text-[#64748B]">{t("lastProposedBy", { sender: submitter })}</p>
      </section>
    </main>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return <div className="rounded-xl border border-[#E5EAE5] bg-white p-4"><p className="text-[11px] font-semibold uppercase text-[#64748B]">{label}</p><p className="mt-1 text-base font-bold text-[#174B35]">{value}</p></div>;
}

function Detail({ label, value }: { label: string; value: string | null }) {
  return <p><span className="font-semibold text-[#475569]">{label}: </span><span className="text-[#1E2933]">{value || "—"}</span></p>;
}

function Field({
  label, value, onChange, type = "text", min, max, step, maxLength, required,
}: {
  label: string; value: string; onChange: (value: string) => void; type?: string;
  min?: string; max?: number; step?: string; maxLength?: number; required?: boolean;
}) {
  return <label className="block text-xs font-semibold text-[#475569]">{label}
    <input type={type} value={value} onChange={(event) => onChange(event.target.value)} min={min} max={max} step={step} maxLength={maxLength} required={required}
      className="mt-1 w-full rounded-xl border border-[#E5EAE5] px-3 py-2 text-sm outline-none focus:border-[#168653]" />
  </label>;
}

function formatMoney(value: number | null) {
  if (value == null) return "—";
  return new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2 }).format(value);
}

function formatDate(value: string | null) {
  if (!value) return "—";
  return new Date(value).toLocaleString();
}
