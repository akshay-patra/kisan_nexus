"use client";

import Link from "next/link";
import {
  Activity,
  ArrowRight,
  BarChart3,
  Bell,
  Calendar,
  CheckCheck,
  CheckCircle2,
  FileSpreadsheet,
  Handshake,
  IndianRupee,
  MapPin,
  Package,
  Plus,
  ShieldCheck,
  ShoppingBag,
  Sparkles,
  Sprout,
  Truck,
  UserCheck,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { DEMO_MVP_MODE } from "@/lib/mvpVisibility";
import {
  FarmerButton,
  FarmerEmptyState,
  FarmerInfoCard,
  FarmerKpiCard,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  FarmerPortalGate,
  useFarmerDashboardData,
} from "@/components/farmer/FarmerPortalGate";
import { InteractiveComparisonChart } from "@/components/farmer/FarmerCharts";
import {
  formatInr,
  formatNumber,
  formatUnitLabel,
  getGreetingTranslationKey,
  Stage3StatusBadge,
  useFarmerNotificationsPanel,
} from "@/components/farmer/Stage3Helpers";
import { formatShortDate, statusBadgeTone } from "@/lib/farmerPortalApi";

function getInitials(fullName: string): string {
  const parts = fullName.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return "KN";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return `${parts[0][0]}${parts[parts.length - 1][0]}`.toUpperCase();
}

export default function FarmerDashboard() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const { data, loading, error, reload } = useFarmerDashboardData();
  const notifications = useFarmerNotificationsPanel();

  const greetingKey = getGreetingTranslationKey();
  const farmer = data?.farmer;
  const kpis = data?.kpis;
  const supplySummary = data?.supplySummary;
  const orderSummary = data?.orderSummary;
  const earningsSummary = data?.earningsSummary;

  const isFirstTimeFarmer =
    Boolean(data) &&
    (data?.supplies.length ?? 0) === 0 &&
    (data?.orders.length ?? 0) === 0;

  const earningsChartData =
    earningsSummary?.trendPoints.map((pt) => ({
      label: pt.periodLabel,
      primaryValue: pt.realizedEarnings,
      secondaryValue: pt.pendingReceivables,
      meta: `${pt.ordersCount} ${t("table.orders")}`,
    })) ?? [];

  // Commented by agent, reason: Use canonical Tailwind v4 gradient class bg-linear-to-br instead of bg-gradient-to-br
  // <section className="overflow-hidden rounded-2xl border border-[#E5EAE5] bg-gradient-to-br from-white via-[#F6F8F5] to-[#EAF7EF]/60 p-5 shadow-[0_2px_12px_-4px_rgba(23,75,53,0.06)] sm:p-6">
  // End commented by agent
  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && farmer && kpis && supplySummary && orderSummary && earningsSummary && (
        <div className="mx-auto w-full max-w-7xl space-y-6 px-4 py-6 sm:px-6 lg:px-8">
          {/* A1. Welcome Header + Profile Completion */}
          <section className="overflow-hidden rounded-2xl border border-[#E5EAE5] bg-linear-to-br from-white via-[#F6F8F5] to-[#EAF7EF]/60 p-5 shadow-[0_2px_12px_-4px_rgba(23,75,53,0.06)] sm:p-6">
            <div className="flex flex-col justify-between gap-5 lg:flex-row lg:items-start">
              <div className="flex items-start gap-4">
                <div className="flex h-14 w-14 shrink-0 items-center justify-center rounded-2xl bg-[#174B35] text-lg font-bold text-white shadow-xs">
                  {getInitials(farmer.fullName)}
                </div>
                <div className="min-w-0">
                  <div className="flex flex-wrap items-center gap-2">
                    <h1 className="text-xl font-bold tracking-tight text-[#1E2933] sm:text-2xl">
                      {t(greetingKey, { name: farmer.fullName })}
                    </h1>
                    <FarmerStatusBadge tone={statusBadgeTone(farmer.verificationStatus)}>
                      <ShieldCheck className="h-3.5 w-3.5" />
                      {t(`verificationValues.${farmer.verificationStatus}`)}
                    </FarmerStatusBadge>
                  </div>
                  <p className="mt-1 text-sm text-[#64748B]">
                    {farmer.location
                      ? t("welcomeSubtitle", { location: farmer.location })
                      : t("welcomeSubtitleNoLocation")}
                  </p>

                  <div className="mt-3 flex flex-wrap items-center gap-x-4 gap-y-2 text-xs text-[#64748B]">
                    <span className="inline-flex items-center gap-1.5">
                      <MapPin className="h-3.5 w-3.5 text-[#168653]" />
                      <strong className="font-semibold text-[#1E2933]">
                        {farmer.location ?? t("notProvided")}
                      </strong>
                    </span>
                    <span className="inline-flex items-center gap-1.5">
                      <Sprout className="h-3.5 w-3.5 text-[#168653]" />
                      {t("farmSizeLabel")}:{" "}
                      <strong className="font-semibold text-[#1E2933]">
                        {farmer.farmSize !== null
                          ? `${formatNumber(farmer.farmSize, locale)} ${farmer.farmSizeUnit ?? ""}`
                          : t("notProvided")}
                      </strong>
                    </span>
                    {farmer.farmingType && (
                      <span className="inline-flex items-center gap-1.5">
                        <UserCheck className="h-3.5 w-3.5 text-[#168653]" />
                        {t(`farmingTypeValues.${farmer.farmingType}`)}
                      </span>
                    )}
                    <span className="inline-flex items-center gap-1.5">
                      <Calendar className="h-3.5 w-3.5 text-[#168653]" />
                      {t("memberSince", {
                        date: formatShortDate(farmer.memberSince, locale),
                      })}
                    </span>
                  </div>
                </div>
              </div>

              <div className="flex flex-wrap items-center gap-2.5 lg:justify-end">
                {!DEMO_MVP_MODE && (
                  <FarmerButton href="/farmer/intelligence" variant="secondary">
                    <BarChart3 className="h-4 w-4" />
                    {t("actions.viewIntelligence")}
                  </FarmerButton>
                )}
                <FarmerButton href="/farmer/supply/add" variant="primary">
                  <Plus className="h-4 w-4" />
                  {t("actions.addSupply")}
                </FarmerButton>
              </div>
            </div>

            {/* Profile Completion Strip */}
            <div className="mt-5 rounded-xl border border-[#E5EAE5] bg-white/90 px-4 py-3.5">
              <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
                <div className="min-w-0 flex-1 space-y-2">
                  <div className="flex items-center justify-between gap-2 text-xs">
                    <span className="font-semibold text-[#1E2933]">
                      {t("profileCompletionTitle")}
                    </span>
                    <span className="font-bold text-[#174B35] tabular-nums">
                      {t("profileCompletionValue", {
                        percent: farmer.profileCompletionPct,
                      })}
                    </span>
                  </div>
                  <div className="h-2 w-full overflow-hidden rounded-full bg-[#EAF7EF]">
                    <div
                      className="h-full rounded-full bg-[#168653] transition-all duration-500"
                      style={{ width: `${Math.min(100, Math.max(0, farmer.profileCompletionPct))}%` }}
                    />
                  </div>
                  {farmer.missingProfileFields.length > 0 && (
                    <div className="flex flex-wrap items-center gap-1.5 text-[11px] text-[#64748B]">
                      <span>{t("missingFieldsPrefix")}</span>
                      {farmer.missingProfileFields.map((fieldKey) => (
                        <span
                          key={fieldKey}
                          className="rounded-md border border-[#E5EAE5] bg-[#F6F8F5] px-2 py-0.5 font-medium text-[#1E2933]"
                        >
                          {t(`missingFieldNames.${fieldKey}`)}
                        </span>
                      ))}
                    </div>
                  )}
                </div>

                {!farmer.profileCompleted && (
                  <FarmerButton href="/farmer/profile" variant="secondary" size="sm">
                    {t("completeProfileCta")}
                    <ArrowRight className="h-3.5 w-3.5" />
                  </FarmerButton>
                )}
              </div>
            </div>
          </section>

          {/* Honest First-Time Farmer Onboarding Notice (no fake data) */}
          {isFirstTimeFarmer && (
            <div className="flex flex-col justify-between gap-3 rounded-2xl border border-[#168653]/25 bg-[#EAF7EF]/60 px-5 py-4 sm:flex-row sm:items-center">
              <div className="flex items-start gap-3">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#168653] text-white">
                  <Sprout className="h-5 w-5" />
                </div>
                <div>
                  <p className="text-sm font-semibold text-[#174B35]">
                    {t("overview.firstTimeTitle")}
                  </p>
                  <p className="mt-0.5 text-xs text-[#174B35]/85">
                    {t("overview.firstTimeSubtitle")}
                  </p>
                </div>
              </div>
              <div className="flex shrink-0 flex-wrap gap-2">
                <FarmerButton href="/farmer/supply/add" size="sm">
                  <Plus className="h-4 w-4" />
                  {t("actions.addSupply")}
                </FarmerButton>
              </div>
            </div>
          )}

          {/* A2. Real KPI Strip (6 Backend Metrics) */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
            <FarmerKpiCard
              label={t("kpis.activeSupplies")}
              value={formatNumber(kpis.activeListingsCount, locale, 0)}
              subtext={t("kpis.activeSuppliesMeta", {
                active: kpis.activeListingsCount,
                total: supplySummary.totalListings,
              })}
              icon={Package}
              href="/farmer/dashboard/supply"
            />
            <FarmerKpiCard
              label={t("kpis.availableStock")}
              value={`${formatNumber(kpis.activeSupplyKg, locale)} ${t("statuses.KG")}`}
              subtext={t("kpis.availableStockMeta", {
                committed: formatNumber(
                  data.supplies.reduce((acc, s) => acc + s.quantityReserved, 0),
                  locale
                ),
              })}
              icon={Sprout}
              href="/farmer/dashboard/supply"
            />
            <FarmerKpiCard
              label={t("kpis.buyerMatches")}
              value={formatNumber(data.matches.length, locale, 0)}
              subtext={t("kpis.buyerMatchesMeta")}
              icon={Handshake}
              href="/farmer/matches"
            />
            <FarmerKpiCard
              label={t("kpis.activeOrders")}
              value={formatNumber(kpis.pendingOrdersCount, locale, 0)}
              subtext={t("kpis.activeOrdersMeta", { total: kpis.totalOrdersCount })}
              icon={ShoppingBag}
              href="/farmer/dashboard/orders"
            />
            {!DEMO_MVP_MODE && (
              <FarmerKpiCard
                label={t("kpis.realizedEarnings")}
                value={formatInr(kpis.realizedEarnings, locale)}
                subtext={t("kpis.realizedEarningsMeta", {
                  pending: formatNumber(kpis.pendingReceivables, locale, 0),
                })}
                icon={IndianRupee}
                href="/farmer/dashboard/earnings"
              />
            )}
            <FarmerKpiCard
              label={t("kpis.deliveredQty")}
              value={`${formatNumber(kpis.deliveredQuantityKg, locale)} ${t("statuses.KG")}`}
              subtext={t("kpis.deliveredQtyMeta", {
                count: orderSummary.deliveredOrders,
              })}
              icon={Truck}
              href="/farmer/dashboard/orders"
            />
          </div>

          {/* Primary Two-Column Analytical Workspace */}
          <div className="grid grid-cols-1 gap-6 xl:grid-cols-12">
            {/* Left 7 Cols: Supply Performance, Orders Overview, Earnings Overview */}
            <div className="space-y-6 xl:col-span-7">
              {/* A3. Supply Performance */}
              <FarmerInfoCard
                title={t("overview.supplyPerfTitle")}
                subtitle={t("overview.supplyPerfSubtitle")}
                actions={
                  <FarmerButton href="/farmer/dashboard/supply" variant="ghost" size="sm">
                    {t("overview.viewAllSupply")}
                    <ArrowRight className="h-3.5 w-3.5" />
                  </FarmerButton>
                }
              >
                <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
                  <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3 py-2.5">
                    <p className="text-[11px] font-medium text-[#64748B]">
                      {t("overview.listedCountLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-[#1E2933] tabular-nums">
                      {supplySummary.totalListings}
                    </p>
                  </div>
                  <div className="rounded-xl border border-[#168653]/20 bg-[#EAF7EF]/60 px-3 py-2.5">
                    <p className="text-[11px] font-medium text-[#174B35]">
                      {t("overview.activeCountLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-[#174B35] tabular-nums">
                      {supplySummary.activeListings}
                    </p>
                  </div>
                  <div className="rounded-xl border border-amber-200/80 bg-amber-50/70 px-3 py-2.5">
                    <p className="text-[11px] font-medium text-amber-800">
                      {t("overview.reservedCountLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-amber-900 tabular-nums">
                      {supplySummary.reservedListings + supplySummary.partiallyAllocatedListings}
                    </p>
                  </div>
                  <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3 py-2.5">
                    <p className="text-[11px] font-medium text-[#64748B]">
                      {t("overview.soldCountLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-[#1E2933] tabular-nums">
                      {supplySummary.soldListings}
                    </p>
                  </div>
                </div>

                {(supplySummary.expiredListings > 0 ||
                  supplySummary.missingPhotoListingsCount > 0 ||
                  supplySummary.pendingVerificationCount > 0) && (
                  <div className="mt-3 flex flex-wrap gap-2 text-xs">
                    {supplySummary.expiredListings > 0 && (
                      <FarmerStatusBadge tone="danger">
                        {t("overview.expiredCountLabel")}: {supplySummary.expiredListings}
                      </FarmerStatusBadge>
                    )}
                    {supplySummary.missingPhotoListingsCount > 0 && (
                      <FarmerStatusBadge tone="warning">
                        {t("overview.missingPhotosLabel")}:{" "}
                        {supplySummary.missingPhotoListingsCount}
                      </FarmerStatusBadge>
                    )}
                    {supplySummary.pendingVerificationCount > 0 && (
                      <FarmerStatusBadge tone="neutral">
                        {t("overview.pendingVerifLabel")}:{" "}
                        {supplySummary.pendingVerificationCount}
                      </FarmerStatusBadge>
                    )}
                  </div>
                )}

                <div className="mt-4 space-y-2.5">
                  {data.supplies.length === 0 ? (
                    <FarmerEmptyState
                      icon={Package}
                      title={t("supplySub.emptyTitle")}
                      subtitle={t("supplySub.emptySubtitle")}
                      action={
                        <FarmerButton href="/farmer/supply/add" size="sm">
                          <Plus className="h-4 w-4" />
                          {t("actions.addSupply")}
                        </FarmerButton>
                      }
                    />
                  ) : (
                    data.supplies.slice(0, 4).map((item) => (
                      <div
                        key={item.id}
                        className="flex flex-col justify-between gap-2 rounded-xl border border-[#E5EAE5] bg-white p-3.5 transition-colors hover:border-[#168653]/35 sm:flex-row sm:items-center"
                      >
                        <div className="min-w-0">
                          <div className="flex flex-wrap items-center gap-2">
                            <p className="font-semibold text-[#1E2933]">{item.productName}</p>
                            <Stage3StatusBadge status={item.expired ? "EXPIRED" : item.status} />
                          </div>
                          <p className="mt-1 text-xs text-[#64748B]">
                            {formatNumber(item.unreservedQuantity, locale)}{" "}
                            {formatUnitLabel(item.unit, t)} · ₹
                            {formatNumber(item.expectedPricePerUnit, locale)}/
                            {formatUnitLabel(item.unit, t)} · {item.location ?? t("notProvided")}
                          </p>
                        </div>
                        <div className="flex shrink-0 items-center gap-2 text-xs text-[#64748B]">
                          <Stage3StatusBadge status={item.verificationStatus} />
                          <span>
                            {formatShortDate(item.availableUntil ?? item.availableFrom, locale)}
                          </span>
                        </div>
                      </div>
                    ))
                  )}
                </div>
              </FarmerInfoCard>

              {/* A4. Orders Overview */}
              <FarmerInfoCard
                title={t("overview.ordersTitle")}
                subtitle={t("overview.ordersSubtitle")}
                actions={
                  <FarmerButton href="/farmer/dashboard/orders" variant="ghost" size="sm">
                    {t("overview.viewAllOrders")}
                    <ArrowRight className="h-3.5 w-3.5" />
                  </FarmerButton>
                }
              >
                <div className="grid grid-cols-3 gap-3">
                  <div className="rounded-xl border border-amber-200/80 bg-amber-50/70 px-3 py-2.5">
                    <p className="text-[11px] font-medium text-amber-800">
                      {t("overview.activeOrdersCountLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-amber-900 tabular-nums">
                      {orderSummary.pendingOrders +
                        orderSummary.confirmedOrders +
                        orderSummary.inProgressOrders}
                    </p>
                  </div>
                  <div className="rounded-xl border border-[#168653]/20 bg-[#EAF7EF]/60 px-3 py-2.5">
                    <p className="text-[11px] font-medium text-[#174B35]">
                      {t("overview.deliveredOrdersCountLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-[#174B35] tabular-nums">
                      {orderSummary.deliveredOrders}
                    </p>
                  </div>
                  <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3 py-2.5">
                    <p className="text-[11px] font-medium text-[#64748B]">
                      {t("overview.cancelledOrdersCountLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-[#64748B] tabular-nums">
                      {orderSummary.cancelledOrders}
                    </p>
                  </div>
                </div>

                <div className="mt-4 space-y-2.5">
                  {data.orders.length === 0 ? (
                    <FarmerEmptyState
                      icon={ShoppingBag}
                      title={t("ordersSub.emptyTitle")}
                      subtitle={t("ordersSub.emptySubtitle")}
                    />
                  ) : (
                    data.orders.slice(0, 4).map((ord) => (
                      <div
                        key={`${ord.orderId}-${ord.productName}`}
                        className="flex flex-col justify-between gap-2 rounded-xl border border-[#E5EAE5] bg-white p-3.5 sm:flex-row sm:items-center"
                      >
                        <div className="min-w-0">
                          <div className="flex flex-wrap items-center gap-2">
                            <span className="font-semibold text-[#1E2933]">
                              {ord.orderNumber}
                            </span>
                            <Stage3StatusBadge status={ord.status} />
                          </div>
                          <p className="mt-1 text-xs text-[#64748B]">
                            {ord.productName} · {formatNumber(ord.quantity, locale)}{" "}
                            {formatUnitLabel(ord.unit, t)} · {ord.buyerName}
                          </p>
                        </div>
                        <div className="shrink-0 text-left sm:text-right">
                          <p className="font-bold text-[#174B35] tabular-nums">
                            {formatInr(ord.amount, locale)}
                          </p>
                          <p className="text-[11px] text-[#64748B]">
                            {formatShortDate(ord.deliveredAt ?? ord.placedAt, locale)}
                          </p>
                        </div>
                      </div>
                    ))
                  )}
                </div>
              </FarmerInfoCard>

              {/* A5. Earnings Overview */}
              {!DEMO_MVP_MODE && (
              <FarmerInfoCard
                title={t("overview.earningsTitle")}
                subtitle={t("overview.earningsSubtitle")}
                actions={
                  <FarmerButton href="/farmer/dashboard/earnings" variant="ghost" size="sm">
                    {t("overview.viewAllEarnings")}
                    <ArrowRight className="h-3.5 w-3.5" />
                  </FarmerButton>
                }
              >
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
                  <div className="rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 p-3.5">
                    <p className="text-[11px] font-medium text-[#174B35]">
                      {t("overview.realizedLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-[#174B35] tabular-nums">
                      {formatInr(earningsSummary.realizedEarnings, locale)}
                    </p>
                  </div>
                  <div className="rounded-xl border border-amber-200 bg-amber-50/70 p-3.5">
                    <p className="text-[11px] font-medium text-amber-800">
                      {t("overview.pendingReceivablesLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-amber-900 tabular-nums">
                      {formatInr(earningsSummary.pendingReceivables, locale)}
                    </p>
                  </div>
                  <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3.5">
                    <p className="text-[11px] font-medium text-[#64748B]">
                      {t("overview.confirmedOrderValueLabel")}
                    </p>
                    <p className="mt-1 text-lg font-bold text-[#1E2933] tabular-nums">
                      {formatInr(earningsSummary.confirmedOrderValue, locale)}
                    </p>
                  </div>
                </div>

                <div className="mt-4">
                  <InteractiveComparisonChart
                    data={earningsChartData}
                    primaryLabel={t("overview.realizedLabel")}
                    secondaryLabel={t("overview.pendingReceivablesLabel")}
                    unitPrefix="₹"
                    emptyLabel={t("earningsSub.trendChartEmpty")}
                  />
                </div>

                <div className="mt-3 space-y-1.5 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3.5 py-2.5 text-xs text-[#64748B]">
                  <p>{t("overview.earningsHonestNote")}</p>
                  {!earningsSummary.settlementsSupported && (
                    <p className="font-medium text-[#174B35]">
                      {t("overview.settlementsNotice")}
                    </p>
                  )}
                </div>
              </FarmerInfoCard>
              )}
            </div>

            {/* Right 5 Cols: Smart Matching, Recent Activity, Notifications, Quick Actions */}
            <div className="space-y-6 xl:col-span-5">
              {/* A6. Smart Matching */}
              <FarmerInfoCard
                title={t("overview.smartMatchingTitle")}
                subtitle={t("overview.smartMatchingSubtitle")}
                actions={
                  <FarmerButton href="/farmer/matches" variant="ghost" size="sm">
                    {t("actions.viewMatches")}
                    <ArrowRight className="h-3.5 w-3.5" />
                  </FarmerButton>
                }
              >
                {data.matches.length === 0 ? (
                  <FarmerEmptyState
                    icon={Sparkles}
                    title={t("overview.emptyMatchesTitle")}
                    subtitle={t("overview.emptyMatchesSubtitle")}
                    action={
                      !DEMO_MVP_MODE ? (
                        <FarmerButton href="/farmer/intelligence/demand" variant="secondary" size="sm">
                          {t("actions.viewIntelligence")}
                        </FarmerButton>
                      ) : undefined
                    }
                  />
                ) : (
                  <div className="space-y-3">
                    {data.matches.slice(0, 4).map((m) => (
                      <div
                        key={m.id}
                        className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/65 p-3.5"
                      >
                        <div className="flex items-start justify-between gap-2">
                          <div>
                            <p className="font-semibold text-[#1E2933]">
                              {m.productName} · {formatNumber(m.matchedQuantity, locale)}{" "}
                              {formatUnitLabel(m.unit, t)}
                            </p>
                            <p className="mt-0.5 text-xs text-[#64748B]">
                              {m.buyerName}
                              {m.buyerLocation ? ` · ${m.buyerLocation}` : ""}
                            </p>
                          </div>
                          <FarmerStatusBadge tone="success">
                            {t("overview.matchScoreLabel", {
                              score: Math.round(m.score),
                            })}
                          </FarmerStatusBadge>
                        </div>
                        {m.explanation && (
                          <p className="mt-2 text-xs leading-relaxed text-[#64748B]">
                            {m.explanation}
                          </p>
                        )}
                        <div className="mt-2.5 flex items-center justify-between text-xs">
                          <Stage3StatusBadge status={m.matchStatus} />
                          {m.targetPricePerUnit !== null && (
                            <span className="font-semibold text-[#174B35] tabular-nums">
                              ₹{formatNumber(m.targetPricePerUnit, locale)}/
                              {formatUnitLabel(m.unit, t)}
                            </span>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </FarmerInfoCard>

              {/* A7. Recent Activity Timeline */}
              <FarmerInfoCard
                title={t("overview.recentActivityTitle")}
                subtitle={t("overview.recentActivitySubtitle")}
              >
                {data.recentActivity.length === 0 ? (
                  <FarmerEmptyState
                    icon={Activity}
                    title={t("overview.emptyActivityTitle")}
                    subtitle={t("overview.emptyActivitySubtitle")}
                  />
                ) : (
                  <ul className="space-y-3">
                    {data.recentActivity.slice(0, 5).map((act) => (
                      <li key={act.id}>
                        <Link
                          href={act.routeHref || "/farmer/dashboard"}
                          className="flex items-start gap-3 rounded-xl border border-[#E5EAE5] bg-white p-3 transition-colors hover:border-[#168653]/35 hover:bg-[#F6F8F5]"
                        >
                          <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-[#EAF7EF] text-[#168653]">
                            <CheckCircle2 className="h-4 w-4" />
                          </div>
                          <div className="min-w-0 flex-1">
                            <p className="text-xs font-semibold text-[#1E2933] sm:text-sm">
                              {act.title}
                            </p>
                            <p className="mt-0.5 line-clamp-2 text-xs text-[#64748B]">
                              {act.description}
                            </p>
                            <p className="mt-1 text-[11px] font-medium text-[#64748B]">
                              {formatShortDate(act.occurredAt, locale)}
                            </p>
                          </div>
                        </Link>
                      </li>
                    ))}
                  </ul>
                )}
              </FarmerInfoCard>

              {/* A8. Notifications Preview */}
              <FarmerInfoCard
                title={t("overview.notificationsTitle")}
                subtitle={t("overview.notificationsSubtitle")}
                actions={
                  <div className="flex items-center gap-2">
                    {notifications.unreadCount > 0 && (
                      <FarmerButton
                        variant="ghost"
                        size="sm"
                        onClick={() => void notifications.handleMarkAllRead()}
                      >
                        <CheckCheck className="h-3.5 w-3.5" />
                      </FarmerButton>
                    )}
                    <FarmerButton href="/farmer/notifications" variant="ghost" size="sm">
                      <Bell className="h-3.5 w-3.5" />
                      {notifications.unreadCount > 0 && (
                        <span className="tabular-nums">
                          {t("overview.unreadCountBadge", {
                            count: notifications.unreadCount,
                          })}
                        </span>
                      )}
                    </FarmerButton>
                  </div>
                }
              >
                {notifications.items.length === 0 ? (
                  <FarmerEmptyState
                    icon={Bell}
                    title={t("overview.emptyNotificationsTitle")}
                    subtitle={t("overview.emptyNotificationsSubtitle")}
                  />
                ) : (
                  <div className="space-y-2.5">
                    {notifications.items.slice(0, 4).map((note) => {
                      const unread = note.readAt === null;
                      return (
                        <div
                          key={note.id}
                          className={`rounded-xl border p-3 ${
                            unread
                              ? "border-[#168653]/30 bg-[#EAF7EF]/45"
                              : "border-[#E5EAE5] bg-white"
                          }`}
                        >
                          <div className="flex items-start justify-between gap-2">
                            <p className="text-xs font-semibold text-[#1E2933]">
                              {note.title}
                            </p>
                            {unread && (
                              <button
                                type="button"
                                onClick={() => void notifications.handleMarkRead(note.id)}
                                className="shrink-0 text-[11px] font-semibold text-[#168653] hover:underline"
                              >
                                {t("overview.markRead")}
                              </button>
                            )}
                          </div>
                          <p className="mt-1 text-xs text-[#64748B]">{note.body}</p>
                          <p className="mt-1 text-[11px] text-[#64748B]">
                            {formatShortDate(note.createdAt, locale)}
                          </p>
                        </div>
                      );
                    })}
                  </div>
                )}
              </FarmerInfoCard>

              {/* A9. Quick Actions */}
              <FarmerInfoCard
                title={t("overview.quickActionsTitle")}
                subtitle={t("overview.quickActionsSubtitle")}
              >
                <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                  <FarmerButton href="/farmer/supply/add" variant="primary" size="sm" className="justify-start">
                    <Plus className="h-4 w-4" />
                    {t("actions.addSupply")}
                  </FarmerButton>
                  {!DEMO_MVP_MODE && (
                    <FarmerButton href="/farmer/intelligence" variant="secondary" size="sm" className="justify-start">
                      <BarChart3 className="h-4 w-4" />
                      {t("actions.viewIntelligence")}
                    </FarmerButton>
                  )}
                  <FarmerButton href="/farmer/dashboard/supply" variant="secondary" size="sm" className="justify-start">
                    <Package className="h-4 w-4" />
                    {t("actions.viewSupply")}
                  </FarmerButton>
                  <FarmerButton href="/farmer/dashboard/orders" variant="secondary" size="sm" className="justify-start">
                    <ShoppingBag className="h-4 w-4" />
                    {t("actions.viewOrders")}
                  </FarmerButton>
                  {!DEMO_MVP_MODE && (
                    <>
                      <FarmerButton href="/farmer/dashboard/earnings" variant="secondary" size="sm" className="justify-start">
                        <IndianRupee className="h-4 w-4" />
                        {t("actions.viewEarnings")}
                      </FarmerButton>
                      <FarmerButton href="/farmer/intelligence/reports" variant="secondary" size="sm" className="justify-start">
                        <FileSpreadsheet className="h-4 w-4" />
                        {t("actions.viewReports")}
                      </FarmerButton>
                    </>
                  )}
                </div>
              </FarmerInfoCard>
            </div>
          </div>
        </div>
      )}
    </FarmerPortalGate>
  );
}
