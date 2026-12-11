"use client";

import { useMemo, useState } from "react";
import { Download } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerDataTable,
  FarmerInfoCard,
  FarmerInput,
  FarmerPageHeader,
  FarmerSelect,
  FarmerStatusBadge,
  FarmerTabs,
  type TableColumn,
} from "@/components/farmer/FarmerUi";
import {
  FarmerPortalGate,
  useFarmerDashboardData,
  useFarmerIntelligenceData,
} from "@/components/farmer/FarmerPortalGate";
import {
  formatInr,
  formatNumber,
  formatUnitLabel,
  inDateRange,
  Stage3FilterBar,
  Stage3StatusBadge,
} from "@/components/farmer/Stage3Helpers";
import {
  exportRowsToCsv,
  formatShortDate,
  type CropPerformanceItem,
  type FarmerOrderItem,
  type FarmerSupplyItem,
  type SalesTrendBucket,
} from "@/lib/farmerPortalApi";

type ReportTab = "supply" | "crops" | "orders" | "sales" | "earnings";

export default function IntelligenceReportsPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const dash = useFarmerDashboardData();
  const intel = useFarmerIntelligenceData();

  const [activeTab, setActiveTab] = useState<ReportTab>("supply");
  const [search, setSearch] = useState("");
  const [cropFilter, setCropFilter] = useState("ALL");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const supplies = useMemo(() => dash.data?.supplies ?? [], [dash.data]);
  const orders = useMemo(() => dash.data?.orders ?? [], [dash.data]);
  const crops = useMemo(() => intel.data?.cropsSummary ?? [], [intel.data]);
  const salesBuckets = useMemo(
    () => intel.data?.earningsTrends.monthly ?? [],
    [intel.data]
  );

  const cropOptions = useMemo(() => {
    const names = new Set<string>();
    supplies.forEach((s) => names.add(s.productName));
    orders.forEach((o) => names.add(o.productName));
    crops.forEach((c) => names.add(c.productName));
    return Array.from(names).sort();
  }, [supplies, orders, crops]);

  const filteredSupplies = useMemo(() => {
    const q = search.trim().toLowerCase();
    return supplies.filter((s) => {
      if (cropFilter !== "ALL" && s.productName !== cropFilter) return false;
      if (!inDateRange(s.availableFrom, fromDate, toDate)) return false;
      if (!q) return true;
      return (
        s.productName.toLowerCase().includes(q) ||
        (s.location ?? "").toLowerCase().includes(q)
      );
    });
  }, [supplies, search, cropFilter, fromDate, toDate]);

  const filteredCrops = useMemo(() => {
    const q = search.trim().toLowerCase();
    return crops.filter((c) => {
      if (cropFilter !== "ALL" && c.productName !== cropFilter) return false;
      if (!q) return true;
      return c.productName.toLowerCase().includes(q);
    });
  }, [crops, search, cropFilter]);

  const filteredOrders = useMemo(() => {
    const q = search.trim().toLowerCase();
    return orders.filter((o) => {
      if (cropFilter !== "ALL" && o.productName !== cropFilter) return false;
      if (!inDateRange(o.placedAt, fromDate, toDate)) return false;
      if (!q) return true;
      return (
        o.orderNumber.toLowerCase().includes(q) ||
        o.productName.toLowerCase().includes(q) ||
        o.buyerName.toLowerCase().includes(q)
      );
    });
  }, [orders, search, cropFilter, fromDate, toDate]);

  const filteredSales = useMemo(() => {
    return salesBuckets.filter((b) => inDateRange(b.periodStart, fromDate, toDate));
  }, [salesBuckets, fromDate, toDate]);

  const filteredEarningsOrders = useMemo(() => {
    const q = search.trim().toLowerCase();
    return orders.filter((o) => {
      if (cropFilter !== "ALL" && o.productName !== cropFilter) return false;
      if (!inDateRange(o.deliveredAt ?? o.placedAt, fromDate, toDate)) return false;
      if (!q) return true;
      return (
        o.orderNumber.toLowerCase().includes(q) ||
        o.productName.toLowerCase().includes(q)
      );
    });
  }, [orders, search, cropFilter, fromDate, toDate]);

  const activeRowsCount =
    activeTab === "supply"
      ? filteredSupplies.length
      : activeTab === "crops"
        ? filteredCrops.length
        : activeTab === "orders"
          ? filteredOrders.length
          : activeTab === "sales"
            ? filteredSales.length
            : filteredEarningsOrders.length;

  const totalRowsCount =
    activeTab === "supply"
      ? supplies.length
      : activeTab === "crops"
        ? crops.length
        : activeTab === "orders"
          ? orders.length
          : activeTab === "sales"
            ? salesBuckets.length
            : orders.length;

  const handleExportCsv = () => {
    if (activeRowsCount === 0) return;

    if (activeTab === "supply") {
      exportRowsToCsv(
        "kisan-nexus-supply-report.csv",
        ["ID", "Produce", "Category", "Quantity", "Unreserved", "Unit", "Price", "Status", "Verification", "AvailableFrom", "Location"],
        filteredSupplies.map((s) => [
          s.id,
          s.productName,
          s.category,
          s.quantityAvailable,
          s.unreservedQuantity,
          s.unit,
          s.expectedPricePerUnit,
          s.expired ? "EXPIRED" : s.status,
          s.verificationStatus,
          s.availableFrom,
          s.location,
        ])
      );
      return;
    }

    if (activeTab === "crops") {
      exportRowsToCsv(
        "kisan-nexus-crop-performance.csv",
        ["Crop", "Category", "ListedKg", "AvailableKg", "CommittedKg", "SoldKg", "Listings", "Orders", "RealizedRevenue", "ConfirmedOrderValue"],
        filteredCrops.map((c) => [
          c.productName,
          c.category,
          c.listedKg,
          c.availableKg,
          c.committedKg,
          c.soldKg,
          c.listingsCount,
          c.ordersCount,
          c.realizedRevenue,
          c.confirmedOrderValue,
        ])
      );
      return;
    }

    if (activeTab === "orders") {
      exportRowsToCsv(
        "kisan-nexus-orders-report.csv",
        ["OrderNumber", "Produce", "Quantity", "Unit", "UnitPrice", "Amount", "Buyer", "Status", "PlacedAt"],
        filteredOrders.map((o) => [
          o.orderNumber,
          o.productName,
          o.quantity,
          o.unit,
          o.unitPrice,
          o.amount,
          o.buyerName,
          o.status,
          o.placedAt,
        ])
      );
      return;
    }

    if (activeTab === "sales") {
      exportRowsToCsv(
        "kisan-nexus-sales-trends.csv",
        ["Period", "PeriodStart", "OrdersCount", "OrderValue", "RealizedEarnings", "PendingReceivables"],
        filteredSales.map((b) => [
          b.periodLabel,
          b.periodStart,
          b.ordersCount,
          b.orderValue,
          b.realizedEarnings,
          b.pendingReceivables,
        ])
      );
      return;
    }

    exportRowsToCsv(
      "kisan-nexus-earnings-report.csv",
      ["OrderNumber", "Produce", "Buyer", "Amount", "Status", "RevenueType", "Date"],
      filteredEarningsOrders.map((o) => [
        o.orderNumber,
        o.productName,
        o.buyerName,
        o.amount,
        o.status,
        o.status === "DELIVERED"
          ? "REALIZED"
          : o.status === "CONFIRMED" ||
              o.status === "AGGREGATING" ||
              o.status === "DISPATCHED"
            ? "PENDING_RECEIVABLE"
            : "EXCLUDED",
        o.deliveredAt ?? o.placedAt,
      ])
    );
  };

  const resetFilters = () => {
    setSearch("");
    setCropFilter("ALL");
    setFromDate("");
    setToDate("");
  };

  const supplyCols: TableColumn<FarmerSupplyItem>[] = [
    { key: "crop", header: t("table.crop"), render: (r) => <span className="font-semibold">{r.productName}</span> },
    {
      key: "qty",
      header: t("table.available"),
      align: "right",
      render: (r) => `${formatNumber(r.unreservedQuantity, locale)} / ${formatNumber(r.quantityAvailable, locale)} ${formatUnitLabel(r.unit, t)}`,
    },
    { key: "price", header: t("table.price"), align: "right", render: (r) => `₹${formatNumber(r.expectedPricePerUnit, locale)}` },
    { key: "status", header: t("table.status"), render: (r) => <Stage3StatusBadge status={r.expired ? "EXPIRED" : r.status} /> },
  ];

  const cropCols: TableColumn<CropPerformanceItem>[] = [
    { key: "crop", header: t("table.crop"), render: (r) => <span className="font-semibold">{r.productName}</span> },
    { key: "listed", header: t("table.listed"), align: "right", render: (r) => `${formatNumber(r.listedKg, locale)} ${t("statuses.KG")}` },
    { key: "sold", header: t("table.sold"), align: "right", render: (r) => `${formatNumber(r.soldKg, locale)} ${t("statuses.KG")}` },
    { key: "rev", header: t("table.revenue"), align: "right", render: (r) => formatInr(r.realizedRevenue, locale) },
  ];

  const orderCols: TableColumn<FarmerOrderItem>[] = [
    { key: "ref", header: t("table.orderRef"), render: (r) => <span className="font-semibold">{r.orderNumber}</span> },
    { key: "crop", header: t("table.crop"), render: (r) => r.productName },
    { key: "buyer", header: t("table.buyer"), render: (r) => r.buyerName },
    { key: "amt", header: t("table.amount"), align: "right", render: (r) => formatInr(r.amount, locale) },
    { key: "status", header: t("table.status"), render: (r) => <Stage3StatusBadge status={r.status} /> },
  ];

  const salesCols: TableColumn<SalesTrendBucket>[] = [
    { key: "period", header: t("table.period"), render: (r) => <span className="font-semibold">{r.periodLabel}</span> },
    { key: "orders", header: t("table.orders"), align: "right", render: (r) => formatNumber(r.ordersCount, locale, 0) },
    { key: "val", header: t("table.orderValue"), align: "right", render: (r) => formatInr(r.orderValue, locale) },
    { key: "real", header: t("intelSales.realizedSeries"), align: "right", render: (r) => formatInr(r.realizedEarnings, locale) },
  ];

  const earningsCols: TableColumn<FarmerOrderItem>[] = [
    { key: "ref", header: t("table.orderRef"), render: (r) => <span className="font-semibold">{r.orderNumber}</span> },
    { key: "crop", header: t("table.crop"), render: (r) => r.productName },
    { key: "amt", header: t("table.amount"), align: "right", render: (r) => formatInr(r.amount, locale) },
    { key: "date", header: t("table.date"), render: (r) => formatShortDate(r.deliveredAt ?? r.placedAt, locale) },
    { key: "status", header: t("table.status"), render: (r) => <Stage3StatusBadge status={r.status} /> },
  ];

  return (
    <FarmerPortalGate
      loading={dash.loading || intel.loading}
      error={dash.error ?? intel.error}
      onRetry={() => {
        void dash.reload();
        void intel.reload();
      }}
    >
      {dash.data && intel.data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("intelReports.title")}
            description={t("intelReports.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("intel.title"), href: "/farmer/intelligence" },
              { label: t("intelReports.title") },
            ]}
            actions={
              <FarmerButton
                variant="primary"
                disabled={activeRowsCount === 0}
                onClick={handleExportCsv}
              >
                <Download className="h-4 w-4" />
                {t("intelReports.exportCsv")}
              </FarmerButton>
            }
          />

          <div className="mb-6 flex flex-wrap items-center justify-between gap-3">
            <FarmerTabs
              tabs={[
                { key: "supply", label: t("intelReports.tabSupply") },
                { key: "crops", label: t("intelReports.tabCrops") },
                { key: "orders", label: t("intelReports.tabOrders") },
                { key: "sales", label: t("intelReports.tabSales") },
                { key: "earnings", label: t("intelReports.tabEarnings") },
              ]}
              activeKey={activeTab}
              onChange={(k) => setActiveTab(k as ReportTab)}
            />
            <FarmerStatusBadge tone="neutral">
              {t("intelReports.rowsCount", { count: activeRowsCount })}
            </FarmerStatusBadge>
          </div>

          <Stage3FilterBar
            searchValue={activeTab === "sales" ? undefined : search}
            onSearchChange={activeTab === "sales" ? undefined : setSearch}
            shownCount={activeRowsCount}
            totalCount={totalRowsCount}
            onReset={resetFilters}
            extraControls={
              <>
                {activeTab !== "sales" && (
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
                )}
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

          <FarmerInfoCard
            subtitle={
              activeRowsCount === 0 ? t("intelReports.exportEmptyNote") : undefined
            }
          >
            {activeTab === "supply" && (
              <FarmerDataTable
                columns={supplyCols}
                rows={filteredSupplies}
                getRowKey={(r) => r.id}
                emptyTitle={t("intelReports.emptyTitle")}
                emptySubtitle={t("intelReports.emptySubtitle")}
              />
            )}
            {activeTab === "crops" && (
              <FarmerDataTable
                columns={cropCols}
                rows={filteredCrops}
                getRowKey={(r) => r.productName}
                emptyTitle={t("intelReports.emptyTitle")}
                emptySubtitle={t("intelReports.emptySubtitle")}
              />
            )}
            {activeTab === "orders" && (
              <FarmerDataTable
                columns={orderCols}
                rows={filteredOrders}
                getRowKey={(r) => `${r.orderId}-${r.productName}-${r.placedAt}`}
                emptyTitle={t("intelReports.emptyTitle")}
                emptySubtitle={t("intelReports.emptySubtitle")}
              />
            )}
            {activeTab === "sales" && (
              <FarmerDataTable
                columns={salesCols}
                rows={filteredSales}
                getRowKey={(r) => r.periodStart}
                emptyTitle={t("intelReports.emptyTitle")}
                emptySubtitle={t("intelReports.emptySubtitle")}
              />
            )}
            {activeTab === "earnings" && (
              <FarmerDataTable
                columns={earningsCols}
                rows={filteredEarningsOrders}
                getRowKey={(r) => `${r.orderId}-${r.productName}-${r.placedAt}`}
                emptyTitle={t("intelReports.emptyTitle")}
                emptySubtitle={t("intelReports.emptySubtitle")}
              />
            )}
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
