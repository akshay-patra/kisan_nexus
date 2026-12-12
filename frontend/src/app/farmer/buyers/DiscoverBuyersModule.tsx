"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import {
  Building2,
  CheckCircle2,
  Handshake,
  MapPin,
  ShieldCheck,
  Store,
  Tag,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerEmptyState,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
  FarmerKpiCard,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerSearchField,
  FarmerSelect,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  connectionStatusTone,
  useStage6Labels,
} from "@/components/farmer/MarketplaceUi";
import {
  discoverBuyers,
  Stage6ApiError,
  type DiscoverBuyersResponse,
} from "@/lib/farmerStage6Api";

const BUYER_CATEGORIES = [
  "WHOLESALE",
  "RETAIL",
  "GROCERY",
  "PROCESSOR",
  "RESTAURANT_HOTEL",
  "EXPORTER",
  "INSTITUTIONAL",
  "TRADER",
  "BULK",
  "FPO_ORG",
] as const;

export default function DiscoverBuyersModule() {
  const t = useTranslations("farmer.stage6.buyers");
  const tCommon = useTranslations("farmer.stage6.common");
  const tNav = useTranslations("farmer.portal");
  const { categoryLabel, connectionStatusLabel } = useStage6Labels();

  const [data, setData] = useState<DiscoverBuyersResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [q, setQ] = useState("");
  const [buyerCategory, setBuyerCategory] = useState("");
  const [crop, setCrop] = useState("");
  const [variety, setVariety] = useState("");
  const [location, setLocation] = useState("");
  const [verifiedOnly, setVerifiedOnly] = useState(false);
  const [sort, setSort] = useState("nameAsc");
  const [page, setPage] = useState(1);

  const loadBuyers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await discoverBuyers({
        q: q.trim() || undefined,
        buyerCategory: buyerCategory || undefined,
        crop: crop.trim() || undefined,
        variety: variety.trim() || undefined,
        location: location.trim() || undefined,
        verifiedOnly: verifiedOnly || undefined,
        sort,
        page,
        size: 12,
      });
      setData(res);
    } catch (err) {
      setError(err instanceof Stage6ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [q, buyerCategory, crop, variety, location, verifiedOnly, sort, page, tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadBuyers();
    });
    return () => {
      cancelled = true;
    };
  }, [loadBuyers]);

  const clearFilters = () => {
    setQ("");
    setBuyerCategory("");
    setCrop("");
    setVariety("");
    setLocation("");
    setVerifiedOnly(false);
    setSort("nameAsc");
    setPage(1);
  };

  return (
    <div className="mx-auto max-w-7xl space-y-6">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer" },
          { label: t("title") },
        ]}
        actions={
          <div className="flex flex-wrap gap-2">
            <FarmerButton variant="secondary" href="/farmer/requirements">
              {tNav("items.buyerRequirements")}
            </FarmerButton>
            <FarmerButton href="/farmer/matches">
              {tNav("items.smartMatching")}
            </FarmerButton>
          </div>
        }
      />

      <FarmerFeedbackBanner tone="info" message={t("privacyNote")} />

      {data && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <FarmerKpiCard label={t("kpis.total")} value={data.summary.totalBuyers} icon={Store} />
          <FarmerKpiCard
            label={t("kpis.verified")}
            value={data.summary.verifiedBuyers}
            icon={ShieldCheck}
          />
          <FarmerKpiCard
            label={t("kpis.connected")}
            value={data.summary.connectedBuyers}
            icon={Handshake}
          />
          <FarmerKpiCard
            label={t("kpis.categories")}
            value={data.summary.categoriesAvailable.length}
            icon={Building2}
          />
        </div>
      )}

      {/* Search & Filters */}
      <FarmerInfoCard className="p-4 sm:p-5">
        <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-4">
          <div className="lg:col-span-2">
            <FarmerSearchField
              value={q}
              onChange={(val) => {
                setQ(val);
                setPage(1);
              }}
              placeholder={t("searchPlaceholder")}
              ariaLabel={t("searchPlaceholder")}
            />
          </div>
          <FarmerSelect
            label={t("filters.category")}
            value={buyerCategory}
            onChange={(e) => {
              setBuyerCategory(e.target.value);
              setPage(1);
            }}
          >
            <option value="">{tCommon("all")}</option>
            {BUYER_CATEGORIES.map((c) => (
              <option key={c} value={c}>
                {categoryLabel(c)}
              </option>
            ))}
          </FarmerSelect>
          <FarmerSelect
            label={t("filters.sortBy")}
            value={sort}
            onChange={(e) => {
              setSort(e.target.value);
              setPage(1);
            }}
          >
            <option value="nameAsc">{t("filters.nameAsc")}</option>
            <option value="requirementsDesc">{t("filters.requirementsDesc")}</option>
            <option value="verifiedFirst">{t("filters.verifiedFirst")}</option>
          </FarmerSelect>
        </div>

        <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <FarmerInput
            label={t("filters.crop")}
            value={crop}
            onChange={(e) => {
              setCrop(e.target.value);
              setPage(1);
            }}
            placeholder="Onion / Wheat / Tomato"
          />
          <FarmerInput
            label={t("filters.variety")}
            value={variety}
            onChange={(e) => {
              setVariety(e.target.value);
              setPage(1);
            }}
            placeholder="Nashik Red / Lokwan"
          />
          <FarmerInput
            label={t("filters.location")}
            value={location}
            onChange={(e) => {
              setLocation(e.target.value);
              setPage(1);
            }}
            placeholder="Nashik / Pune"
          />
          <div className="flex items-end justify-between gap-2 pb-1">
            <label className="inline-flex cursor-pointer items-center gap-2 text-xs font-medium text-[#1E2933]">
              <input
                type="checkbox"
                checked={verifiedOnly}
                onChange={(e) => {
                  setVerifiedOnly(e.target.checked);
                  setPage(1);
                }}
                className="h-4 w-4 rounded border-[#E5EAE5] text-[#168653] focus:ring-[#168653]"
              />
              {t("filters.verifiedOnly")}
            </label>
            <FarmerButton variant="ghost" size="sm" onClick={clearFilters}>
              {tCommon("clearFilters")}
            </FarmerButton>
          </div>
        </div>
      </FarmerInfoCard>

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadBuyers()}
        />
      ) : !data || data.buyers.length === 0 ? (
        <FarmerEmptyState
          icon={Store}
          title={t("emptyTitle")}
          subtitle={t("emptySubtitle")}
          action={
            <FarmerButton variant="secondary" onClick={clearFilters}>
              {tCommon("clearFilters")}
            </FarmerButton>
          }
        />
      ) : (
        <>
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {data.buyers.map((buyer) => (
              <div
                key={buyer.buyerId}
                className="flex flex-col justify-between rounded-2xl border border-[#E5EAE5] bg-white p-5 shadow-[0_2px_10px_-4px_rgba(23,75,53,0.06)] transition-all hover:border-[#168653]/35"
              >
                <div className="space-y-3">
                  <div className="flex items-start justify-between gap-3">
                    <div className="min-w-0">
                      <Link
                        href={`/farmer/buyers/${buyer.buyerId}`}
                        className="text-base font-bold text-[#1E2933] hover:text-[#168653]"
                      >
                        {buyer.displayName}
                      </Link>
                      <p className="mt-0.5 text-xs font-medium text-[#64748B]">
                        {categoryLabel(buyer.buyerCategory)}
                      </p>
                    </div>
                    <FarmerStatusBadge
                      tone={buyer.verificationStatus === "VERIFIED" ? "success" : "neutral"}
                    >
                      <CheckCircle2 className="h-3.5 w-3.5" />
                      {buyer.verificationStatus}
                    </FarmerStatusBadge>
                  </div>

                  <div className="flex items-center gap-1.5 text-xs text-[#64748B]">
                    <MapPin className="h-3.5 w-3.5 shrink-0 text-[#168653]" />
                    <span>{buyer.registeredLocation || tCommon("notProvided")}</span>
                  </div>

                  {buyer.businessDescription && (
                    <p className="line-clamp-2 text-xs leading-relaxed text-[#64748B]">
                      {buyer.businessDescription}
                    </p>
                  )}

                  {buyer.requiredCrops.length > 0 && (
                    <div className="flex flex-wrap gap-1.5">
                      {buyer.requiredCrops.slice(0, 5).map((cropName) => (
                        <span
                          key={cropName}
                          className="inline-flex items-center gap-1 rounded-full bg-[#EAF7EF] px-2.5 py-0.5 text-[11px] font-semibold text-[#174B35]"
                        >
                          <Tag className="h-3 w-3" />
                          {cropName}
                        </span>
                      ))}
                    </div>
                  )}
                </div>

                <div className="mt-4 flex items-center justify-between gap-2 border-t border-[#E5EAE5] pt-3.5">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <FarmerStatusBadge tone="info">
                      {t("activeRequirements", { count: buyer.activeRequirementsCount })}
                    </FarmerStatusBadge>
                    {buyer.connectionStatus !== "NONE" && (
                      <FarmerStatusBadge tone={connectionStatusTone(buyer.connectionStatus)}>
                        {connectionStatusLabel(buyer.connectionStatus)}
                      </FarmerStatusBadge>
                    )}
                  </div>
                  <FarmerButton
                    variant="secondary"
                    size="sm"
                    href={`/farmer/buyers/${buyer.buyerId}`}
                  >
                    {tCommon("viewProfile")}
                  </FarmerButton>
                </div>
              </div>
            ))}
          </div>

          {data.totalPages > 1 && (
            <div className="flex items-center justify-between rounded-2xl border border-[#E5EAE5] bg-white px-4 py-3 text-xs">
              <span className="font-medium text-[#64748B]">
                {data.page} / {data.totalPages} ({data.totalCount})
              </span>
              <div className="flex gap-2">
                <FarmerButton
                  variant="secondary"
                  size="sm"
                  disabled={data.page <= 1}
                  onClick={() => setPage((p) => Math.max(1, p - 1))}
                >
                  {tCommon("previous")}
                </FarmerButton>
                <FarmerButton
                  variant="secondary"
                  size="sm"
                  disabled={data.page >= data.totalPages}
                  onClick={() => setPage((p) => Math.min(data.totalPages, p + 1))}
                >
                  {tCommon("next")}
                </FarmerButton>
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
