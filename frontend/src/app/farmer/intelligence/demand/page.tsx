"use client";

import { useMemo, useState } from "react";
import { AlertCircle, CheckCircle2, Package, Store } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerDataTable,
  FarmerInfoCard,
  FarmerInput,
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
  inDateRange,
  Stage3FilterBar,
} from "@/components/farmer/Stage3Helpers";
import { formatShortDate, type BuyerDemandItem } from "@/lib/farmerPortalApi";

export default function IntelligenceDemandPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerIntelligenceData();

  const [search, setSearch] = useState("");
  const [cropFilter, setCropFilter] = useState("ALL");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const requirements = useMemo(() => data?.buyerDemand ?? [], [data]);

  const cropOptions = useMemo(
    () => Array.from(new Set(requirements.map((r) => r.productName))).sort(),
    [requirements]
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return requirements.filter((r) => {
      if (cropFilter !== "ALL" && r.productName !== cropFilter) return false;
      if (!inDateRange(r.requiredBy, fromDate, toDate)) return false;
      if (!q) return true;
      return (
        r.productName.toLowerCase().includes(q) ||
        r.buyerName.toLowerCase().includes(q) ||
        (r.buyerLocation ?? "").toLowerCase().includes(q)
      );
    });
  }, [requirements, search, cropFilter, fromDate, toDate]);

  const metrics = useMemo(() => {
    let totalRequested = 0;
    let totalGap = 0;
    let matchingSupply = 0;
    const perCropMatched = new Map<string, number>();

    for (const r of filtered) {
      totalRequested += r.requestedQuantityKg;
      totalGap += r.supplyGapKg;
      if (!perCropMatched.has(r.productName)) {
        perCropMatched.set(r.productName, r.farmerMatchingSupplyKg);
        matchingSupply += r.farmerMatchingSupplyKg;
      }
    }
    return { totalRequested, totalGap, matchingSupply };
  }, [filtered]);

  const chartData = useMemo(() => {
    return (data?.demandByCrop ?? [])
      .filter((d) => cropFilter === "ALL" || d.productName === cropFilter)
      .map((d) => ({
        label: d.productName,
        primaryValue: d.totalRequestedKg,
        secondaryValue: d.farmerAvailableKg,
        meta: `${d.openRequirementsCount} ${t("intelDemand.openReqCard")}`,
      }));
  }, [data, cropFilter, t]);

  const columns: TableColumn<BuyerDemandItem>[] = [
    {
      key: "crop",
      header: t("table.crop"),
      render: (row) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{row.productName}</p>
          <p className="text-xs text-[#64748B]">
            {t("table.quality")} {row.minQuality} · {row.category ?? t("notProvided")}
          </p>
        </div>
      ),
    },
    {
      key: "buyer",
      header: t("table.buyer"),
      render: (row) => (
        <div>
          <p className="font-medium text-[#1E2933]">{row.buyerName}</p>
          <p className="text-xs text-[#64748B]">
            {row.buyerLocation ?? t("notProvided")}
          </p>
        </div>
      ),
    },
    {
      key: "requestedQty",
      header: t("table.demandQty"),
      align: "right",
      render: (row) => (
        <span className="font-semibold tabular-nums">
          {formatNumber(row.requestedQuantityKg, locale)} {t("statuses.KG")}
        </span>
      ),
    },
    {
      key: "yourSupply",
      header: t("table.yourSupply"),
      align: "right",
      render: (row) => (
        <span className="tabular-nums text-[#174B35]">
          {formatNumber(row.farmerMatchingSupplyKg, locale)} {t("statuses.KG")}
        </span>
      ),
    },
    {
      key: "supplyGap",
      header: t("table.supplyGap"),
      align: "right",
      render: (row) => (
        <FarmerStatusBadge tone={row.supplyGapKg > 0 ? "warning" : "success"}>
          {formatNumber(row.supplyGapKg, locale)} {t("statuses.KG")}
        </FarmerStatusBadge>
      ),
    },
    {
      key: "targetPrice",
      header: t("table.buyerTarget"),
      align: "right",
      render: (row) =>
        row.targetPricePerUnit !== null ? (
          <span className="font-medium text-[#1E2933] tabular-nums">
            {formatInr(row.targetPricePerUnit, locale)}/{t("statuses.KG")}
          </span>
        ) : (
          <span className="text-xs text-[#64748B]">{t("notProvided")}</span>
        ),
    },
    {
      key: "requiredBy",
      header: t("table.requiredBy"),
      render: (row) => (
        <span className="text-xs text-[#64748B]">
          {formatShortDate(row.requiredBy, locale)}
        </span>
      ),
    },
  ];

  const resetFilters = () => {
    setSearch("");
    setCropFilter("ALL");
    setFromDate("");
    setToDate("");
  };

  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("intelDemand.title")}
            description={t("intelDemand.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("intel.title"), href: "/farmer/intelligence" },
              { label: t("intelDemand.title") },
            ]}
          />

          <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("intelDemand.openReqCard")}
              value={formatNumber(filtered.length, locale, 0)}
              icon={Store}
            />
            <FarmerKpiCard
              label={t("intelDemand.totalReqQtyCard")}
              value={`${formatNumber(metrics.totalRequested, locale)} ${t("statuses.KG")}`}
              icon={Package}
            />
            <FarmerKpiCard
              label={t("intelDemand.matchingSupplyCard")}
              value={`${formatNumber(metrics.matchingSupply, locale)} ${t("statuses.KG")}`}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={t("intelDemand.unmetGapCard")}
              value={`${formatNumber(metrics.totalGap, locale)} ${t("statuses.KG")}`}
              icon={AlertCircle}
            />
          </div>

          <Stage3FilterBar
            searchValue={search}
            onSearchChange={setSearch}
            searchPlaceholder={t("intelDemand.searchPlaceholder")}
            shownCount={filtered.length}
            totalCount={requirements.length}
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
                <div className="md:col-span-2">
                  <FarmerInput
                    type="date"
                    label={t("filters.fromDate")}
                    value={fromDate}
                    onChange={(e) => setFromDate(e.target.value)}
                  />
                </div>
                <div className="md:col-span-2">
                  <FarmerInput
                    type="date"
                    label={t("filters.toDate")}
                    value={toDate}
                    onChange={(e) => setToDate(e.target.value)}
                  />
                </div>
              </>
            }
          />

          <div className="mb-6">
            <FarmerInfoCard title={t("intelDemand.cropGapChartTitle")}>
              <InteractiveComparisonChart
                data={chartData}
                primaryLabel={t("table.demandQty")}
                secondaryLabel={t("table.yourSupply")}
                unitSuffix={` ${t("statuses.KG")}`}
                emptyLabel={t("intelDemand.cropGapChartEmpty")}
              />
            </FarmerInfoCard>
          </div>

          <FarmerInfoCard title={t("intelDemand.requirementsTableTitle")}>
            <FarmerDataTable
              columns={columns}
              rows={filtered}
              getRowKey={(r) => r.requirementId}
              emptyTitle={t("intelDemand.emptyTitle")}
              emptySubtitle={t("intelDemand.emptySubtitle")}
            />
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
