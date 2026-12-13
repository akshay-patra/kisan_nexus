"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import {
  CheckCircle2,
  MapPin,
  RefreshCw,
  Sparkles,
  Sprout,
  TrendingUp,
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
  FarmerSelect,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  MatchScoreBadge,
  matchTierTone,
  useStage6Labels,
} from "@/components/farmer/MarketplaceUi";
import {
  fetchSmartMatchesDashboard,
  Stage6ApiError,
  type SmartMatchingDashboardResponse,
} from "@/lib/farmerStage6Api";

export default function FarmerMatches() {
  const t = useTranslations("farmer.stage6.matches");
  const tCommon = useTranslations("farmer.stage6.common");
  const tReq = useTranslations("farmer.stage6.requirements");
  const tNav = useTranslations("farmer.portal");
  const { categoryLabel, factorNameLabel, tierLabel } = useStage6Labels();

  const [data, setData] = useState<SmartMatchingDashboardResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [crop, setCrop] = useState("");
  const [location, setLocation] = useState("");
  const [tier, setTier] = useState("ALL");
  const [minQty, setMinQty] = useState("");

  const loadMatches = useCallback(
    async (forceRefresh = true) => {
      if (forceRefresh) setRefreshing(true);
      else setLoading(true);
      setError(null);
      try {
        const res = await fetchSmartMatchesDashboard({
          crop: crop.trim() || undefined,
          location: location.trim() || undefined,
          tier: tier === "ALL" ? undefined : tier,
          minQty: minQty.trim() ? Number(minQty) : undefined,
          refresh: forceRefresh,
        });
        setData(res);
      } catch (err) {
        setError(err instanceof Stage6ApiError ? err.message : tCommon("retry"));
      } finally {
        setLoading(false);
        setRefreshing(false);
      }
    },
    [crop, location, tier, minQty, tCommon]
  );

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadMatches(true);
    });

  return () => {
      cancelled = true;
    };
  }, [loadMatches]);

  const clearFilters = () => {
    setCrop("");
    setLocation("");
    setTier("ALL");
    setMinQty("");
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
            <FarmerButton
              variant="secondary"
              disabled={refreshing}
              onClick={() => void loadMatches(true)}
            >
              <RefreshCw className={`h-4 w-4 ${refreshing ? "animate-spin" : ""}`} />
              {t("refreshButton")}
            </FarmerButton>
            <FarmerButton href="/farmer/requirements">
              {tNav("items.buyerRequirements")}
            </FarmerButton>
          </div>
        }
      />

      {data && (
        <>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("kpis.opportunities")}
              value={data.summary.totalOpportunities}
              icon={Sparkles}
            />
            <FarmerKpiCard
              label={t("kpis.strong")}
              value={data.summary.strongMatches}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={t("kpis.good")}
              value={data.summary.goodMatches}
              icon={TrendingUp}
            />
            <FarmerKpiCard
              label={t("kpis.partial")}
              value={data.summary.partialMatches}
              icon={Sprout}
            />
          </div>

          {/* Transparent Configurable Matching Weights */}
          <div className="rounded-2xl bg-[#12372A] p-5 text-white">
            <p className="text-sm font-semibold">{t("weightsHeading")}</p>
            <div className="mt-3 grid grid-cols-2 gap-2.5 sm:grid-cols-4 lg:grid-cols-7">
              {Object.entries(data.weights).map(([factorKey, weightVal]) => (
                <div key={factorKey} className="rounded-xl bg-white/10 p-3">
                  <p className="text-lg font-bold text-emerald-300">{weightVal}%</p>
                  <p className="mt-0.5 text-xs text-slate-200">{factorNameLabel(factorKey)}</p>
                </div>
              ))}
            </div>
          </div>
        </>
      )}

      {/* Filters */}
      <FarmerInfoCard className="p-4 sm:p-5">
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <FarmerInput
            label={t("filters.crop")}
            value={crop}
            onChange={(e) => setCrop(e.target.value)}
            placeholder="Onion / Wheat"
          />
          <FarmerInput
            label={t("filters.location")}
            value={location}
            onChange={(e) => setLocation(e.target.value)}
            placeholder="Nashik / Pune"
          />
          <FarmerSelect
            label={t("filters.tier")}
            value={tier}
            onChange={(e) => setTier(e.target.value)}
          >
            <option value="ALL">{tCommon("all")}</option>
            <option value="STRONG_MATCH">{tierLabel("STRONG_MATCH")}</option>
            <option value="GOOD_MATCH">{tierLabel("GOOD_MATCH")}</option>
            <option value="PARTIAL_MATCH">{tierLabel("PARTIAL_MATCH")}</option>
            <option value="NOT_SUITABLE">{tierLabel("NOT_SUITABLE")}</option>
          </FarmerSelect>
          <FarmerInput
            label={t("filters.minQty")}
            type="number"
            min="0"
            value={minQty}
            onChange={(e) => setMinQty(e.target.value)}
          />
        </div>
      </FarmerInfoCard>

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadMatches(true)}
        />
      ) : !data || data.matches.length === 0 ? (
        <FarmerEmptyState
          icon={Sparkles}
          title={t("emptyTitle")}
          subtitle={t("emptySubtitle")}
          action={
            <div className="flex flex-wrap justify-center gap-2">
              <FarmerButton variant="secondary" onClick={clearFilters}>
                {tCommon("clearFilters")}
              </FarmerButton>
              <FarmerButton href="/farmer/supply/add">{tNav("items.addSupply")}</FarmerButton>
            </div>
          }
        />
      ) : (
        <div className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            {data.matches.map((match) => (
              <div
                key={match.matchId}
                className="flex flex-col justify-between rounded-2xl border border-[#E5EAE5] bg-white p-5 shadow-[0_2px_10px_-4px_rgba(23,75,53,0.06)] transition-all hover:border-[#168653]/35"
              >
                <div className="space-y-3">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <Link
                        href={`/farmer/matches/${match.matchId}`}
                        className="text-base font-bold text-[#1E2933] hover:text-[#168653]"
                      >
                        {match.cropName}
                        {match.supplyVariety ? ` (${match.supplyVariety})` : ""}
                      </Link>
                      <p className="mt-0.5 text-xs text-[#64748B]">
                        <Link
                          href={`/farmer/buyers/${match.buyerId}`}
                          className="font-semibold text-[#174B35] hover:underline"
                        >
                          {match.buyerDisplayName}
                        </Link>{" "}
                        · {categoryLabel(match.buyerCategory)}
                      </p>
                    </div>
                    <div className="flex flex-col items-end gap-1">
                      <MatchScoreBadge score={match.score} tier={match.matchTier} />
                      <FarmerStatusBadge
                        tone={
                          match.matchStatus === "EXPIRED" || match.matchStatus === "REJECTED"
                            ? "danger"
                            : match.matchStatus === "CONVERTED" || match.matchStatus === "ACCEPTED"
                              ? "success"
                              : "neutral"
                        }
                      >
                        {match.matchStatus}
                      </FarmerStatusBadge>
                    </div>
                  </div>

                  <div className="grid grid-cols-2 gap-2 rounded-xl bg-[#F6F8F5] p-3 text-xs">
                    <div>
                      <p className="text-[#64748B]">Supply #{match.supplyListingId}</p>
                      <p className="font-semibold text-[#1E2933]">
                        {match.supplyRemainingQuantity} {match.supplyUnit} · ₹
                        {Number(match.supplyPricePerUnit).toLocaleString("en-IN")}/
                        {match.supplyUnit}
                      </p>
                    </div>
                    <div>
                      <p className="text-[#64748B]">Requirement #{match.requirementId}</p>
                      <p className="font-semibold text-[#174B35]">
                        {match.requirementQuantity} {match.requirementUnit} ·{" "}
                        {match.requirementPricePerUnit !== null
                          ? `₹${Number(match.requirementPricePerUnit).toLocaleString("en-IN")}/${match.requirementUnit}`
                          : tReq("targetPriceMissing")}
                      </p>
                    </div>
                  </div>

                  <p className="text-xs text-[#1E2933]">{match.explanationSummary}</p>

                  <div className="flex items-center gap-1.5 text-xs text-[#64748B]">
                    <MapPin className="h-3.5 w-3.5 text-[#168653]" />
                    <span>
                      {match.requirementDeliveryLocation || tCommon("notProvided")} · Due{" "}
                      {match.requirementRequiredBy}
                    </span>
                  </div>
                </div>

                <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-[#E5EAE5] pt-3.5">
                  <span className="text-[11px] font-medium text-[#64748B]">
                    {match.existingInquiryId
                      ? `${tNav("items.buyerInquiries")} #${match.existingInquiryId}`
                      : match.recommendedNextActions[0] ?? ""}
                  </span>
                  <FarmerButton
                    variant="secondary"
                    size="sm"
                    href={`/farmer/matches/${match.matchId}`}
                  >
                    {tCommon("viewMatch")}
                  </FarmerButton>
                </div>
              </div>
            ))}
          </div>

          {data.recentActivity.length > 0 && (
            <FarmerInfoCard title={t("recentActivity")}>
              <ul className="divide-y divide-[#E5EAE5] text-xs">
                {data.recentActivity.map((act) => (
                  <li
                    key={act.matchId}
                    className="flex flex-wrap items-center justify-between gap-2 py-2.5"
                  >
                    <div className="flex items-center gap-2">
                      <FarmerStatusBadge tone={matchTierTone(act.matchTier)}>
                        {tierLabel(act.matchTier)} · {Math.round(Number(act.score))}%
                      </FarmerStatusBadge>
                      <Link
                        href={`/farmer/matches/${act.matchId}`}
                        className="font-semibold text-[#1E2933] hover:text-[#168653]"
                      >
                        {act.cropName} → {act.buyerDisplayName}
                      </Link>
                    </div>
                    <span className="text-[#64748B]">
                      {new Date(act.timestamp).toLocaleString("en-IN", {
                        day: "2-digit",
                        month: "short",
                        hour: "2-digit",
                        minute: "2-digit",
                      })}
                    </span>
                  </li>
                ))}
              </ul>
            </FarmerInfoCard>
          )}
        </div>
      )}
    </div>
  );
}
