"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { Handshake, Plus } from "lucide-react";
import { BuyerButton, BuyerErrorState, BuyerSectionHeader, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import { fetchBuyerOffersList, type OfferDto } from "@/lib/buyerPortalApi";
import { useTranslations } from "@/i18n/I18nProvider";

const PAGE_SIZE = 10;

export default function BuyerOffers() {
  const t = useTranslations("buyer.portal.stage7");
  const [offers, setOffers] = useState<OfferDto[]>([]);
  const [query, setQuery] = useState("");
  const [status, setStatus] = useState("ALL");
  const [view, setView] = useState("ALL");
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setOffers(await fetchBuyerOffersList());
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : t("loadError"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => { void Promise.resolve().then(() => load()); }, [load]);

  const filtered = useMemo(() => {
    const needle = query.trim().toLowerCase();
    return offers.filter((offer) => {
      const received = offer.initiatedBy === "FARMER";
      const active = !offer.expired && ["PENDING", "COUNTERED"].includes(offer.status);
      if (view === "RECEIVED" && !received) return false;
      if (view === "SENT" && received) return false;
      if (view === "ACTIVE" && !active) return false;
      if (view === "HISTORY" && active) return false;
      if (status !== "ALL" && offer.status !== status) return false;
      return !needle || [
        offer.offerId, offer.farmerName, offer.cropName, offer.cropVariety, offer.status,
      ].some((value) => String(value ?? "").toLowerCase().includes(needle));
    }).sort((a, b) => Date.parse(b.updatedAt) - Date.parse(a.updatedAt));
  }, [offers, query, status, view]);

  const pageCount = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const rows = filtered.slice(page * PAGE_SIZE, (page + 1) * PAGE_SIZE);
  const setViewAndReset = (next: string) => { setView(next); setPage(0); };

  return (
    <main className="mx-auto max-w-[1440px] space-y-5 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader
        eyebrow={t("eyebrow")}
        title={t("offersTitle")}
        subtitle={t("offersSubtitle")}
        action={<BuyerButton href="/buyer/marketplace" variant="secondary" size="sm"><Plus className="h-4 w-4" />{t("browseSupplies")}</BuyerButton>}
      />
      {error && <BuyerErrorState message={error} retryLabel={t("retry")} onRetry={() => void load()} />}

      <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-5">
        <div className="flex flex-wrap gap-2" role="tablist" aria-label={t("offerViews")}>
          {[
            ["ALL", t("allOffers")], ["RECEIVED", t("receivedOffers")],
            ["SENT", t("sentOffers")], ["ACTIVE", t("activeNegotiations")],
            ["HISTORY", t("history")],
          ].map(([key, label]) => (
            <button key={key} type="button" role="tab" aria-selected={view === key}
              onClick={() => setViewAndReset(key)}
              className={`rounded-full border px-3 py-1.5 text-xs font-semibold ${view === key ? "border-[#168653] bg-[#EAF7EF] text-[#174B35]" : "border-[#E5EAE5] text-[#64748B]"}`}>
              {label}
            </button>
          ))}
        </div>
        <div className="grid gap-3 sm:grid-cols-[1fr_auto]">
          <input value={query} onChange={(event) => { setQuery(event.target.value); setPage(0); }}
            placeholder={t("searchOffers")} className="h-10 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3 text-sm outline-none focus:border-[#168653]" />
          <select value={status} onChange={(event) => { setStatus(event.target.value); setPage(0); }}
            className="h-10 rounded-xl border border-[#E5EAE5] bg-white px-3 text-sm">
            <option value="ALL">{t("allStatuses")}</option>
            {["PENDING", "COUNTERED", "ACCEPTED", "REJECTED", "WITHDRAWN", "EXPIRED", "CONVERTED_TO_ORDER"].map((item) =>
              <option key={item} value={item}>{item.replaceAll("_", " ")}</option>)}
          </select>
        </div>

        {loading ? <div className="h-36 animate-pulse rounded-xl bg-[#F6F8F5]" /> :
          rows.length === 0 ? (
            <div className="rounded-xl border border-dashed border-[#D3DED4] p-8 text-center">
              <Handshake className="mx-auto h-8 w-8 text-[#168653]" />
              <h2 className="mt-3 font-semibold text-[#174B35]">{t("noOffersTitle")}</h2>
              <p className="mt-1 text-sm text-[#64748B]">{t("noOffersDescription")}</p>
            </div>
          ) : (
            <div className="space-y-3">
              {rows.map((offer) => (
                <article key={offer.offerId} className="grid gap-3 rounded-xl border border-[#E5EAE5] p-4 sm:grid-cols-[1fr_auto] sm:items-center">
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <h2 className="font-bold text-[#174B35]">{offer.cropName}{offer.cropVariety ? ` · ${offer.cropVariety}` : ""}</h2>
                      <BuyerStatusBadge status={offer.expired ? "EXPIRED" : offer.status} />
                    </div>
                    <p className="mt-1 text-xs text-[#64748B]">
                      {t(offer.initiatedBy === "FARMER" ? "receivedFrom" : "sentTo", { supplier: offer.farmerName })}
                      {" · "}{t("offerNumber", { id: offer.offerId })}
                    </p>
                    <div className="mt-3 grid gap-2 text-sm sm:grid-cols-3">
                      <p><span className="text-[#64748B]">{t("quantity")}: </span>{offer.currentProposedQuantity} {offer.unit}</p>
                      <p><span className="text-[#64748B]">{t("price")}: </span>{formatMoney(offer.currentProposedPrice)} / {offer.unit}</p>
                      <p><span className="text-[#64748B]">{t("proposedValue")}: </span>{formatMoney(offer.proposedTotalValue)}</p>
                    </div>
                  </div>
                  <Link href={`/buyer/offers/${offer.offerId}`} className="inline-flex min-h-9 items-center justify-center rounded-xl bg-[#174B35] px-4 text-xs font-semibold text-white hover:bg-[#168653]">
                    {t("viewDetails")}
                  </Link>
                </article>
              ))}
            </div>
          )}
        {!loading && filtered.length > PAGE_SIZE && (
          <div className="flex items-center justify-between border-t border-[#E5EAE5] pt-3 text-sm">
            <button type="button" disabled={page === 0} onClick={() => setPage((value) => Math.max(0, value - 1))} className="rounded-lg border px-3 py-2 disabled:opacity-40">{t("previous")}</button>
            <span className="text-xs text-[#64748B]">{t("pageOf", { page: page + 1, total: pageCount })}</span>
            <button type="button" disabled={page + 1 >= pageCount} onClick={() => setPage((value) => Math.min(pageCount - 1, value + 1))} className="rounded-lg border px-3 py-2 disabled:opacity-40">{t("next")}</button>
          </div>
        )}
      </section>
    </main>
  );
}

function formatMoney(value: number) {
  return new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 2 }).format(value);
}
