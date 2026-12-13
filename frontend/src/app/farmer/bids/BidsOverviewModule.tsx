"use client";

import React, { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import {
  CheckCircle2,
  Clock,
  Gavel,
  Handshake,
  RefreshCw,
  Search,
  Send,
  XCircle,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  getFarmerBidsOverview,
  type BidsOverviewResponse,
  type OfferStatus,
} from "@/lib/farmerStage7Api";
import {
  OfferCard,
  Stage7KpiCard,
  formatDateTime,
  getOfferEventLabel,
} from "@/components/farmer/OrdersFulfilmentUi";

const PAGE_SIZE = 6;

export default function BidsOverviewModule() {
  const t = useTranslations();
  const [data, setData] = useState<BidsOverviewResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState<OfferStatus | "ALL">("ALL");
  const [page, setPage] = useState(1);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerBidsOverview();
      setData(res);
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
    const list = data?.receivedOffers ?? [];
    const q = search.trim().toLowerCase();
    return list.filter((o) => {
      if (statusFilter !== "ALL" && o.status !== statusFilter) return false;
      if (!q) return true;
      return (
        o.cropName.toLowerCase().includes(q) ||
        o.buyerDisplayName.toLowerCase().includes(q) ||
        String(o.offerId).includes(q)
      );
    });
  }, [data, search, statusFilter]);

  const totalPages = Math.max(1, Math.ceil(filtered.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const pageItems = filtered.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE);

  // Commented by agent, reason: Use canonical Tailwind v4 spacing class min-w-55 instead of min-w-[220px]
  // <div className="relative min-w-[220px] flex-1">
  // End commented by agent
  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#103D30]">{t("farmer.stage7.bids.title")}</h1>
          <p className="mt-1 text-sm text-[#5D7067]">{t("farmer.stage7.bids.subtitle")}</p>
        </div>
        <div className="flex flex-wrap items-center gap-2.5">
          <Link
            href="/farmer/bids/sent"
            className="inline-flex items-center gap-2 rounded-xl border border-[#D4E6DA] bg-white px-4 py-2 text-sm font-semibold text-[#103D30] hover:bg-[#F4F8F5]"
          >
            <Send className="h-4 w-4 text-[#087C53]" />
            {t("farmer.portal.items.sentOffers")}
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

      {data && (
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 lg:grid-cols-6">
          <Stage7KpiCard
            label={t("farmer.stage7.bids.kpiTotalReceived")}
            value={data.summary.totalReceivedOffers}
            icon={<Gavel className="h-4 w-4" />}
          />
          <Stage7KpiCard
            label={t("farmer.stage7.bids.kpiPending")}
            value={data.summary.pendingOffers}
            icon={<Clock className="h-4 w-4" />}
            tone="amber"
          />
          <Stage7KpiCard
            label={t("farmer.stage7.bids.kpiNegotiating")}
            value={data.summary.activeNegotiations}
            icon={<Handshake className="h-4 w-4" />}
          />
          <Stage7KpiCard
            label={t("farmer.stage7.bids.kpiAccepted")}
            value={data.summary.acceptedOffers}
            icon={<CheckCircle2 className="h-4 w-4" />}
            tone="green"
          />
          <Stage7KpiCard
            label={t("farmer.stage7.bids.kpiSent")}
            value={data.summary.sentOffers}
            icon={<Send className="h-4 w-4" />}
          />
          <Stage7KpiCard
            label={t("farmer.stage7.bids.kpiExpiredRejected")}
            value={data.summary.rejectedOffers + data.summary.expiredOffers}
            icon={<XCircle className="h-4 w-4" />}
          />
        </div>
      )}

      <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-[#E3EFE7] bg-white p-4">
        <div className="relative min-w-55 flex-1">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#718078]" />
          <input
            type="text"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(1);
            }}
            placeholder={t("farmer.stage7.common.searchPlaceholder")}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] py-2 pl-9 pr-3 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
          />
        </div>
        <select
          value={statusFilter}
          onChange={(e) => {
            setStatusFilter(e.target.value as OfferStatus | "ALL");
            setPage(1);
          }}
          className="rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
        >
          <option value="ALL">{t("farmer.stage7.common.allStatuses")}</option>
          <option value="PENDING">{t("farmer.stage7.offerStatus.PENDING")}</option>
          <option value="COUNTERED">{t("farmer.stage7.offerStatus.COUNTERED")}</option>
          <option value="ACCEPTED">{t("farmer.stage7.offerStatus.ACCEPTED")}</option>
          <option value="CONVERTED_TO_ORDER">{t("farmer.stage7.offerStatus.CONVERTED_TO_ORDER")}</option>
          <option value="REJECTED">{t("farmer.stage7.offerStatus.REJECTED")}</option>
          <option value="EXPIRED">{t("farmer.stage7.offerStatus.EXPIRED")}</option>
        </select>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading && !data ? (
        <div className="rounded-2xl border border-[#E3EFE7] bg-white p-8 text-center text-sm text-[#5D7067]">
          {t("farmer.stage7.common.loading")}
        </div>
      ) : pageItems.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <Gavel className="mx-auto h-10 w-10 text-[#087C53]/60" />
          <p className="mt-3 text-sm font-medium text-[#17251F]">
            {t("farmer.stage7.bids.emptyReceived")}
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {pageItems.map((offer) => (
            <OfferCard
              key={offer.offerId}
              offer={offer}
              t={t}
              detailHref={`/farmer/bids/${offer.offerId}`}
            />
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <div className="flex items-center justify-between rounded-2xl border border-[#E3EFE7] bg-white px-4 py-3 text-sm">
          <button
            type="button"
            disabled={safePage <= 1}
            onClick={() => setPage((p) => Math.max(1, p - 1))}
            className="rounded-xl border border-[#D4E6DA] px-3 py-1.5 font-medium text-[#103D30] disabled:opacity-40"
          >
            {t("farmer.stage7.common.previous")}
          </button>
          <span className="text-[#5D7067]">
            {t("farmer.stage7.common.pageOf", { page: safePage, total: totalPages })}
          </span>
          <button
            type="button"
            disabled={safePage >= totalPages}
            onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
            className="rounded-xl border border-[#D4E6DA] px-3 py-1.5 font-medium text-[#103D30] disabled:opacity-40"
          >
            {t("farmer.stage7.common.next")}
          </button>
        </div>
      )}

      {data && data.recentActivity.length > 0 && (
        <div className="rounded-2xl border border-[#E3EFE7] bg-white p-5">
          <h2 className="text-base font-bold text-[#103D30]">
            {t("farmer.stage7.bids.recentActivity")}
          </h2>
          <ul className="mt-3 divide-y divide-[#EDF4EF]">
            {data.recentActivity.slice(0, 6).map((ev) => (
              <li key={ev.id} className="flex flex-wrap items-center justify-between gap-2 py-2.5 text-sm">
                <div>
                  <span className="font-semibold text-[#17251F]">
                    {getOfferEventLabel(t, ev.eventType)}
                  </span>{" "}
                  <span className="text-[#5D7067]">— {ev.actorName}</span>
                  {ev.message && <p className="text-xs text-[#5D7067]">{ev.message}</p>}
                </div>
                <span className="text-xs text-[#718078]">{formatDateTime(ev.createdAt)}</span>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}
