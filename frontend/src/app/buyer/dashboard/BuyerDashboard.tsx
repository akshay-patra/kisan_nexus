"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import {
  Activity,
  BarChart3,
  Calendar,
  CheckCircle2,
  ClipboardList,
  CreditCard,
  Gavel,
  MapPin,
  Package,
  Plus,
  RefreshCw,
  Scale,
  ShieldCheck,
  ShoppingBag,
  Sparkles,
  Truck,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { useAuth } from "@/lib/auth/AuthContext";
import { formatShortDate } from "@/lib/farmerPortalApi";
import { formatInr } from "@/components/farmer/FinanceUi";
import {
  fetchBuyerDashboardOverview,
  type BuyerDashboardOverviewResponse,
  type SpendRangeOption,
} from "@/lib/buyerPortalApi";
import { DEMO_MVP_MODE } from "@/lib/mvpVisibility";
import {
  BuyerButton,
  BuyerDataTable,
  BuyerEmptyState,
  BuyerErrorState,
  BuyerFilterBar,
  BuyerKpiCard,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";
import {
  BuyerCropBenchmarkChart,
  BuyerMonthlySpendChart,
  BuyerSupplyThumbnail,
} from "@/components/buyer/BuyerCharts";

const ACTIVITY_PAGE_SIZE = 5;

export default function BuyerDashboard() {
  const { user } = useAuth();
  const { locale, formatDate, translateProduce, translateQuality } = useI18n();
  const tStage2 = useTranslations("buyer.dashboard.stage2");
  const tStage3 = useTranslations("buyer.dashboard.stage3");
  const tDash = useTranslations("buyer.dashboard");
  const tStats = useTranslations("buyer.dashboard.stats");
  const tCommon = useTranslations("common");

  const [overview, setOverview] = useState<BuyerDashboardOverviewResponse | null>(null);
  const [spendRange, setSpendRange] = useState<SpendRangeOption>("6M");
  const [reqSearch, setReqSearch] = useState("");
  const [activityPage, setActivityPage] = useState(1);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadOverview = useCallback(async (range: SpendRangeOption) => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchBuyerDashboardOverview(range);
      setOverview(data);
      setActivityPage(1);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load buyer dashboard");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await loadOverview(spendRange);
    });
    return () => {
      cancelled = true;
    };
  }, [loadOverview, spendRange]);

  const buyerName =
    overview?.buyerContext.organizationName ||
    overview?.buyerContext.buyerName ||
    user?.fullName ||
    tCommon("roles.buyer");

  const todayDisplay = useMemo(
    () => formatShortDate(new Date().toISOString(), locale),
    [locale]
  );

  const filteredRequirements = useMemo(() => {
    const q = reqSearch.trim().toLowerCase();
    const list = overview?.requirementsOverview ?? [];
    if (!q) return list;
    return list.filter(
      (r) =>
        r.cropName.toLowerCase().includes(q) ||
        translateProduce(r.cropName).toLowerCase().includes(q) ||
        (r.deliveryLocation ?? "").toLowerCase().includes(q)
    );
  }, [overview?.requirementsOverview, reqSearch, translateProduce]);

  const allActivity = useMemo(
    () => overview?.recentActivity ?? [],
    [overview?.recentActivity]
  );
  const totalActivityPages = Math.max(1, Math.ceil(allActivity.length / ACTIVITY_PAGE_SIZE));
  const pagedActivity = useMemo(() => {
    const start = (activityPage - 1) * ACTIVITY_PAGE_SIZE;
    return allActivity.slice(start, start + ACTIVITY_PAGE_SIZE);
  }, [allActivity, activityPage]);

  const kpis = overview?.kpis;
  const pipeline = overview?.pipeline;
  const fin = overview?.financialSummary;
  const market = overview?.marketIntelligence;

  const pipelineSteps = [
    {
      id: "req",
      label: tStage3("reqCreated"),
      count: pipeline?.requirementsCreated ?? 0,
      href: "/buyer/requirements",
    },
    {
      id: "offers",
      label: tStage3("offersReceived"),
      count: pipeline?.supplierOffersReceived ?? 0,
      href: "#buyer-offers-section",
    },
    {
      id: "neg",
      label: tStage3("negotiationsActive"),
      count: pipeline?.negotiationsActive ?? 0,
      href: "#buyer-offers-section",
    },
    {
      id: "orders",
      label: tStage3("ordersConfirmed"),
      count: pipeline?.ordersConfirmed ?? 0,
      href: "#buyer-orders-section",
    },
    {
      id: "deliv",
      label: tStage3("deliveriesDone"),
      count: pipeline?.deliveriesCompleted ?? 0,
      href: "#buyer-deliveries-section",
    },
  ];

  // Commented by agent, reason: Fixed BuyerDashboard links and enabled Review Offer action in MVP-2; old JSX moved before return per React rule
  // <BuyerButton href={`/buyer/requirements?id=${r.id}`} variant="ghost" size="sm">{tStage3("reqsViewDetails")}</BuyerButton>
  // <BuyerButton variant="secondary" size="sm" disabled title={tStage3("reviewOfferUnavailable")} aria-label={tStage3("reviewOfferUnavailable")}>{tStage3("reviewOffer")}</BuyerButton>
  // <BuyerButton href={`/buyer/marketplace?listingId=${supply.listingId}`} variant="secondary" size="sm" className="w-full">{tStage3("viewProduct")}</BuyerButton>
  // <BuyerButton href="/buyer/orders" variant="ghost" size="sm">{tCommon("actions.viewDetails")}</BuyerButton>
  // <Link key={d.orderId} href={`/buyer/orders?orderId=${d.orderId}`} ...>
  // End commented by agent
  // Commented by agent, reason: Use canonical Tailwind v4 spacing class max-w-360 instead of max-w-[1440px]
  // <div className="mx-auto max-w-[1440px] space-y-6 p-4 sm:p-6 lg:p-8">
  // End commented by agent
  return (
    <div className="mx-auto max-w-360 space-y-6 p-4 sm:p-6 lg:p-8">
      {/* 1. Welcome & Primary Procurement Actions */}
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div className="min-w-0 space-y-1.5">
            <div className="flex flex-wrap items-center gap-2">
              <span className="text-[11px] font-bold uppercase tracking-[0.08em] text-[#168653]">
                {tStage2("eyebrow")}
              </span>
              {overview?.buyerContext.verificationStatus && (
                <BuyerStatusBadge status={overview.buyerContext.verificationStatus} />
              )}
              <span className="inline-flex items-center gap-1 rounded-full border border-[#E5EAE5] bg-[#F6F8F5] px-2.5 py-0.5 text-[11px] font-medium text-[#64748B]">
                <Calendar className="h-3 w-3 text-[#168653]" />
                {todayDisplay}
              </span>
            </div>
            <h1 className="text-xl font-bold tracking-tight text-[#174B35] sm:text-2xl">
              {tStage2("welcomeTitle", { name: buyerName })}
            </h1>
            <p className="max-w-2xl text-sm text-[#64748B]">
              {tStage2("welcomeSubtitle")}
            </p>
          </div>

          <div className="flex flex-wrap items-center gap-2.5">
            <BuyerButton href="/buyer/requirements/create" variant="primary" size="md">
              <Plus className="h-4 w-4" />
              {tDash("createRequirement")}
            </BuyerButton>
            <BuyerButton href="/buyer/marketplace" variant="secondary" size="md">
              <ShoppingBag className="h-4 w-4 text-[#168653]" />
              {tStage2("exploreAction")}
            </BuyerButton>
            <BuyerButton
              href="/buyer/marketplace#marketplace-results"
              variant="secondary"
              size="md"
            >
              <Scale className="h-4 w-4" />
              {tStage2("compareAction")}
            </BuyerButton>
            <button
              type="button"
              onClick={() => void loadOverview(spendRange)}
              disabled={loading}
              aria-label={tStage2("retry")}
              title={tStage2("retry")}
              className="inline-flex h-10.5 w-10.5 items-center justify-center rounded-xl border border-[#E5EAE5] bg-white text-[#174B35] hover:bg-[#EAF7EF]/50 disabled:opacity-55"
            >
              <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            </button>
          </div>
        </div>
      </section>

      {error && (
        <BuyerErrorState
          message={error}
          retryLabel={tStage2("retry")}
          onRetry={() => void loadOverview(spendRange)}
        />
      )}

      {/* 2. Four Procurement KPI Cards */}
      <section className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <BuyerKpiCard
          label={tStats("activeRequirements")}
          value={kpis?.openRequirementsCount ?? 0}
          subtext={tStage3("openReqDesc", {
            open: String(kpis?.openRequirementsCount ?? 0),
            awaiting: String(kpis?.awaitingResponseRequirementsCount ?? 0),
          })}
          icon={ClipboardList}
          href="#buyer-requirements-section"
          loading={loading}
        />
        <BuyerKpiCard
          label={tStage2("offersToReview")}
          value={kpis?.offersAwaitingActionCount ?? 0}
          subtext={tStage3("offersDesc", {
            total: String(kpis?.totalReceivedOffersCount ?? 0),
            action: String(kpis?.offersAwaitingActionCount ?? 0),
          })}
          icon={Gavel}
          href="#buyer-offers-section"
          loading={loading}
        />
        <BuyerKpiCard
          label={tStage2("ordersInProgress")}
          value={kpis?.ordersInProgressCount ?? 0}
          subtext={tStage3("ordersInProgressDesc")}
          icon={Package}
          href="#buyer-orders-section"
          loading={loading}
        />
        {!DEMO_MVP_MODE && (
          <BuyerKpiCard
            label={tStage2("monthlyProcurement")}
            value={formatInr(kpis?.monthlyConfirmedOrderValue ?? 0, kpis?.currency)}
            subtext={tStage3("monthlyDesc", {
              paid: formatInr(kpis?.monthlyCompletedPaymentsAmount ?? 0, kpis?.currency),
            })}
            icon={CreditCard}
            href="#buyer-finance-section"
            loading={loading}
          />
        )}
      </section>

      {/* 3. Five-Step Visual Procurement Pipeline */}
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <BuyerSectionHeader
          title={tStage3("pipelineTitle")}
          subtitle={tStage3("pipelineSubtitle")}
        />
        <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-5">
          {pipelineSteps.map((step, idx) => (
            <Link
              key={step.id}
              href={step.href}
              className="flex flex-col justify-between rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-4 transition-colors hover:border-[#168653]/40 hover:bg-[#EAF7EF]/40"
            >
              <p className="text-[11px] font-bold uppercase tracking-wider text-[#64748B]">
                0{idx + 1} · {step.label}
              </p>
              {loading ? (
                <div className="mt-2 h-6 w-12 animate-pulse rounded bg-[#E5EAE5]" />
              ) : (
                <p className="mt-2 text-2xl font-bold text-[#174B35]">{step.count}</p>
              )}
            </Link>
          ))}
        </div>
      </section>

      {/* 4. Purchase Requirements Overview */}
      <section
        id="buyer-requirements-section"
        className="scroll-mt-24 rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4"
      >
        <BuyerSectionHeader
          title={tStage3("reqsTitle")}
          subtitle={tStage3("reqsSubtitle")}
          action={
            <BuyerButton href="/buyer/requirements" variant="secondary" size="sm">
              {tStage3("reqsViewAll")}
            </BuyerButton>
          }
        />
        <BuyerFilterBar
          searchValue={reqSearch}
          onSearchChange={setReqSearch}
          searchPlaceholder={tStage3("reqsSearchPlaceholder")}
        />
        <BuyerDataTable
          loading={loading}
          rows={filteredRequirements.slice(0, 6)}
          rowKey={(r) => r.id}
          emptyState={
            <BuyerEmptyState
              icon={ClipboardList}
              title={tStage3("reqsTitle")}
              description={tStage3("reqsEmpty")}
              action={
                <BuyerButton href="/buyer/requirements/create" variant="primary" size="sm">
                  {tDash("createRequirement")}
                </BuyerButton>
              }
            />
          }
          columns={[
            {
              key: "crop",
              header: tCommon("fields.product"),
              render: (r) => (
                <div>
                  <p className="font-semibold text-[#174B35]">
                    {translateProduce(r.cropName)}
                  </p>
                  <p className="text-[11px] text-[#64748B]">
                    {tStage3("createdOn")}: {formatShortDate(r.createdAt, locale)}
                  </p>
                </div>
              ),
            },
            {
              key: "qty",
              header: tCommon("fields.quantity"),
              render: (r) => (
                <span className="font-semibold">
                  {r.requestedQuantity} {r.unit}
                </span>
              ),
            },
            {
              key: "price",
              header: tStage3("targetPrice"),
              render: (r) =>
                r.targetPricePerUnit ? (
                  <span className="font-semibold text-[#168653]">
                    {formatInr(r.targetPricePerUnit, r.currency)} / {r.unit}
                  </span>
                ) : (
                  <span className="text-xs text-[#64748B]">—</span>
                ),
            },
            {
              key: "location",
              header: tCommon("fields.location"),
              render: (r) => (
                <div className="text-xs">
                  <p>{r.deliveryLocation || "—"}</p>
                  {r.requiredBy && (
                    <p className="text-[#64748B]">
                      {tStage3("requiredBy")}: {formatDate(r.requiredBy)}
                    </p>
                  )}
                </div>
              ),
            },
            {
              key: "responses",
              header: tStage3("offersReceived"),
              render: (r) => (
                <span className="rounded-full bg-[#EAF7EF] px-2.5 py-0.5 text-xs font-semibold text-[#174B35]">
                  {tStage3("reqsResponseCount", { count: String(r.responseCount) })}
                </span>
              ),
            },
            {
              key: "status",
              header: tCommon("fields.status"),
              render: (r) => <BuyerStatusBadge status={r.status} />,
            },
            {
              key: "action",
              header: "",
              align: "right",
              render: (r) => (
                <BuyerButton href={`/buyer/requirements/${r.id}`} variant="ghost" size="sm">
                  {tStage3("reqsViewDetails")}
                </BuyerButton>
              ),
            },
          ]}
        />
      </section>

      {/* 5 & 7. Supplier Offers + Market Intelligence */}
      <div className="grid grid-cols-1 gap-6 xl:grid-cols-12">
        {/* 5. Supplier Offers & Negotiations */}
        <section
          id="buyer-offers-section"
          className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4 xl:col-span-7"
        >
          <BuyerSectionHeader
            title={tStage3("offersTitle")}
            subtitle={tStage3("offersSubtitle")}
          />
          {loading ? (
            <div className="space-y-3">
              <div className="h-20 animate-pulse rounded-xl bg-[#F6F8F5]" />
              <div className="h-20 animate-pulse rounded-xl bg-[#F6F8F5]" />
            </div>
          ) : (overview?.supplierOffers.length ?? 0) === 0 ? (
            <BuyerEmptyState
              icon={Gavel}
              title={tStage3("offersTitle")}
              description={tStage3("offersEmpty")}
            />
          ) : (
            <div className="space-y-3">
              {overview?.supplierOffers.slice(0, 6).map((offer) => (
                <div
                  key={offer.offerId}
                  className="flex flex-col gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/70 p-4 sm:flex-row sm:items-center sm:justify-between"
                >
                  <div className="min-w-0 space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="text-sm font-bold text-[#174B35]">
                        {translateProduce(offer.cropName)}
                        {offer.cropVariety ? ` · ${offer.cropVariety}` : ""}
                      </p>
                      <BuyerStatusBadge status={offer.status} />
                      <span className="text-[11px] font-medium text-[#64748B]">
                        {tStage3("initiatedByLabel", { actor: offer.initiatedBy })}
                      </span>
                    </div>
                    <p className="text-xs font-medium text-[#1E2933]">
                      {offer.supplierName}
                      {offer.location ? ` · ${offer.location}` : ""}
                    </p>
                    <p className="text-[11px] text-[#64748B]">
                      {offer.offeredQuantity} {offer.unit} · {tStage3("currentRate")}:{" "}
                      <span className="font-semibold text-[#174B35]">
                        {formatInr(offer.currentProposedPrice, offer.currency)}/{offer.unit}
                      </span>{" "}
                      ({tStage3("offeredRate")}:{" "}
                      {formatInr(offer.offeredPricePerUnit, offer.currency)}) ·{" "}
                      {formatShortDate(offer.submittedAt, locale)}
                    </p>
                  </div>

                  <div className="flex shrink-0 items-center justify-between gap-3 sm:flex-col sm:items-end">
                    <div className="text-left sm:text-right">
                      <p className="text-[11px] text-[#64748B]">{tStage3("totalProposed")}</p>
                      <p className="text-base font-bold text-[#168653]">
                        {formatInr(offer.proposedTotalValue, offer.currency)}
                      </p>
                    </div>
                    <BuyerButton
                      href={`/buyer/offers/${offer.offerId}`}
                      variant="secondary"
                      size="sm"
                    >
                      {tStage3("reviewOffer")}
                    </BuyerButton>
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        {/* 7. Market Intelligence */}
        <section
          id="market-intelligence"
          className="scroll-mt-24 rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4 xl:col-span-5"
        >
          <BuyerSectionHeader
            title={tStage3("marketTitle")}
            subtitle={tStage3("marketSubtitle")}
            badge={
              <span className="rounded-full border border-[#E5EAE5] bg-[#F6F8F5] px-2.5 py-0.5 text-[10px] font-bold uppercase text-[#64748B]">
                {tStage3("externalMandiLabel")}: {tStage3("externalNotConnected")}
              </span>
            }
          />

          <BuyerCropBenchmarkChart
            data={market?.cropPriceBenchmarks ?? []}
            askingLabel={tStage3("farmerAskingLabel")}
            offeredLabel={tStage3("buyerOfferedLabel")}
            negotiatedLabel={tStage3("negotiatedLabel")}
            emptyLabel={tStage3("marketEmpty")}
          />

          {(market?.regionalComparisons.length ?? 0) > 0 && (
            <div className="space-y-2 border-t border-[#E5EAE5] pt-3">
              <p className="text-xs font-bold uppercase tracking-wider text-[#64748B]">
                {tStage3("regionalPricesTitle")}
              </p>
              <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
                {market?.regionalComparisons.slice(0, 4).map((reg) => (
                  <div
                    key={`${reg.region}-${reg.cropName}`}
                    className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/65 p-2.5 text-xs"
                  >
                    <p className="truncate font-semibold text-[#174B35]">
                      {reg.region} · {translateProduce(reg.cropName)}
                    </p>
                    <p className="mt-0.5 text-[#64748B]">
                      {reg.avgAskingPrice ? formatInr(reg.avgAskingPrice) : "—"} ·{" "}
                      {tStage3("listingsCountLabel", { count: String(reg.listingCount) })}
                    </p>
                  </div>
                ))}
              </div>
            </div>
          )}

          {market && (
            <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3 text-[11px] text-[#64748B] space-y-1">
              <p>
                <span className="font-semibold text-[#1E2933]">
                  {tStage3("marketSourceLabel")}:
                </span>{" "}
                {market.dataSource}
              </p>
              <p>{market.externalReferenceNote}</p>
              <p>
                {tStage3("marketLastUpdated")}: {formatShortDate(market.lastUpdatedAt, locale)}
              </p>
            </div>
          )}
        </section>
      </div>

      {/* 6. Recommended Agricultural Supplies */}
      <section
        id="recommended-supplies"
        className="scroll-mt-24 rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4"
      >
        <BuyerSectionHeader
          title={tStage3("suppliesTitle")}
          subtitle={tStage3("suppliesSubtitle")}
          action={
            <BuyerButton href="/buyer/marketplace" variant="secondary" size="sm">
              {tStage3("suppliesViewMarketplace")}
            </BuyerButton>
          }
        />

        {loading ? (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {[0, 1, 2].map((i) => (
              <div key={i} className="h-64 animate-pulse rounded-2xl bg-[#F6F8F5]" />
            ))}
          </div>
        ) : (overview?.recommendedSupplies.length ?? 0) === 0 ? (
          <BuyerEmptyState
            icon={Sparkles}
            title={tStage3("suppliesTitle")}
            description={tStage3("suppliesEmpty")}
            action={
              <BuyerButton href="/buyer/marketplace" variant="secondary" size="sm">
                {tStage3("suppliesViewMarketplace")}
              </BuyerButton>
            }
          />
        ) : (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {overview?.recommendedSupplies.map((supply) => (
              <article
                key={supply.listingId}
                className="flex flex-col justify-between gap-3 rounded-2xl border border-[#E5EAE5] bg-[#F6F8F5]/45 p-4 transition-colors hover:border-[#168653]/40 hover:bg-white"
              >
                <div className="space-y-3">
                  <BuyerSupplyThumbnail
                    imageUrl={supply.hasPrimaryImage ? supply.primaryImageUrl : null}
                    alt={supply.cropName}
                  />

                  <div className="flex items-start justify-between gap-2">
                    <div className="min-w-0">
                      <h3 className="truncate text-sm font-bold text-[#174B35]">
                        {translateProduce(supply.cropName)}
                        {supply.cropVariety ? ` · ${supply.cropVariety}` : ""}
                      </h3>
                      <p className="truncate text-xs text-[#64748B]">
                        {supply.farmerDisplayName}
                      </p>
                    </div>
                    <BuyerStatusBadge status={supply.quality} label={translateQuality(supply.quality)} />
                  </div>

                  <div className="grid grid-cols-2 gap-2 rounded-xl border border-[#E5EAE5] bg-white p-2.5 text-xs">
                    <div>
                      <p className="text-[#64748B]">{tCommon("fields.quantity")}</p>
                      <p className="font-bold text-[#1E2933]">
                        {supply.availableQuantity} {supply.unit}
                      </p>
                    </div>
                    <div>
                      <p className="text-[#64748B]">{tStage3("askingRate")}</p>
                      <p className="font-bold text-[#168653]">
                        {formatInr(supply.askingPricePerUnit, supply.currency)}/{supply.unit}
                      </p>
                    </div>
                  </div>

                  <div className="space-y-1 text-xs text-[#64748B]">
                    {supply.approximateLocation && (
                      <p className="flex items-center gap-1 truncate">
                        <MapPin className="h-3.5 w-3.5 shrink-0 text-[#168653]" />
                        <span className="truncate">{supply.approximateLocation}</span>
                      </p>
                    )}
                    <p>
                      {supply.harvestDate
                        ? `${tStage3("harvestDateLabel")}: ${formatDate(supply.harvestDate)}`
                        : `${tStage3("availableFromLabel")}: ${formatDate(supply.availableFrom)}`}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-1.5">
                    {supply.verificationStatus === "EVIDENCE_ACCEPTED" ? (
                      <span className="inline-flex items-center gap-1 rounded-full bg-[#EAF7EF] px-2 py-0.5 text-[11px] font-semibold text-[#174B35]">
                        <CheckCircle2 className="h-3 w-3 text-[#168653]" />
                        {tStage3("evidenceVerified")}
                      </span>
                    ) : supply.verificationStatus === "NOT_SUBMITTED" ? (
                      <span className="inline-flex items-center gap-1 rounded-full border border-[#E5EAE5] bg-white px-2 py-0.5 text-[11px] font-medium text-[#64748B]">
                        <ShieldCheck className="h-3 w-3" />
                        {tStage3("evidenceNone")}
                      </span>
                    ) : supply.verificationStatus === "EVIDENCE_SUBMITTED" ||
                      supply.verificationStatus === "UNDER_REVIEW" ||
                      supply.verificationStatus === "CAPTURE_IN_PROGRESS" ? (
                      <span className="inline-flex items-center gap-1 rounded-full border border-[#E5EAE5] bg-white px-2 py-0.5 text-[11px] font-medium text-[#64748B]">
                        <ShieldCheck className="h-3 w-3" />
                        {tStage3("evidenceSubmitted")}
                      </span>
                    ) : (
                      <BuyerStatusBadge status={supply.verificationStatus} />
                    )}
                  </div>
                </div>

                <BuyerButton href={`/buyer/marketplace/${supply.listingId}`} variant="secondary" size="sm" className="w-full">
                  {tStage3("viewProduct")}
                </BuyerButton>
              </article>
            ))}
          </div>
        )}
      </section>

      {/* 8. Active Orders & Upcoming Deliveries */}
      <div className="grid grid-cols-1 gap-6 xl:grid-cols-12">
        <section
          id="buyer-orders-section"
          className="scroll-mt-24 rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4 xl:col-span-7"
        >
          <BuyerSectionHeader
            title={tStage3("ordersTitle")}
            subtitle={tStage3("ordersSubtitle")}
            action={
              <BuyerButton href="/buyer/orders" variant="secondary" size="sm">
                {tStage3("ordersViewAll")}
              </BuyerButton>
            }
          />
          <BuyerDataTable
            loading={loading}
            rows={overview?.activeOrders ?? []}
            rowKey={(o) => o.orderId}
            emptyState={
              <BuyerEmptyState
                icon={Package}
                title={tStage3("ordersTitle")}
                description={tStage3("ordersEmpty")}
              />
            }
            columns={[
              {
                key: "order",
                header: tDash("columns.order"),
                render: (o) => (
                  <div>
                    <p className="font-mono text-xs font-bold text-[#174B35]">
                      {o.orderNumber}
                    </p>
                    <p className="text-xs text-[#64748B]">
                      {o.productName ? translateProduce(o.productName) : "—"} ·{" "}
                      {o.supplierName ?? tStage3("supplierUnavailable")}
                    </p>
                  </div>
                ),
              },
              {
                key: "qty",
                header: tCommon("fields.quantity"),
                render: (o) => (
                  <span className="text-xs font-semibold">
                    {o.orderedQuantity} {o.unit}
                  </span>
                ),
              },
              {
                key: "amount",
                header: tDash("columns.amount"),
                render: (o) => (
                  <span className="text-xs font-bold text-[#174B35]">
                    {formatInr(o.confirmedOrderValue, o.currency)}
                  </span>
                ),
              },
              {
                key: "delivery",
                header: tStage3("expectedDeliveryLabel"),
                render: (o) =>
                  o.expectedDeliveryDate ? (
                    <span className="text-xs font-semibold whitespace-nowrap">
                      {formatDate(o.expectedDeliveryDate)}
                    </span>
                  ) : (
                    <span className="text-xs text-[#64748B]">—</span>
                  ),
              },
              {
                key: "status",
                header: tDash("columns.status"),
                align: "right",
                render: (o) => <BuyerStatusBadge status={o.status} />,
              },
              {
                key: "action",
                header: "",
                align: "right",
                render: (o) => (
                  <BuyerButton href={`/buyer/orders/${o.orderId}`} variant="ghost" size="sm">
                    {tCommon("actions.viewDetails")}
                  </BuyerButton>
                ),
              },
            ]}
          />
        </section>

        <section
          id="buyer-deliveries-section"
          className="scroll-mt-24 rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4 xl:col-span-5"
        >
          <BuyerSectionHeader
            title={tStage3("deliveriesTitle")}
            subtitle={tStage3("deliveriesSubtitle")}
          />
          {(overview?.upcomingDeliveries.length ?? 0) === 0 ? (
            <BuyerEmptyState
              icon={Truck}
              title={tStage3("deliveriesTitle")}
              description={tStage3("deliveriesEmpty")}
            />
          ) : (
            <div className="space-y-2.5">
              {overview?.upcomingDeliveries.map((d) => (
                <Link
                  key={d.orderId}
                  href={`/buyer/orders/${d.orderId}`}
                  className="flex items-center justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-3.5 transition-colors hover:border-[#168653]/35"
                >
                  <div className="min-w-0">
                    <p className="font-mono text-xs font-bold text-[#174B35]">
                      {d.orderNumber} · {d.productName ? translateProduce(d.productName) : "—"}
                    </p>
                    <p className="mt-0.5 text-xs text-[#64748B]">
                      {d.expectedDeliveryDate
                        ? `${tStage3("expectedDeliveryLabel")}: ${formatDate(d.expectedDeliveryDate)}`
                        : formatShortDate(d.placedAt, locale)}
                    </p>
                    {d.trackingReference && (
                      <p className="mt-0.5 text-[11px] font-medium text-[#168653]">
                        {tStage3("trackingRefLabel")}: {d.trackingReference}
                      </p>
                    )}
                  </div>
                  <BuyerStatusBadge status={d.status} />
                </Link>
              ))}
            </div>
          )}
        </section>
      </div>

      {/* 9. Procurement Financial Overview & Spend Chart */}
      {!DEMO_MVP_MODE && (
      <section
        id="buyer-finance-section"
        className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-5"
      >
        <div className="flex flex-wrap items-start justify-between gap-3">
          <BuyerSectionHeader
            title={tStage3("financeTitle")}
            subtitle={tStage3("financeSubtitle")}
          />

          <div className="inline-flex rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-1">
            {(
              [
                ["1M", tStage3("range1M")],
                ["3M", tStage3("range3M")],
                ["6M", tStage3("range6M")],
                ["ALL", tStage3("rangeALL")],
              ] as [SpendRangeOption, string][]
            ).map(([opt, label]) => (
              <button
                key={opt}
                type="button"
                onClick={() => setSpendRange(opt)}
                className={`rounded-lg px-3 py-1 text-xs font-semibold transition-colors ${
                  spendRange === opt
                    ? "bg-[#174B35] text-white"
                    : "text-[#64748B] hover:text-[#174B35]"
                }`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-4">
            <p className="text-xs text-[#64748B]">{tStage3("totalProcurementVal")}</p>
            <p className="mt-1 text-xl font-bold text-[#174B35]">
              {formatInr(fin?.totalProcurementValue ?? 0, fin?.currency)}
            </p>
          </div>
          <div className="rounded-xl border border-[#E5EAE5] bg-[#EAF7EF]/60 p-4">
            <p className="text-xs text-[#174B35]">{tStage3("amountPaidLabel")}</p>
            <p className="mt-1 text-xl font-bold text-[#168653]">
              {formatInr(fin?.amountPaid ?? 0, fin?.currency)}
            </p>
          </div>
          <div className="rounded-xl border border-[#E5EAE5] bg-amber-50/60 p-4">
            <p className="text-xs text-amber-800">{tStage3("pendingPaymentLabel")}</p>
            <p className="mt-1 text-xl font-bold text-amber-900">
              {formatInr(fin?.pendingPaymentAmount ?? 0, fin?.currency)}
            </p>
          </div>
          <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-4">
            <p className="text-xs text-[#64748B]">{tStage3("completedTxLabel")}</p>
            <p className="mt-1 text-xl font-bold text-[#174B35]">
              {fin?.completedTransactionsCount ?? 0}
            </p>
            <p className="text-[11px] text-[#64748B]">
              {tStage3("pendingTxLabel", { count: String(fin?.pendingTransactionsCount ?? 0) })}
            </p>
          </div>
        </div>

        {fin && !fin.paymentGatewayConfigured && (
          <div className="rounded-xl border border-amber-200 bg-amber-50/75 px-4 py-2.5 text-xs text-amber-900">
            {fin.paymentGatewayMessage}
          </div>
        )}

        <div className="space-y-3 border-t border-[#E5EAE5] pt-4">
          <p className="flex items-center gap-2 text-sm font-bold text-[#174B35]">
            <BarChart3 className="h-4 w-4 text-[#168653]" />
            {tStage3("spendChartTitle")}
          </p>
          <BuyerMonthlySpendChart
            series={fin?.monthlySpendSeries ?? []}
            confirmedLabel={tStage3("confirmedSeries")}
            paidLabel={tStage3("paidSeries")}
            emptyLabel={tStage3("spendChartEmpty")}
          />
        </div>
      </section>
      )}

      {/* 10. Recent Procurement Activity (Paginated) */}
      <section
        id="activity-overview"
        className="scroll-mt-24 rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4"
      >
        <div className="flex flex-wrap items-center justify-between gap-3">
          <BuyerSectionHeader
            title={tStage3("activityTitle")}
            subtitle={tStage3("activitySubtitle")}
          />
          {allActivity.length > ACTIVITY_PAGE_SIZE && (
            <div className="flex items-center gap-2 text-xs">
              <button
                type="button"
                disabled={activityPage <= 1}
                onClick={() => setActivityPage((p) => Math.max(1, p - 1))}
                className="rounded-lg border border-[#E5EAE5] px-2.5 py-1 font-semibold text-[#174B35] disabled:opacity-45"
              >
                {tStage3("prevPage")}
              </button>
              <span className="text-[#64748B]">
                {tStage3("pageOf", {
                  page: String(activityPage),
                  total: String(totalActivityPages),
                })}
              </span>
              <button
                type="button"
                disabled={activityPage >= totalActivityPages}
                onClick={() =>
                  setActivityPage((p) => Math.min(totalActivityPages, p + 1))
                }
                className="rounded-lg border border-[#E5EAE5] px-2.5 py-1 font-semibold text-[#174B35] disabled:opacity-45"
              >
                {tStage3("nextPage")}
              </button>
            </div>
          )}
        </div>

        {pagedActivity.length === 0 ? (
          <BuyerEmptyState
            icon={Activity}
            title={tStage3("activityTitle")}
            description={tStage3("activityEmpty")}
          />
        ) : (
          <div className="space-y-2">
            {pagedActivity.map((act) => (
              <Link
                key={act.id}
                href={act.targetHref}
                className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-3.5 transition-colors hover:border-[#168653]/35"
              >
                <div className="min-w-0">
                  <p className="text-xs font-bold text-[#174B35]">{act.title}</p>
                  <p className="mt-0.5 text-xs text-[#64748B]">{act.description}</p>
                  <p className="mt-1 text-[11px] text-[#64748B]">
                    {formatShortDate(act.timestamp, locale)}
                  </p>
                </div>
                <BuyerStatusBadge status={act.status} />
              </Link>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
