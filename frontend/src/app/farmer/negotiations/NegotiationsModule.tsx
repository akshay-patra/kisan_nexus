"use client";

import React, { useCallback, useEffect, useState } from "react";
import { Handshake, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { getFarmerBidsOverview, type OfferDto } from "@/lib/farmerStage7Api";
import { OfferCard } from "@/components/farmer/OrdersFulfilmentUi";

export default function NegotiationsModule() {
  const t = useTranslations();
  const [items, setItems] = useState<OfferDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerBidsOverview();
      setItems(res.activeNegotiations ?? []);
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

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#103D30]">
            {t("farmer.stage7.negotiations.title")}
          </h1>
          <p className="mt-1 text-sm text-[#5D7067]">
            {t("farmer.stage7.negotiations.subtitle")}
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

      {loading && items.length === 0 ? (
        <div className="rounded-2xl border border-[#E3EFE7] bg-white p-8 text-center text-sm text-[#5D7067]">
          {t("farmer.stage7.common.loading")}
        </div>
      ) : items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <Handshake className="mx-auto h-10 w-10 text-[#087C53]/60" />
          <h2 className="mt-3 text-base font-bold text-[#17251F]">
            {t("farmer.stage7.negotiations.emptyTitle")}
          </h2>
          <p className="mt-1 text-xs text-[#5D7067]">
            {t("farmer.stage7.negotiations.emptySubtitle")}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {items.map((offer) => (
            <OfferCard
              key={offer.offerId}
              offer={offer}
              t={t}
              detailHref={`/farmer/negotiations/${offer.offerId}`}
            />
          ))}
        </div>
      )}
    </div>
  );
}
