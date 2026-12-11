"use client";

import { useMemo, useState } from "react";
import { AlertTriangle, CheckCircle2, Clock, Package, Plus } from "lucide-react";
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
  formatNumber,
  formatUnitLabel,
  inDateRange,
  Stage3FilterBar,
  Stage3StatusBadge,
} from "@/components/farmer/Stage3Helpers";
import {
  formatShortDate,
  type FarmerSupplyItem,
} from "@/lib/farmerPortalApi";

export default function FarmerDashboardSupplyPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerDashboardData();

  const [search, setSearch] = useState("");
  const [cropFilter, setCropFilter] = useState("ALL");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const supplies = useMemo(() => data?.supplies ?? [], [data]);

  const cropOptions = useMemo(
    () => Array.from(new Set(supplies.map((s) => s.productName))).sort(),
    [supplies]
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return supplies.filter((item) => {
      const effectiveStatus = item.expired ? "EXPIRED" : item.status;
      if (cropFilter !== "ALL" && item.productName !== cropFilter) return false;
      if (statusFilter !== "ALL" && effectiveStatus !== statusFilter) return false;
      if (!inDateRange(item.availableFrom, fromDate, toDate)) return false;
      if (!q) return true;
      return (
        item.productName.toLowerCase().includes(q) ||
        (item.location ?? "").toLowerCase().includes(q) ||
        (item.category ?? "").toLowerCase().includes(q)
      );
    });
  }, [supplies, search, cropFilter, statusFilter, fromDate, toDate]);

  const statusChartItems = useMemo(() => {
    const buckets: Record<string, { count: number; qty: number }> = {};
    for (const s of supplies) {
      const key = s.expired ? "EXPIRED" : s.status;
      if (!buckets[key]) buckets[key] = { count: 0, qty: 0 };
      buckets[key].count += 1;
      buckets[key].qty += s.quantityAvailable;
    }
    return Object.entries(buckets).map(([status, agg]) => ({
      label: t(`statuses.${status}`),
      value: agg.qty,
      count: agg.count,
      toneClass:
        status === "EXPIRED" || status === "CANCELLED"
          ? "bg-rose-500"
          : status === "RESERVED" || status === "PARTIALLY_ALLOCATED"
            ? "bg-amber-500"
            : "bg-[#168653]",
    }));
  }, [supplies, t]);

  const columns: TableColumn<FarmerSupplyItem>[] = [
    {
      key: "crop",
      header: t("table.crop"),
      render: (row) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{row.productName}</p>
          <p className="text-xs text-[#64748B]">
            {row.location ?? t("notProvided")} · {t("table.quality")} {row.quality}
          </p>
        </div>
      ),
    },
    {
      key: "available",
      header: t("table.available"),
      align: "right",
      render: (row) => (
        <span className="font-semibold tabular-nums">
          {formatNumber(row.unreservedQuantity, locale)} /{" "}
          {formatNumber(row.quantityAvailable, locale)} {formatUnitLabel(row.unit, t)}
        </span>
      ),
    },
    {
      key: "price",
      header: t("table.price"),
      align: "right",
      render: (row) => (
        <span className="font-semibold text-[#174B35] tabular-nums">
          ₹{formatNumber(row.expectedPricePerUnit, locale)}/{formatUnitLabel(row.unit, t)}
        </span>
      ),
    },
    {
      key: "validUntil",
      header: t("table.validUntil"),
      render: (row) => (
        <span className="text-xs text-[#64748B]">
          {formatShortDate(row.availableUntil ?? row.availableFrom, locale)}
        </span>
      ),
    },
    {
      key: "verification",
      header: t("table.verification"),
      render: (row) => <Stage3StatusBadge status={row.verificationStatus} />,
    },
    {
      key: "status",
      header: t("table.status"),
      render: (row) => (
        <Stage3StatusBadge status={row.expired ? "EXPIRED" : row.status} />
      ),
    },
  ];

  const resetFilters = () => {
    setSearch("");
    setCropFilter("ALL");
    setStatusFilter("ALL");
    setFromDate("");
    setToDate("");
  };

  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("supplySub.title")}
            description={t("supplySub.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("supplySub.title") },
            ]}
            actions={
              <>
                <FarmerButton href="/farmer/supply" variant="secondary">
                  {t("actions.openSupplyModule")}
                </FarmerButton>
                <FarmerButton href="/farmer/supply/add" variant="primary">
                  <Plus className="h-4 w-4" />
                  {t("actions.addSupply")}
                </FarmerButton>
              </>
            }
          />

          <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("supplySub.totalListingsCard")}
              value={formatNumber(data.supplySummary.totalListings, locale, 0)}
              icon={Package}
            />
            <FarmerKpiCard
              label={t("supplySub.activeListingsCard")}
              value={formatNumber(data.supplySummary.activeListings, locale, 0)}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={t("supplySub.expiredListingsCard")}
              value={formatNumber(data.supplySummary.expiredListings, locale, 0)}
              icon={AlertTriangle}
            />
            <FarmerKpiCard
              label={t("supplySub.pendingVerificationCard")}
              value={formatNumber(data.supplySummary.pendingVerificationCount, locale, 0)}
              icon={Clock}
            />
          </div>

          <div className="mb-6">
            <FarmerInfoCard title={t("supplySub.statusDistTitle")}>
              <HorizontalBreakdownChart
                items={statusChartItems}
                emptyLabel={t("supplySub.statusDistEmpty")}
                valueFormatter={(val) =>
                  `${formatNumber(val, locale)} ${t("statuses.KG")}`
                }
              />
            </FarmerInfoCard>
          </div>

          <Stage3FilterBar
            searchValue={search}
            onSearchChange={setSearch}
            searchPlaceholder={t("supplySub.searchPlaceholder")}
            shownCount={filtered.length}
            totalCount={supplies.length}
            onReset={resetFilters}
            extraControls={
              <>
                <div className="md:col-span-2">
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
                  <FarmerSelect
                    label={t("table.status")}
                    value={statusFilter}
                    onChange={(e) => setStatusFilter(e.target.value)}
                  >
                    <option value="ALL">{t("filters.allStatuses")}</option>
                    <option value="AVAILABLE">{t("statuses.AVAILABLE")}</option>
                    <option value="RESERVED">{t("statuses.RESERVED")}</option>
                    <option value="PARTIALLY_ALLOCATED">
                      {t("statuses.PARTIALLY_ALLOCATED")}
                    </option>
                    <option value="SOLD">{t("statuses.SOLD")}</option>
                    <option value="EXPIRED">{t("statuses.EXPIRED")}</option>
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

          <FarmerInfoCard title={t("supplySub.recentListingsTitle")}>
            <FarmerDataTable
              columns={columns}
              rows={filtered}
              getRowKey={(row) => row.id}
              emptyTitle={t("supplySub.emptyTitle")}
              emptySubtitle={t("supplySub.emptySubtitle")}
            />
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
