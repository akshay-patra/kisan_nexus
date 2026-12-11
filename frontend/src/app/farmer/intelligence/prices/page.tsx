"use client";

import { useMemo, useState } from "react";
import { Info, TrendingUp } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerDataTable,
  FarmerEmptyState,
  FarmerInfoCard,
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
  formatUnitLabel,
  Stage3FilterBar,
} from "@/components/farmer/Stage3Helpers";
import {
  formatShortDate,
  type PriceComparisonItem,
} from "@/lib/farmerPortalApi";

export default function IntelligencePricesPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerIntelligenceData();

  const [search, setSearch] = useState("");
  const [cropFilter, setCropFilter] = useState("ALL");
  const [locationFilter, setLocationFilter] = useState("ALL");

  const items = useMemo(() => data?.priceInsights ?? [], [data]);

  const cropOptions = useMemo(
    () => Array.from(new Set(items.map((p) => p.productName))).sort(),
    [items]
  );

  const locationOptions = useMemo(
    () =>
      Array.from(
        new Set(items.map((p) => p.location).filter((loc): loc is string => Boolean(loc)))
      ).sort(),
    [items]
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return items.filter((p) => {
      if (cropFilter !== "ALL" && p.productName !== cropFilter) return false;
      if (locationFilter !== "ALL" && (p.location ?? "") !== locationFilter) return false;
      if (!q) return true;
      return (
        p.productName.toLowerCase().includes(q) ||
        (p.location ?? "").toLowerCase().includes(q)
      );
    });
  }, [items, search, cropFilter, locationFilter]);

  const chartData = filtered.map((p) => ({
    label: p.productName,
    primaryValue: p.farmerAvgListingPricePerKg ?? 0,
    secondaryValue: p.buyerAvgTargetPricePerKg ?? 0,
    meta: p.location ?? undefined,
  }));

  const filteredForecasts = useMemo(() => {
    return (data?.demandForecasts ?? []).filter(
      (f) => cropFilter === "ALL" || f.productName === cropFilter
    );
  }, [data, cropFilter]);

  const columns: TableColumn<PriceComparisonItem>[] = [
    {
      key: "crop",
      header: t("table.crop"),
      render: (row) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{row.productName}</p>
          <p className="text-xs text-[#64748B]">
            {row.location ?? t("notProvided")}
          </p>
        </div>
      ),
    },
    {
      key: "asking",
      header: t("table.askingPrice"),
      align: "right",
      render: (row) =>
        row.farmerAvgListingPricePerKg !== null ? (
          <span className="font-semibold text-[#174B35] tabular-nums">
            {formatInr(row.farmerAvgListingPricePerKg, locale, 2)}/{t("statuses.KG")}
          </span>
        ) : (
          <span className="text-xs text-[#64748B]">{t("intelPrices.notAvailable")}</span>
        ),
    },
    {
      key: "buyerTarget",
      header: t("table.buyerTarget"),
      align: "right",
      render: (row) =>
        row.buyerAvgTargetPricePerKg !== null ? (
          <span className="font-semibold text-[#1E2933] tabular-nums">
            {formatInr(row.buyerAvgTargetPricePerKg, locale, 2)}/{t("statuses.KG")}
          </span>
        ) : (
          <span className="text-xs text-[#64748B]">{t("intelPrices.notAvailable")}</span>
        ),
    },
    {
      key: "realized",
      header: t("table.realizedPrice"),
      align: "right",
      render: (row) =>
        row.orderAvgRealizedPricePerKg !== null ? (
          <span className="font-semibold text-[#168653] tabular-nums">
            {formatInr(row.orderAvgRealizedPricePerKg, locale, 2)}/{t("statuses.KG")}
          </span>
        ) : (
          <span className="text-xs text-[#64748B]">{t("intelPrices.notAvailable")}</span>
        ),
    },
    {
      key: "date",
      header: t("table.date"),
      render: (row) => (
        <span className="text-xs text-[#64748B]">
          {formatShortDate(row.lastUpdated, locale)}
        </span>
      ),
    },
  ];

  const resetFilters = () => {
    setSearch("");
    setCropFilter("ALL");
    setLocationFilter("ALL");
  };

  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("intelPrices.title")}
            description={t("intelPrices.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("intel.title"), href: "/farmer/intelligence" },
              { label: t("intelPrices.title") },
            ]}
          />

          {/* Honest external feed status banner */}
          {!data.externalMarketPriceConnected && (
            <div className="mb-6 flex items-start gap-3 rounded-2xl border border-[#168653]/25 bg-[#EAF7EF]/55 px-4 py-3.5 text-xs text-[#174B35]">
              <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#168653]" />
              <div>
                <p className="font-semibold">{t("intelPrices.externalFeedNoticeTitle")}</p>
                <p className="mt-0.5 leading-relaxed">
                  {t("intelPrices.externalFeedNoticeBody")}
                </p>
              </div>
            </div>
          )}

          <Stage3FilterBar
            searchValue={search}
            onSearchChange={setSearch}
            shownCount={filtered.length}
            totalCount={items.length}
            onReset={resetFilters}
            extraControls={
              <>
                <div className="md:col-span-4">
                  <FarmerSelect
                    label={t("table.crop")}
                    value={cropFilter}
                    onChange={(e) => setCropFilter(e.target.value)}
                  >
                    <option value="ALL">{t("filters.allCrops")}</option>
                    {cropOptions.map((c) => (
                      <option key={c} value={c}>
                        {c}
                      </option>
                    ))}
                  </FarmerSelect>
                </div>
                <div className="md:col-span-4">
                  <FarmerSelect
                    label={t("table.location")}
                    value={locationFilter}
                    onChange={(e) => setLocationFilter(e.target.value)}
                  >
                    <option value="ALL">{t("filters.allLocations")}</option>
                    {locationOptions.map((loc) => (
                      <option key={loc} value={loc}>
                        {loc}
                      </option>
                    ))}
                  </FarmerSelect>
                </div>
              </>
            }
          />

          <div className="mb-6">
            <FarmerInfoCard title={t("intelPrices.comparisonChartTitle")}>
              <InteractiveComparisonChart
                data={chartData}
                primaryLabel={t("intelPrices.askingSeries")}
                secondaryLabel={t("intelPrices.buyerTargetSeries")}
                unitPrefix="₹"
                emptyLabel={t("intelPrices.comparisonChartEmpty")}
              />
            </FarmerInfoCard>
          </div>

          <div className="mb-6">
            <FarmerInfoCard title={t("intelPrices.comparisonTableTitle")}>
              <FarmerDataTable
                columns={columns}
                rows={filtered}
                getRowKey={(r) => `${r.productName}-${r.location ?? "na"}`}
                emptyTitle={t("intelPrices.emptyTitle")}
                emptySubtitle={t("intelPrices.emptySubtitle")}
              />
            </FarmerInfoCard>
          </div>

          <FarmerInfoCard
            title={t("intelPrices.forecastsTitle")}
            subtitle={t("intelPrices.forecastsSubtitle")}
          >
            {filteredForecasts.length === 0 ? (
              <FarmerEmptyState
                icon={TrendingUp}
                title={t("intelPrices.forecastsEmpty")}
                subtitle={t("intelPrices.externalFeedNoticeBody")}
              />
            ) : (
              <div className="grid grid-cols-1 gap-3 md:grid-cols-2 lg:grid-cols-3">
                {filteredForecasts.map((f, idx) => (
                  <div
                    key={`${f.productName}-${f.forecastDate}-${idx}`}
                    className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/65 p-4"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <p className="font-semibold text-[#1E2933]">{f.productName}</p>
                        <p className="text-xs text-[#64748B]">{f.geography}</p>
                      </div>
                      <FarmerStatusBadge tone="info">
                        {t("intelPrices.forecastHorizon", { days: f.horizonDays })}
                      </FarmerStatusBadge>
                    </div>
                    <p className="mt-3 text-lg font-bold text-[#174B35] tabular-nums">
                      {formatNumber(f.predictedQuantity, locale)}{" "}
                      {formatUnitLabel(f.unit, t)}
                    </p>
                    <div className="mt-2 flex items-center justify-between text-xs text-[#64748B]">
                      <span>{formatShortDate(f.forecastDate, locale)}</span>
                      {f.confidence !== null && (
                        <span>
                          {t("intelPrices.confidenceLabel", {
                            pct: Math.round(f.confidence * 100),
                          })}
                        </span>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
