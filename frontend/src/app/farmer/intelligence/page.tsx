"use client";

import Link from "next/link";
import {
  Activity,
  AlertTriangle,
  ArrowRight,
  BarChart3,
  FileSpreadsheet,
  Lightbulb,
  LineChart,
  Sprout,
  Store,
  TrendingUp,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerInfoCard,
  FarmerKpiCard,
  FarmerPageHeader,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  FarmerPortalGate,
  useFarmerIntelligenceData,
} from "@/components/farmer/FarmerPortalGate";
import { InteractiveComparisonChart } from "@/components/farmer/FarmerCharts";
import { formatNumber } from "@/components/farmer/Stage3Helpers";

export default function FarmIntelligenceOverviewPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerIntelligenceData();

  const totalAvailableKg =
    data?.cropsSummary.reduce((sum, c) => sum + c.availableKg, 0) ?? 0;

  const topCrop =
    data && data.cropsSummary.length > 0
      ? data.cropsSummary.reduce((best, cur) =>
          cur.listedKg > best.listedKg ? cur : best
        )
      : null;

  const openDemandCount =
    data?.demandByCrop.reduce((sum, d) => sum + d.openRequirementsCount, 0) ?? 0;

  const hasAlerts = Boolean(
    data &&
      (data.alerts.expiredListingsCount > 0 ||
        data.alerts.missingPhotoListingsCount > 0 ||
        data.alerts.profileIncomplete ||
        data.alerts.pendingOrdersCount > 0)
  );

  const supplyTimelineData =
    data?.listingTimeline.map((pt) => ({
      label: pt.periodLabel,
      primaryValue: pt.listedKg,
      secondaryValue: pt.soldKg,
      meta: `${pt.listingsCount} ${t("table.listings")}`,
    })) ?? [];

  const demandGapData =
    data?.demandByCrop.slice(0, 8).map((d) => ({
      label: d.productName,
      primaryValue: d.totalRequestedKg,
      secondaryValue: d.farmerAvailableKg,
      meta: `${d.openRequirementsCount} ${t("intel.openDemandCard")}`,
    })) ?? [];

  const moduleCards = [
    {
      href: "/farmer/intelligence/supply",
      title: tPortal("items.supplyAnalytics"),
      subtitle: t("intelSupply.subtitle"),
      icon: BarChart3,
    },
    {
      href: "/farmer/intelligence/crops",
      title: tPortal("items.cropAnalytics"),
      subtitle: t("intelCrops.subtitle"),
      icon: Sprout,
    },
    {
      href: "/farmer/intelligence/sales",
      title: tPortal("items.salesTrends"),
      subtitle: t("intelSales.subtitle"),
      icon: LineChart,
    },
    {
      href: "/farmer/intelligence/demand",
      title: tPortal("items.buyerDemandInsights"),
      subtitle: t("intelDemand.subtitle"),
      icon: Store,
    },
    {
      href: "/farmer/intelligence/prices",
      title: tPortal("items.marketPriceInsights"),
      subtitle: t("intelPrices.subtitle"),
      icon: TrendingUp,
    },
    {
      href: "/farmer/intelligence/recommendations",
      title: tPortal("items.smartRecommendations"),
      subtitle: t("intelRecs.subtitle"),
      icon: Lightbulb,
    },
    {
      href: "/farmer/intelligence/reports",
      title: tPortal("items.reportsAnalytics"),
      subtitle: t("intelReports.subtitle"),
      icon: FileSpreadsheet,
    },
  ];

  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("intel.title")}
            description={t("intel.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("intel.title") },
            ]}
            actions={
              <FarmerButton href="/farmer/intelligence/reports" variant="primary">
                <FileSpreadsheet className="h-4 w-4" />
                {t("actions.viewReports")}
              </FarmerButton>
            }
          />

          <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("intel.activeStockCard")}
              value={`${formatNumber(totalAvailableKg, locale)} ${t("statuses.KG")}`}
              icon={Activity}
              href="/farmer/intelligence/supply"
            />
            <FarmerKpiCard
              label={t("intel.topCropCard")}
              value={topCrop ? topCrop.productName : t("intel.noTopCrop")}
              subtext={
                topCrop
                  ? `${formatNumber(topCrop.listedKg, locale)} ${t("statuses.KG")}`
                  : undefined
              }
              icon={Sprout}
              href="/farmer/intelligence/crops"
            />
            <FarmerKpiCard
              label={t("intel.openDemandCard")}
              value={formatNumber(openDemandCount, locale, 0)}
              icon={Store}
              href="/farmer/intelligence/demand"
            />
            <FarmerKpiCard
              label={t("intel.recommendationCard")}
              value={formatNumber(data.recommendations.length, locale, 0)}
              icon={Lightbulb}
              href="/farmer/intelligence/recommendations"
            />
          </div>

          {hasAlerts && (
            <div className="mb-6 rounded-2xl border border-amber-200 bg-amber-50/75 p-4">
              <div className="flex items-center gap-2 text-sm font-semibold text-amber-900">
                <AlertTriangle className="h-4 w-4 text-amber-700" />
                <span>{t("intel.alertBannerTitle")}</span>
              </div>
              <div className="mt-2.5 flex flex-wrap gap-2">
                {data.alerts.expiredListingsCount > 0 && (
                  <FarmerStatusBadge tone="danger">
                    {t("intel.expiringAlert", {
                      count: data.alerts.expiredListingsCount,
                    })}
                  </FarmerStatusBadge>
                )}
                {data.alerts.missingPhotoListingsCount > 0 && (
                  <FarmerStatusBadge tone="warning">
                    {t("intel.missingPhotosAlert", {
                      count: data.alerts.missingPhotoListingsCount,
                    })}
                  </FarmerStatusBadge>
                )}
                {data.alerts.profileIncomplete && (
                  <FarmerStatusBadge tone="warning">
                    {t("intel.profileIncompleteAlert")}
                  </FarmerStatusBadge>
                )}
                {data.alerts.pendingOrdersCount > 0 && (
                  <FarmerStatusBadge tone="info">
                    {t("intel.pendingOrdersAlert", {
                      count: data.alerts.pendingOrdersCount,
                    })}
                  </FarmerStatusBadge>
                )}
              </div>
            </div>
          )}

          <div className="mb-6 grid grid-cols-1 gap-6 lg:grid-cols-2">
            <FarmerInfoCard
              title={t("intel.supplyTrendTitle")}
              actions={
                <FarmerButton href="/farmer/intelligence/supply" variant="ghost" size="sm">
                  <ArrowRight className="h-4 w-4" />
                </FarmerButton>
              }
            >
              <InteractiveComparisonChart
                data={supplyTimelineData}
                primaryLabel={t("table.listed")}
                secondaryLabel={t("table.sold")}
                unitSuffix={` ${t("statuses.KG")}`}
                emptyLabel={t("intelSupply.timelineEmpty")}
              />
            </FarmerInfoCard>

            <FarmerInfoCard
              title={t("intel.demandGapTitle")}
              actions={
                <FarmerButton href="/farmer/intelligence/demand" variant="ghost" size="sm">
                  <ArrowRight className="h-4 w-4" />
                </FarmerButton>
              }
            >
              <InteractiveComparisonChart
                data={demandGapData}
                primaryLabel={t("table.demandQty")}
                secondaryLabel={t("table.yourSupply")}
                unitSuffix={` ${t("statuses.KG")}`}
                emptyLabel={t("intelDemand.cropGapChartEmpty")}
              />
            </FarmerInfoCard>
          </div>

          <FarmerInfoCard title={t("intel.quickLinksTitle")}>
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {moduleCards.map((mod) => {
                const Icon = mod.icon;
                return (
                  <Link
                    key={mod.href}
                    href={mod.href}
                    className="group flex flex-col justify-between rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/55 p-4 transition-all hover:border-[#168653]/40 hover:bg-[#EAF7EF]/45"
                  >
                    <div>
                      <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#168653]">
                        <Icon className="h-5 w-5" />
                      </div>
                      <p className="mt-3 text-sm font-semibold text-[#1E2933] group-hover:text-[#174B35]">
                        {mod.title}
                      </p>
                      <p className="mt-1 text-xs leading-relaxed text-[#64748B]">
                        {mod.subtitle}
                      </p>
                    </div>
                    <span className="mt-3 inline-flex items-center gap-1 text-xs font-semibold text-[#168653]">
                      <ArrowRight className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5" />
                    </span>
                  </Link>
                );
              })}
            </div>
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
