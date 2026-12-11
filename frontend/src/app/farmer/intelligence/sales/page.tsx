"use client";

import { useMemo, useState } from "react";
import { CheckCircle2, Clock, IndianRupee, ShoppingBag } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerDataTable,
  FarmerInfoCard,
  FarmerInput,
  FarmerKpiCard,
  FarmerPageHeader,
  FarmerTabs,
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
import type { SalesTrendBucket } from "@/lib/farmerPortalApi";

type Granularity = "weekly" | "monthly" | "yearly";

export default function IntelligenceSalesPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerIntelligenceData();

  const [granularity, setGranularity] = useState<Granularity>("monthly");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const rawBuckets = useMemo(() => {
    if (!data) return [];
    return data.earningsTrends[granularity] ?? [];
  }, [data, granularity]);

  const filtered = useMemo(() => {
    return rawBuckets.filter((b) => inDateRange(b.periodStart, fromDate, toDate));
  }, [rawBuckets, fromDate, toDate]);

  const summary = useMemo(() => {
    let orderValue = 0;
    let realized = 0;
    let receivables = 0;
    let ordersCount = 0;
    for (const b of filtered) {
      orderValue += b.orderValue;
      realized += b.realizedEarnings;
      receivables += b.pendingReceivables;
      ordersCount += b.ordersCount;
    }
    return { orderValue, realized, receivables, ordersCount };
  }, [filtered]);

  const chartData = filtered.map((b) => ({
    label: b.periodLabel,
    primaryValue: b.realizedEarnings,
    secondaryValue: b.pendingReceivables,
    meta: `${b.ordersCount} ${t("table.orders")}`,
  }));

  const columns: TableColumn<SalesTrendBucket>[] = [
    {
      key: "period",
      header: t("table.period"),
      render: (row) => (
        <span className="font-semibold text-[#1E2933]">{row.periodLabel}</span>
      ),
    },
    {
      key: "ordersCount",
      header: t("table.orders"),
      align: "right",
      render: (row) => (
        <span className="tabular-nums">{formatNumber(row.ordersCount, locale, 0)}</span>
      ),
    },
    {
      key: "orderValue",
      header: t("table.orderValue"),
      align: "right",
      render: (row) => (
        <span className="tabular-nums">{formatInr(row.orderValue, locale)}</span>
      ),
    },
    {
      key: "realized",
      header: t("intelSales.realizedSeries"),
      align: "right",
      render: (row) => (
        <span className="font-semibold text-[#174B35] tabular-nums">
          {formatInr(row.realizedEarnings, locale)}
        </span>
      ),
    },
    {
      key: "receivables",
      header: t("intelSales.receivablesSeries"),
      align: "right",
      render: (row) => (
        <span className="font-medium text-amber-800 tabular-nums">
          {formatInr(row.pendingReceivables, locale)}
        </span>
      ),
    },
  ];

  const resetFilters = () => {
    setFromDate("");
    setToDate("");
  };

  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("intelSales.title")}
            description={t("intelSales.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("intel.title"), href: "/farmer/intelligence" },
              { label: t("intelSales.title") },
            ]}
            actions={
              <FarmerTabs
                tabs={[
                  { key: "weekly", label: t("intelSales.weekly") },
                  { key: "monthly", label: t("intelSales.monthly") },
                  { key: "yearly", label: t("intelSales.yearly") },
                ]}
                activeKey={granularity}
                onChange={(key) => setGranularity(key as Granularity)}
              />
            }
          />

          <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("intelSales.totalOrderValueCard")}
              value={formatInr(summary.orderValue, locale)}
              icon={IndianRupee}
            />
            <FarmerKpiCard
              label={t("intelSales.totalRealizedCard")}
              value={formatInr(summary.realized, locale)}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={t("intelSales.totalReceivablesCard")}
              value={formatInr(summary.receivables, locale)}
              icon={Clock}
            />
            <FarmerKpiCard
              label={t("intelSales.ordersInPeriodCard")}
              value={formatNumber(summary.ordersCount, locale, 0)}
              icon={ShoppingBag}
            />
          </div>

          <Stage3FilterBar
            shownCount={filtered.length}
            totalCount={rawBuckets.length}
            onReset={resetFilters}
            extraControls={
              <>
                <div className="md:col-span-3">
                  <FarmerInput
                    type="date"
                    label={t("filters.fromDate")}
                    value={fromDate}
                    onChange={(e) => setFromDate(e.target.value)}
                  />
                </div>
                <div className="md:col-span-3">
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
            <FarmerInfoCard title={t("intelSales.chartTitle")}>
              <InteractiveComparisonChart
                data={chartData}
                primaryLabel={t("intelSales.realizedSeries")}
                secondaryLabel={t("intelSales.receivablesSeries")}
                unitPrefix="₹"
                emptyLabel={t("intelSales.chartEmpty")}
              />
            </FarmerInfoCard>
          </div>

          <FarmerInfoCard title={t("intelSales.summaryTableTitle")}>
            <FarmerDataTable
              columns={columns}
              rows={filtered}
              getRowKey={(r) => `${granularity}-${r.periodStart}`}
              emptyTitle={t("intelSales.emptyTitle")}
              emptySubtitle={t("intelSales.emptySubtitle")}
            />
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
