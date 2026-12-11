"use client";

import { useMemo, useState } from "react";
import { CheckCircle2, Clock, ShoppingBag, Truck, XCircle } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerDataTable,
  FarmerInfoCard,
  FarmerInput,
  FarmerKpiCard,
  FarmerPageHeader,
  FarmerSelect,
  type TableColumn,
} from "@/components/farmer/FarmerUi";
import {
  FarmerPortalGate,
  useFarmerDashboardData,
} from "@/components/farmer/FarmerPortalGate";
import { HorizontalBreakdownChart } from "@/components/farmer/FarmerCharts";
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

export default function FarmerDashboardOrdersPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerDashboardData();

  const [search, setSearch] = useState("");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const orders = useMemo(() => data?.orders ?? [], [data]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return orders.filter((ord) => {
      if (statusFilter !== "ALL" && ord.status !== statusFilter) return false;
      if (!inDateRange(ord.placedAt, fromDate, toDate)) return false;
      if (!q) return true;
      return (
        ord.orderNumber.toLowerCase().includes(q) ||
        ord.productName.toLowerCase().includes(q) ||
        ord.buyerName.toLowerCase().includes(q) ||
        ord.deliveryLocation.toLowerCase().includes(q)
      );
    });
  }, [orders, search, statusFilter, fromDate, toDate]);

  const statusChartItems = useMemo(() => {
    const counts: Record<string, { count: number; amount: number }> = {};
    for (const o of orders) {
      if (!counts[o.status]) counts[o.status] = { count: 0, amount: 0 };
      counts[o.status].count += 1;
      counts[o.status].amount += o.amount;
    }
    return Object.entries(counts).map(([st, agg]) => ({
      label: t(`statuses.${st}`),
      value: agg.amount,
      count: agg.count,
      toneClass:
        st === "CANCELLED"
          ? "bg-rose-500"
          : st === "DELIVERED"
            ? "bg-[#168653]"
            : "bg-amber-500",
    }));
  }, [orders, t]);

  const columns: TableColumn<FarmerOrderItem>[] = [
    {
      key: "orderRef",
      header: t("table.orderRef"),
      render: (row) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{row.orderNumber}</p>
          <p className="text-xs text-[#64748B]">
            {formatShortDate(row.placedAt, locale)}
          </p>
        </div>
      ),
    },
    {
      key: "crop",
      header: t("table.crop"),
      render: (row) => (
        <div>
          <p className="font-medium text-[#1E2933]">{row.productName}</p>
          <p className="text-xs text-[#64748B]">
            {formatNumber(row.quantity, locale)} {formatUnitLabel(row.unit, t)} ·{" "}
            {t("table.quality")} {row.quality}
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
          <p className="text-xs text-[#64748B]">{row.deliveryLocation}</p>
        </div>
      ),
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
  ];

  const resetFilters = () => {
    setSearch("");
    setStatusFilter("ALL");
    setFromDate("");
    setToDate("");
  };

  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("ordersSub.title")}
            description={t("ordersSub.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("ordersSub.title") },
            ]}
            actions={
              <FarmerButton href="/farmer/orders" variant="secondary">
                <ShoppingBag className="h-4 w-4" />
                {t("actions.openOrdersModule")}
              </FarmerButton>
            }
          />

          <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("ordersSub.pendingCard")}
              value={formatNumber(data.orderSummary.pendingOrders, locale, 0)}
              icon={Clock}
            />
            <FarmerKpiCard
              label={t("ordersSub.inProgressCard")}
              value={formatNumber(
                data.orderSummary.confirmedOrders +
                  data.orderSummary.inProgressOrders,
                locale,
                0
              )}
              icon={Truck}
            />
            <FarmerKpiCard
              label={t("ordersSub.deliveredCard")}
              value={formatNumber(data.orderSummary.deliveredOrders, locale, 0)}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={t("ordersSub.cancelledCard")}
              value={formatNumber(data.orderSummary.cancelledOrders, locale, 0)}
              icon={XCircle}
            />
          </div>

          <div className="mb-6">
            <FarmerInfoCard title={t("ordersSub.statusChartTitle")}>
              <HorizontalBreakdownChart
                items={statusChartItems}
                emptyLabel={t("ordersSub.statusChartEmpty")}
                valueFormatter={(val) => formatInr(val, locale)}
              />
            </FarmerInfoCard>
          </div>

          <Stage3FilterBar
            searchValue={search}
            onSearchChange={setSearch}
            searchPlaceholder={t("ordersSub.searchPlaceholder")}
            shownCount={filtered.length}
            totalCount={orders.length}
            onReset={resetFilters}
            extraControls={
              <>
                <div className="md:col-span-4">
                  <FarmerSelect
                    label={t("table.status")}
                    value={statusFilter}
                    onChange={(e) => setStatusFilter(e.target.value)}
                  >
                    <option value="ALL">{t("filters.allStatuses")}</option>
                    <option value="PENDING">{t("statuses.PENDING")}</option>
                    <option value="CONFIRMED">{t("statuses.CONFIRMED")}</option>
                    <option value="AGGREGATING">{t("statuses.AGGREGATING")}</option>
                    <option value="DISPATCHED">{t("statuses.DISPATCHED")}</option>
                    <option value="DELIVERED">{t("statuses.DELIVERED")}</option>
                    <option value="CANCELLED">{t("statuses.CANCELLED")}</option>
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

          <FarmerInfoCard title={t("ordersSub.ordersTableTitle")}>
            <FarmerDataTable
              columns={columns}
              rows={filtered}
              getRowKey={(row) => `${row.orderId}-${row.productName}-${row.placedAt}`}
              emptyTitle={t("ordersSub.emptyTitle")}
              emptySubtitle={t("ordersSub.emptySubtitle")}
            />
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
