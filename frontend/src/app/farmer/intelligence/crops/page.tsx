"use client";

import { useMemo, useState } from "react";
import { Award, CalendarCheck, IndianRupee, Sprout } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerDataTable,
  FarmerInfoCard,
  FarmerKpiCard,
  FarmerPageHeader,
  FarmerSelect,
  FarmerStatusBadge,
  type TableColumn,
} from "@/components/farmer/FarmerUi";
import {
  FarmerPortalGate,
  useFarmerIntelligenceData,
} from "@/components/farmer/FarmerPortalGate";
import { InteractiveComparisonChart } from "@/components/farmer/FarmerCharts";
import {
  formatInr,
  formatNumber,
  Stage3FilterBar,
} from "@/components/farmer/Stage3Helpers";
import type { CropPerformanceItem } from "@/lib/farmerPortalApi";

export default function IntelligenceCropsPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerIntelligenceData();

  const [search, setSearch] = useState("");
  const [cropFilter, setCropFilter] = useState("ALL");

  const crops = useMemo(() => data?.cropsSummary ?? [], [data]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return crops.filter((c) => {
      if (cropFilter !== "ALL" && c.productName !== cropFilter) return false;
      if (!q) return true;
      return (
        c.productName.toLowerCase().includes(q) ||
        (c.category ?? "").toLowerCase().includes(q)
      );
    });
  }, [crops, search, cropFilter]);

  const topVolume =
    filtered.length > 0
      ? filtered.reduce((best, c) => (c.listedKg > best.listedKg ? c : best))
      : null;

  const topRevenue =
    filtered.length > 0
      ? filtered.reduce((best, c) =>
          c.realizedRevenue > best.realizedRevenue ? c : best
        )
      : null;

  const harvestCount = filtered.filter((c) => c.hasHarvestRecord).length;

  const revenueChartData = filtered.map((c) => ({
    label: c.productName,
    primaryValue: c.realizedRevenue,
    secondaryValue: c.confirmedOrderValue,
    meta: `${c.ordersCount} ${t("table.orders")}`,
  }));

  const volumeChartData = filtered.map((c) => ({
    label: c.productName,
    primaryValue: c.availableKg,
    secondaryValue: c.soldKg,
    meta: `${c.listingsCount} ${t("table.listings")}`,
  }));

  const columns: TableColumn<CropPerformanceItem>[] = [
    {
      key: "crop",
      header: t("table.crop"),
      render: (row) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{row.productName}</p>
          <p className="text-xs text-[#64748B]">{row.category ?? t("notProvided")}</p>
        </div>
      ),
    },
    {
      key: "listed",
      header: t("table.listed"),
      align: "right",
      render: (row) => (
        <span className="tabular-nums">
          {formatNumber(row.listedKg, locale)} {t("statuses.KG")}
        </span>
      ),
    },
    {
      key: "available",
      header: t("table.available"),
      align: "right",
      render: (row) => (
        <span className="tabular-nums">
          {formatNumber(row.availableKg, locale)} {t("statuses.KG")}
        </span>
      ),
    },
    {
      key: "sold",
      header: t("table.sold"),
      align: "right",
      render: (row) => (
        <span className="tabular-nums">
          {formatNumber(row.soldKg, locale)} {t("statuses.KG")}
        </span>
      ),
    },
    {
      key: "revenue",
      header: t("table.revenue"),
      align: "right",
      render: (row) => (
        <span className="font-semibold text-[#174B35] tabular-nums">
          {formatInr(row.realizedRevenue, locale)}
        </span>
      ),
    },
    {
      key: "harvest",
      header: t("table.harvestRecord"),
      render: (row) => (
        <FarmerStatusBadge tone={row.hasHarvestRecord ? "success" : "neutral"}>
          {row.hasHarvestRecord
            ? t("intelCrops.harvestRecorded")
            : t("intelCrops.harvestMissing")}
        </FarmerStatusBadge>
      ),
    },
  ];

  const resetFilters = () => {
    setSearch("");
    setCropFilter("ALL");
  };

  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("intelCrops.title")}
            description={t("intelCrops.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("intel.title"), href: "/farmer/intelligence" },
              { label: t("intelCrops.title") },
            ]}
          />

          <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("intelCrops.cropCountCard")}
              value={formatNumber(filtered.length, locale, 0)}
              icon={Sprout}
            />
            <FarmerKpiCard
              label={t("intelCrops.topVolumeCard")}
              value={topVolume ? topVolume.productName : t("intel.noTopCrop")}
              subtext={
                topVolume
                  ? `${formatNumber(topVolume.listedKg, locale)} ${t("statuses.KG")}`
                  : undefined
              }
              icon={Award}
            />
            <FarmerKpiCard
              label={t("intelCrops.topRevenueCard")}
              value={topRevenue ? topRevenue.productName : t("intel.noTopCrop")}
              subtext={
                topRevenue ? formatInr(topRevenue.realizedRevenue, locale) : undefined
              }
              icon={IndianRupee}
            />
            <FarmerKpiCard
              label={t("intelCrops.harvestTrackedCard")}
              value={`${harvestCount} / ${filtered.length}`}
              icon={CalendarCheck}
            />
          </div>

          <Stage3FilterBar
            searchValue={search}
            onSearchChange={setSearch}
            shownCount={filtered.length}
            totalCount={crops.length}
            onReset={resetFilters}
            extraControls={
              <div className="md:col-span-4">
                <FarmerSelect
                  label={t("table.crop")}
                  value={cropFilter}
                  onChange={(e) => setCropFilter(e.target.value)}
                >
                  <option value="ALL">{t("filters.allCrops")}</option>
                  {crops.map((c) => (
                    <option key={c.productName} value={c.productName}>
                      {c.productName}
                    </option>
                  ))}
                </FarmerSelect>
              </div>
            }
          />

          <div className="mb-6 grid grid-cols-1 gap-6 lg:grid-cols-2">
            <FarmerInfoCard title={t("intelCrops.revenueChartTitle")}>
              <InteractiveComparisonChart
                data={revenueChartData}
                primaryLabel={t("table.revenue")}
                secondaryLabel={t("table.confirmedValue")}
                unitPrefix="₹"
                emptyLabel={t("intelCrops.emptyTitle")}
              />
            </FarmerInfoCard>

            <FarmerInfoCard title={t("intelCrops.quantityChartTitle")}>
              <InteractiveComparisonChart
                data={volumeChartData}
                primaryLabel={t("table.available")}
                secondaryLabel={t("table.sold")}
                unitSuffix={` ${t("statuses.KG")}`}
                emptyLabel={t("intelCrops.emptyTitle")}
              />
            </FarmerInfoCard>
          </div>

          <FarmerInfoCard title={t("intelCrops.cropTableTitle")}>
            <FarmerDataTable
              columns={columns}
              rows={filtered}
              getRowKey={(r) => r.productName}
              emptyTitle={t("intelCrops.emptyTitle")}
              emptySubtitle={t("intelCrops.emptySubtitle")}
            />
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
