"use client";

import { useMemo, useState } from "react";
import {
  CheckCircle2,
  Clock,
  FileSpreadsheet,
  IndianRupee,
  Wallet,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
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
  useFarmerDashboardData,
} from "@/components/farmer/FarmerPortalGate";
import { InteractiveComparisonChart } from "@/components/farmer/FarmerCharts";
import {
  formatInr,
  formatNumber,
  formatUnitLabel,
  inDateRange,
  Stage3FilterBar,
  Stage3StatusBadge,
} from "@/components/farmer/Stage3Helpers";
import {
  formatShortDate,
  type FarmerOrderItem,
} from "@/lib/farmerPortalApi";

export default function FarmerDashboardEarningsPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerDashboardData();

  const [search, setSearch] = useState("");
  const [cropFilter, setCropFilter] = useState("ALL");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const orders = useMemo(() => data?.orders ?? [], [data]);

  const cropOptions = useMemo(
    () => Array.from(new Set(orders.map((o) => o.productName))).sort(),
    [orders]
  );

  const filteredOrders = useMemo(() => {
    const q = search.trim().toLowerCase();
    return orders.filter((ord) => {
      if (cropFilter !== "ALL" && ord.productName !== cropFilter) return false;
      const dateRef = ord.deliveredAt ?? ord.placedAt;
      if (!inDateRange(dateRef, fromDate, toDate)) return false;
      if (!q) return true;
      return (
        ord.orderNumber.toLowerCase().includes(q) ||
        ord.productName.toLowerCase().includes(q) ||
        ord.buyerName.toLowerCase().includes(q)
      );
    });
  }, [orders, search, cropFilter, fromDate, toDate]);

  const filteredTrend = useMemo(() => {
    const points = data?.earningsSummary.trendPoints ?? [];
    return points
      .filter((pt) => inDateRange(pt.periodDate, fromDate, toDate))
      .map((pt) => ({
        label: pt.periodLabel,
        primaryValue: pt.realizedEarnings,
        secondaryValue: pt.pendingReceivables,
        meta: `${pt.ordersCount} ${t("table.orders")}`,
      }));
  }, [data, fromDate, toDate, t]);

  const columns: TableColumn<FarmerOrderItem>[] = [
    {
      key: "orderRef",
      header: t("table.orderRef"),
      render: (row) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{row.orderNumber}</p>
          <p className="text-xs text-[#64748B]">
            {formatShortDate(row.deliveredAt ?? row.placedAt, locale)}
          </p>
        </div>
      ),
    },
    {
      key: "crop",
      header: t("table.crop"),
      render: (row) => (
        <span>
          {row.productName} ({formatNumber(row.quantity, locale)}{" "}
          {formatUnitLabel(row.unit, t)})
        </span>
      ),
    },
    {
      key: "buyer",
      header: t("table.buyer"),
      render: (row) => row.buyerName,
    },
    {
      key: "amount",
      header: t("table.amount"),
      align: "right",
      render: (row) => (
        <span className="font-semibold text-[#174B35] tabular-nums">
          {formatInr(row.amount, locale)}
        </span>
      ),
    },
    {
      key: "status",
      header: t("table.status"),
      render: (row) => <Stage3StatusBadge status={row.status} />,
    },
    {
      key: "classification",
      header: t("table.revenue"),
      render: (row) => {
        if (row.status === "DELIVERED") {
          return (
            <FarmerStatusBadge tone="success">
              {t("earningsSub.deliveredCredit")}
            </FarmerStatusBadge>
          );
        }
        if (
          row.status === "CONFIRMED" ||
          row.status === "AGGREGATING" ||
          row.status === "DISPATCHED"
        ) {
          return (
            <FarmerStatusBadge tone="warning">
              {t("earningsSub.receivableOrder")}
            </FarmerStatusBadge>
          );
        }
        return (
          <FarmerStatusBadge tone="neutral">
            {t("earningsSub.pendingOrderExcluded")}
          </FarmerStatusBadge>
        );
      },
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
            title={t("earningsSub.title")}
            description={t("earningsSub.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("earningsSub.title") },
            ]}
            actions={
              <FarmerButton href="/farmer/intelligence/reports" variant="secondary">
                <FileSpreadsheet className="h-4 w-4" />
                {t("actions.viewReports")}
              </FarmerButton>
            }
          />

          <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("earningsSub.realizedCard")}
              value={formatInr(data.earningsSummary.realizedEarnings, locale)}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={t("earningsSub.receivablesCard")}
              value={formatInr(data.earningsSummary.pendingReceivables, locale)}
              icon={Clock}
            />
            <FarmerKpiCard
              label={t("earningsSub.confirmedCard")}
              value={formatInr(data.earningsSummary.confirmedOrderValue, locale)}
              icon={IndianRupee}
            />
            <FarmerKpiCard
              label={t("earningsSub.settlementCardTitle")}
              value={formatInr(
                data.earningsSummary.completedSettlementsAmount,
                locale
              )}
              subtext={t("earningsSub.settlementAmount", {
                amount: formatNumber(
                  data.earningsSummary.completedSettlementsAmount,
                  locale,
                  0
                ),
              })}
              icon={Wallet}
            />
          </div>

          <div className="mb-6 rounded-2xl border border-[#168653]/20 bg-[#EAF7EF]/55 px-4 py-3 text-xs text-[#174B35]">
            <p className="font-medium">{t("overview.earningsHonestNote")}</p>
            {!data.earningsSummary.settlementsSupported && (
              <p className="mt-1">{t("earningsSub.settlementUnsupported")}</p>
            )}
          </div>

          <div className="mb-6">
            <FarmerInfoCard title={t("earningsSub.trendChartTitle")}>
              <InteractiveComparisonChart
                data={filteredTrend}
                primaryLabel={t("earningsSub.realizedCard")}
                secondaryLabel={t("earningsSub.receivablesCard")}
                unitPrefix="₹"
                emptyLabel={t("earningsSub.trendChartEmpty")}
              />
            </FarmerInfoCard>
          </div>

          <Stage3FilterBar
            searchValue={search}
            onSearchChange={setSearch}
            shownCount={filteredOrders.length}
            totalCount={orders.length}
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

          <FarmerInfoCard title={t("earningsSub.recentCreditsTitle")}>
            <FarmerDataTable
              columns={columns}
              rows={filteredOrders}
              getRowKey={(row) => `${row.orderId}-${row.productName}-${row.placedAt}`}
              emptyTitle={t("earningsSub.emptyTitle")}
              emptySubtitle={t("earningsSub.emptySubtitle")}
            />
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
