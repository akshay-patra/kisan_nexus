"use client";

import { FormEvent, useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import { BuyerButton, BuyerErrorState, BuyerSectionHeader } from "@/components/buyer/BuyerUi";
import { fetchMarketplaceSupply, submitBuyerOffer, type MarketplaceSupplyDto } from "@/lib/buyerPortalApi";
import { useTranslations } from "@/i18n/I18nProvider";

export default function CreateBuyerOffer({
  listingId,
  requirementId,
}: {
  listingId: string;
  requirementId: string;
}) {
  const router = useRouter();
  const t = useTranslations("buyer.portal.stage7");
  const [supply, setSupply] = useState<MarketplaceSupplyDto | null>(null);
  const [quantity, setQuantity] = useState("");
  const [price, setPrice] = useState("");
  const [deliveryTerms, setDeliveryTerms] = useState("");
  const [pickupLocation, setPickupLocation] = useState("");
  const [message, setMessage] = useState("");
  const [expiresOn, setExpiresOn] = useState(defaultExpiryDate());
  const [review, setReview] = useState(false);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const parsedListingId = Number(listingId);
  const validListingId = Number.isSafeInteger(parsedListingId) && parsedListingId > 0;

  useEffect(() => {
    if (!validListingId) return;
    let active = true;
    void fetchMarketplaceSupply(parsedListingId).then((item) => {
      if (!active) return;
      setSupply(item);
      setPrice(String(item.askingPricePerUnit));
      setPickupLocation(item.approximateLocation ?? "");
    }).catch((reason: unknown) => {
      if (active) setError(reason instanceof Error ? reason.message : t("loadError"));
    }).finally(() => {
      if (active) setLoading(false);
    });
    return () => { active = false; };
  }, [parsedListingId, t, validListingId]);

  const quantityNumber = Number(quantity);
  const priceNumber = Number(price);
  const valid = !!supply && Number.isFinite(quantityNumber) && quantityNumber > 0
    && quantityNumber <= supply.availableQuantity && Number.isFinite(priceNumber) && priceNumber > 0;

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (!supply || !valid || submitting) return;
    if (new Date(`${expiresOn}T23:59:59`).getTime() <= Date.now()) {
      setError(t("expiryMustBeFuture"));
      setReview(false);
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      const offer = await submitBuyerOffer({
        supplyListingId: supply.id,
        ...(Number.isSafeInteger(Number(requirementId)) && Number(requirementId) > 0
          ? { requirementId: Number(requirementId) } : {}),
        offeredQuantity: quantityNumber,
        unit: supply.unit,
        offeredPricePerUnit: priceNumber,
        deliveryTerms: deliveryTerms.trim() || undefined,
        pickupLocation: pickupLocation.trim() || undefined,
        message: message.trim() || undefined,
        expiresAt: new Date(`${expiresOn}T23:59:59`).toISOString(),
      });
      router.push(`/buyer/offers/${offer.offerId}`);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : t("submitError"));
      setReview(false);
    } finally {
      setSubmitting(false);
    }
  };

  if (!validListingId) return <main className="mx-auto max-w-3xl space-y-4 p-6"><BuyerErrorState message={t("selectListingFirst")} /><BuyerButton href="/buyer/marketplace" variant="secondary">{t("browseSupplies")}</BuyerButton></main>;
  if (loading) return <main className="mx-auto max-w-3xl p-6"><div className="h-72 animate-pulse rounded-2xl bg-[#E5EAE5]" /></main>;
  if (!supply) return <main className="mx-auto max-w-3xl space-y-4 p-6"><BuyerErrorState message={error ?? t("selectListingFirst")} /><BuyerButton href="/buyer/marketplace" variant="secondary">{t("browseSupplies")}</BuyerButton></main>;

  return (
    <main className="mx-auto max-w-3xl space-y-5 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader title={t("createOfferTitle")} subtitle={t("createOfferSubtitle")} />
      {error && <BuyerErrorState message={error} />}
      <form onSubmit={submit} className="space-y-5 rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <section className="rounded-xl bg-[#F6F8F5] p-4">
          <h2 className="font-bold text-[#174B35]">{supply.productName}{supply.variety ? ` · ${supply.variety}` : ""}</h2>
          <p className="mt-1 text-sm text-[#64748B]">{t("supplierLabel", { supplier: supply.supplierName })} · {supply.approximateLocation ?? t("notRecorded")}</p>
          <p className="mt-2 text-sm">{t("availableQty", { quantity: supply.availableQuantity, unit: supply.unit })}</p>
          <p className="mt-1 text-xs text-[#64748B]">{t("askingPrice", { price: supply.askingPricePerUnit, unit: supply.unit })}</p>
        </section>

        <div className="grid gap-4 sm:grid-cols-2">
          <Field label={t("purchaseQuantity")} type="number" min="0.001" max={supply.availableQuantity} step="0.001" value={quantity} onChange={setQuantity} required />
          <Field label={t("proposedPrice")} type="number" min="0.01" step="0.01" value={price} onChange={setPrice} required />
          <Field label={t("offerExpiry")} type="date" min={tomorrowDate()} value={expiresOn} onChange={setExpiresOn} required />
          <Field label={t("pickupLocation")} value={pickupLocation} onChange={setPickupLocation} maxLength={500} />
        </div>
        <Field label={t("deliveryTerms")} value={deliveryTerms} onChange={setDeliveryTerms} maxLength={500} />
        <Field label={t("buyerNotes")} value={message} onChange={setMessage} maxLength={1200} multiline />
        <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs leading-5 text-amber-900">
          {t("availabilityWarning")}
        </div>

        {review && (
          <section className="space-y-2 rounded-xl border border-[#168653]/25 bg-[#EAF7EF] p-4 text-sm">
            <h2 className="font-bold text-[#174B35]">{t("reviewSummary")}</h2>
            <p>{t("summaryProduct")}: {supply.productName} · {t("supplierLabel", { supplier: supply.supplierName })}</p>
            <p>{t("summaryQuantity")}: {quantity} {supply.unit}</p>
            <p>{t("summaryPrice")}: {formatMoney(priceNumber)} / {supply.unit}</p>
            <p>{t("summaryTotal")}: {formatMoney(quantityNumber * priceNumber)}</p>
            <p>{t("summaryExpiry")}: {expiresOn}</p>
          </section>
        )}
        <div className="flex flex-wrap justify-end gap-2">
          <BuyerButton href={`/buyer/marketplace/${supply.id}`} variant="secondary">{t("cancel")}</BuyerButton>
          {review ? (
            <button type="submit" disabled={!valid || submitting} className="min-h-10 rounded-xl bg-[#174B35] px-4 text-sm font-semibold text-white disabled:opacity-50">
              {submitting ? t("sendingOffer") : t("confirmSend")}
            </button>
          ) : (
            <button type="button" disabled={!valid} onClick={() => {
              if (new Date(`${expiresOn}T23:59:59`).getTime() <= Date.now()) {
                setError(t("expiryMustBeFuture"));
                return;
              }
              setReview(true);
            }} className="min-h-10 rounded-xl bg-[#174B35] px-4 text-sm font-semibold text-white disabled:opacity-50">
              {t("reviewOffer")}
            </button>
          )}
        </div>
      </form>
    </main>
  );
}

function Field({
  label, value, onChange, type = "text", min, max, step, maxLength, required, multiline = false,
}: {
  label: string; value: string; onChange: (value: string) => void; type?: string;
  min?: string; max?: number | string; step?: string; maxLength?: number; required?: boolean; multiline?: boolean;
}) {
  const classes = "mt-1 w-full rounded-xl border border-[#E5EAE5] px-3 py-2.5 text-sm outline-none focus:border-[#168653]";
  return (
    <label className="block text-xs font-semibold text-[#475569]">
      {label}
      {multiline ? <textarea rows={3} value={value} onChange={(event) => onChange(event.target.value)} maxLength={maxLength} className={classes} /> :
        <input type={type} value={value} onChange={(event) => onChange(event.target.value)} min={min} max={max} step={step} maxLength={maxLength} required={required} className={classes} />}
    </label>
  );
}

function defaultExpiryDate() {
  const date = new Date();
  date.setDate(date.getDate() + 7);
  return date.toISOString().slice(0, 10);
}

function tomorrowDate() {
  const date = new Date();
  date.setDate(date.getDate() + 1);
  return date.toISOString().slice(0, 10);
}

function formatMoney(value: number) {
  return new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2 }).format(value);
}
