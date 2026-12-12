"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import {
  CalendarClock,
  FileCheck2,
  MapPin,
  Package,
  Scale,
  Sprout,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerEmptyState,
  FarmerErrorState,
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
  MatchScoreBadge,
  useStage6Labels,
} from "@/components/farmer/MarketplaceUi";
import {
  exploreBuyerRequirements,
  Stage6ApiError,
  type ExploreRequirementsResponse,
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

export default function ExploreRequirementsModule() {
  const t = useTranslations("farmer.stage6.requirements");
  const tCommon = useTranslations("farmer.stage6.common");
  const tNav = useTranslations("farmer.portal");
  const { categoryLabel } = useStage6Labels();

  const [data, setData] = useState<ExploreRequirementsResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [q, setQ] = useState("");
  const [cropCategory, setCropCategory] = useState("");
  const [variety, setVariety] = useState("");
  const [buyerCategory, setBuyerCategory] = useState("");
  const [location, setLocation] = useState("");
  const [status, setStatus] = useState("");
  const [minQty, setMinQty] = useState("");
  const [requiredBefore, setRequiredBefore] = useState("");
  const [sort, setSort] = useState("requiredByAsc");
  const [page, setPage] = useState(1);

  const loadRequirements = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await exploreBuyerRequirements({
        q: q.trim() || undefined,
        cropCategory: cropCategory.trim() || undefined,
        variety: variety.trim() || undefined,
        buyerCategory: buyerCategory || undefined,
        location: location.trim() || undefined,
        status: status || undefined,
        minQty: minQty.trim() ? Number(minQty) : undefined,
        requiredBefore: requiredBefore || undefined,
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
  }, [
    q,
    cropCategory,
    variety,
    buyerCategory,
    location,
    status,
    minQty,
    requiredBefore,
    sort,
    page,
    tCommon,
  ]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadRequirements();
    });
    return () => {
      cancelled = true;
    };
  }, [loadRequirements]);

  const clearFilters = () => {
    setQ("");
    setCropCategory("");
    setVariety("");
    setBuyerCategory("");
    setLocation("");
    setStatus("");
    setMinQty("");
    setRequiredBefore("");
    setSort("requiredByAsc");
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
            <FarmerButton variant="secondary" href="/farmer/buyers">
              {tNav("items.discoverBuyers")}
            </FarmerButton>
            <FarmerButton href="/farmer/matches">
              {tNav("items.smartMatching")}
            </FarmerButton>
          </div>
        }
      />

      {data && (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <FarmerKpiCard
            label={t("kpis.open")}
            value={data.summary.openRequirements}
            icon={FileCheck2}
          />
          <FarmerKpiCard
            label={t("kpis.matchingCrops")}
            value={data.summary.matchingFarmerCropsCount}
            icon={Sprout}
          />
          <FarmerKpiCard
            label={t("kpis.totalDemand")}
            value={Number(data.summary.totalOpenDemandKg).toLocaleString("en-IN")}
            icon={Scale}
          />
          <FarmerKpiCard
            label={t("kpis.upcoming")}
            value={data.summary.upcomingDeliveryWithin7Days}
            icon={CalendarClock}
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
            label={t("filters.buyerCategory")}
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
            <option value="requiredByAsc">{t("filters.requiredByAsc")}</option>
            <option value="qtyDesc">{t("filters.qtyDesc")}</option>
            <option value="priceDesc">{t("filters.priceDesc")}</option>
          </FarmerSelect>
        </div>

        <div className="mt-3 grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <FarmerInput
            label={t("filters.cropCategory")}
            value={cropCategory}
            onChange={(e) => {
              setCropCategory(e.target.value);
              setPage(1);
            }}
            placeholder="Vegetables / Grains"
          />
          <FarmerInput
            label={t("filters.variety")}
            value={variety}
            onChange={(e) => {
              setVariety(e.target.value);
              setPage(1);
            }}
            placeholder="Lokwan / Nashik Red"
          />
          <FarmerInput
            label={t("filters.location")}
            value={location}
            onChange={(e) => {
              setLocation(e.target.value);
              setPage(1);
            }}
            placeholder="Pune / Nashik"
          />
          <FarmerInput
            label={t("filters.minQty")}
            type="number"
            min="0"
            value={minQty}
            onChange={(e) => {
              setMinQty(e.target.value);
              setPage(1);
            }}
          />
          <FarmerInput
            label={t("filters.requiredBefore")}
            type="date"
            value={requiredBefore}
            onChange={(e) => {
              setRequiredBefore(e.target.value);
              setPage(1);
            }}
          />
        </div>

        <div className="mt-3 flex flex-wrap items-end justify-between gap-3">
          <div className="w-full sm:w-56">
            <FarmerSelect
              label={t("filters.status")}
              value={status}
              onChange={(e) => {
                setStatus(e.target.value);
                setPage(1);
              }}
            >
              <option value="">{tCommon("all")}</option>
              <option value="OPEN">OPEN</option>
              <option value="PARTIALLY_FULFILLED">PARTIALLY_FULFILLED</option>
              <option value="EXPIRED">EXPIRED</option>
            </FarmerSelect>
          </div>
          <FarmerButton variant="ghost" size="sm" onClick={clearFilters}>
            {tCommon("clearFilters")}
          </FarmerButton>
        </div>
      </FarmerInfoCard>

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadRequirements()}
        />
      ) : !data || data.requirements.length === 0 ? (
        <FarmerEmptyState
          icon={FileCheck2}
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
            {data.requirements.map((req) => (
              <div
                key={req.requirementId}
                className="flex flex-col justify-between rounded-2xl border border-[#E5EAE5] bg-white p-5 shadow-[0_2px_10px_-4px_rgba(23,75,53,0.06)] transition-all hover:border-[#168653]/35"
              >
                <div className="space-y-3">
                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <Link
                        href={`/farmer/requirements/${req.requirementId}`}
                        className="text-base font-bold text-[#1E2933] hover:text-[#168653]"
                      >
                        {req.cropName}
                        {req.varietyPreference ? ` (${req.varietyPreference})` : ""}
                      </Link>
                      <p className="mt-0.5 text-xs text-[#64748B]">
                        <Link
                          href={`/farmer/buyers/${req.buyerId}`}
                          className="font-medium text-[#174B35] hover:underline"
                        >
                          {req.buyerDisplayName}
                        </Link>{" "}
                        · {categoryLabel(req.buyerCategory)}
                      </p>
                    </div>
                    <FarmerStatusBadge tone={req.expired ? "danger" : "success"}>
                      {req.effectiveStatus}
                    </FarmerStatusBadge>
                  </div>

                  <div className="grid grid-cols-2 gap-2 rounded-xl bg-[#F6F8F5] p-3 text-xs">
                    <div>
                      <p className="text-[#64748B]">{t("detail.quantity")}</p>
                      <p className="font-bold text-[#1E2933]">
                        {req.requestedQuantity} {req.unit}
                      </p>
                    </div>
                    <div>
                      <p className="text-[#64748B]">{t("detail.targetPrice")}</p>
                      <p className="font-bold text-[#174B35]">
                        {req.targetPricePerUnit !== null
                          ? `₹${Number(req.targetPricePerUnit).toLocaleString("en-IN")} / ${req.unit}`
                          : t("targetPriceMissing")}
                      </p>
                    </div>
                  </div>

                  <div className="space-y-1 text-xs text-[#64748B]">
                    <p className="flex items-center gap-1.5">
                      <MapPin className="h-3.5 w-3.5 text-[#168653]" />
                      {req.deliveryLocation || tCommon("notProvided")}
                    </p>
                    <p className="flex items-center gap-1.5">
                      <Package className="h-3.5 w-3.5 text-[#168653]" />
                      Grade {req.minQuality}
                      {req.maxQuality ? ` – ${req.maxQuality}` : ""} · Due {req.requiredBy}
                    </p>
                  </div>
                </div>

                <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[#E5EAE5] pt-3.5">
                  <MatchScoreBadge
                    score={req.farmerBestMatchScore}
                    tier={req.farmerBestMatchTier}
                  />
                  <FarmerButton
                    variant="secondary"
                    size="sm"
                    href={`/farmer/requirements/${req.requirementId}`}
                  >
                    {tCommon("viewRequirement")}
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
