"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import { ArrowLeft, RefreshCw, Search, Send } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { getFarmerBidsOverview, type OfferDto } from "@/lib/farmerStage7Api";
import { OfferCard } from "@/components/farmer/OrdersFulfilmentUi";

export default function SentOffersModule() {
  const t = useTranslations();
  const [offers, setOffers] = useState<OfferDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerBidsOverview();
      setOffers(res.sentOffers ?? []);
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
    return () => {
      cancelled = true;
    };
  }, [load]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return offers;
    return offers.filter(
      (o) =>
        o.cropName.toLowerCase().includes(q) ||
        o.buyerDisplayName.toLowerCase().includes(q) ||
        String(o.offerId).includes(q)
    );
  }, [offers, search]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <Link
            href="/farmer/bids"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#087C53] hover:underline"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            {t("farmer.portal.items.myBids")}
          </Link>
          <h1 className="mt-1 text-2xl font-bold text-[#103D30]">
            {t("farmer.stage7.bids.sentTitle")}
          </h1>
          <p className="mt-1 text-sm text-[#5D7067]">{t("farmer.stage7.bids.sentSubtitle")}</p>
        </div>
        <div className="flex items-center gap-2">
          <Link
            href="/farmer/requirements"
            className="inline-flex items-center gap-2 rounded-xl border border-[#D4E6DA] bg-white px-4 py-2 text-sm font-semibold text-[#103D30] hover:bg-[#F4F8F5]"
          >
            {t("farmer.portal.items.buyerRequirements")}
          </Link>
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
      </div>

      <div className="relative">
        <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#718078]" />
        <input
          type="text"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder={t("farmer.stage7.common.searchPlaceholder")}
          className="w-full rounded-xl border border-[#D4E6DA] bg-white py-2.5 pl-9 pr-3 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
        />
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading && offers.length === 0 ? (
        <div className="rounded-2xl border border-[#E3EFE7] bg-white p-8 text-center text-sm text-[#5D7067]">
          {t("farmer.stage7.common.loading")}
        </div>
      ) : filtered.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <Send className="mx-auto h-10 w-10 text-[#087C53]/60" />
          <p className="mt-3 text-sm font-medium text-[#17251F]">
            {t("farmer.stage7.bids.emptySent")}
          </p>
          <p className="mt-1 text-xs text-[#5D7067]">
            {t("farmer.stage7.bids.submitFromRequirementHint")}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {filtered.map((offer) => (
            <OfferCard
              key={offer.offerId}
              offer={offer}
              t={t}
              detailHref={`/farmer/bids/${offer.offerId}`}
            />
          ))}
        </div>
      )}
    </div>
  );
}
