"use client";

import { useMemo, useState } from "react";
import { AlertTriangle, BarChart3, CheckCircle2, Package, Plus } from "lucide-react";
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
  useFarmerIntelligenceData,
} from "@/components/farmer/FarmerPortalGate";
import {
  HorizontalBreakdownChart,
  InteractiveComparisonChart,
} from "@/components/farmer/FarmerCharts";
import {
  formatNumber,
  formatUnitLabel,
  inDateRange,
  Stage3FilterBar,
  Stage3StatusBadge,
} from "@/components/farmer/Stage3Helpers";
import { formatShortDate, type FarmerSupplyItem } from "@/lib/farmerPortalApi";

export default function IntelligenceSupplyPage() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const intel = useFarmerIntelligenceData();
  const dash = useFarmerDashboardData();

  const [search, setSearch] = useState("");
  const [cropFilter, setCropFilter] = useState("ALL");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [fromDate, setFromDate] = useState("");
  const [toDate, setToDate] = useState("");

  const supplies = useMemo(() => dash.data?.supplies ?? [], [dash.data]);
  const cropOptions = useMemo(
    () => Array.from(new Set(supplies.map((s) => s.productName))).sort(),
    [supplies]
  );

  const filteredSupplies = useMemo(() => {
    const q = search.trim().toLowerCase();
    return supplies.filter((s) => {
      const effectiveStatus = s.expired ? "EXPIRED" : s.status;
      if (cropFilter !== "ALL" && s.productName !== cropFilter) return false;
      if (statusFilter !== "ALL" && effectiveStatus !== statusFilter) return false;
      if (!inDateRange(s.availableFrom, fromDate, toDate)) return false;
      if (!q) return true;
      return (
        s.productName.toLowerCase().includes(q) ||
        (s.location ?? "").toLowerCase().includes(q)
      );
    });
  }, [supplies, search, cropFilter, statusFilter, fromDate, toDate]);

  const totals = useMemo(() => {
    let listedKg = 0;
    let availableKg = 0;
    let committedKg = 0;
    let soldKg = 0;
    for (const s of filteredSupplies) {
      listedKg += s.quantityAvailable;
      availableKg += s.unreservedQuantity;
      committedKg += s.quantityReserved;
      if (s.status === "SOLD") soldKg += s.quantityAvailable;
    }
    return { listedKg, availableKg, committedKg, soldKg };
  }, [filteredSupplies]);

  const timelinePoints = useMemo(() => {
    const list = intel.data?.listingTimeline ?? [];
    return list
      .filter((pt) => inDateRange(pt.periodStart, fromDate, toDate))
      .map((pt) => ({
        label: pt.periodLabel,
        primaryValue: pt.listedKg,
        secondaryValue: pt.soldKg,
        meta: `${pt.listingsCount} ${t("table.listings")}`,
      }));
  }, [intel.data, fromDate, toDate, t]);

  const statusItems = useMemo(() => {
    return (intel.data?.statusDistribution ?? []).map((b) => ({
      label: t(`statuses.${b.status}`),
      value: b.quantityKg,
      count: b.count,
      toneClass: b.status === "CANCELLED" ? "bg-rose-500" : "bg-[#168653]",
    }));
  }, [intel.data, t]);

  const readinessList = useMemo(
    () => filteredSupplies.filter((s) => s.expired || s.imageCount === 0),
    [filteredSupplies]
  );

  const readinessCols: TableColumn<FarmerSupplyItem>[] = [
    {
      key: "crop",
      header: t("table.crop"),
      render: (row) => (
        <div>
          <p className="font-semibold text-[#1E2933]">{row.productName}</p>
          <p className="text-xs text-[#64748B]">
            #{row.id} · {formatShortDate(row.availableUntil ?? row.availableFrom, locale)}
          </p>
        </div>
      ),
    },
    {
      key: "quantity",
      header: t("table.quantity"),
      align: "right",
      render: (row) => (
        <span className="tabular-nums">
          {formatNumber(row.quantityAvailable, locale)} {formatUnitLabel(row.unit, t)}
        </span>
      ),
    },
    {
      key: "status",
      header: t("table.status"),
      render: (row) => (
        <div className="flex flex-wrap gap-1.5">
          {row.expired && (
            <FarmerStatusBadge tone="danger">
              {t("intelSupply.expiredBadge")}
            </FarmerStatusBadge>
          )}
          {row.imageCount === 0 && (
            <FarmerStatusBadge tone="warning">
              {t("intelSupply.missingPhotosBadge")}
            </FarmerStatusBadge>
          )}
          <Stage3StatusBadge status={row.status} />
        </div>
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
    <FarmerPortalGate
      loading={intel.loading || dash.loading}
      error={intel.error ?? dash.error}
      onRetry={() => {
        void intel.reload();
        void dash.reload();
      }}
    >
      {intel.data && dash.data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("intelSupply.title")}
            description={t("intelSupply.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("intel.title"), href: "/farmer/intelligence" },
              { label: t("intelSupply.title") },
            ]}
            actions={
              <FarmerButton href="/farmer/supply/add" variant="primary">
                <Plus className="h-4 w-4" />
                {t("actions.addSupply")}
              </FarmerButton>
            }
          />

          <div className="mb-6 grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FarmerKpiCard
              label={t("intelSupply.listedCard")}
              value={formatNumber(totals.listedKg, locale)}
              icon={Package}
            />
            <FarmerKpiCard
              label={t("intelSupply.availableCard")}
              value={formatNumber(totals.availableKg, locale)}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={t("intelSupply.committedCard")}
              value={formatNumber(totals.committedKg, locale)}
              icon={AlertTriangle}
            />
            <FarmerKpiCard
              label={t("intelSupply.soldCard")}
              value={formatNumber(totals.soldKg, locale)}
              icon={BarChart3}
            />
          </div>

          <Stage3FilterBar
            searchValue={search}
            onSearchChange={setSearch}
            shownCount={filteredSupplies.length}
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

          <div className="mb-6 grid grid-cols-1 gap-6 lg:grid-cols-2">
            <FarmerInfoCard title={t("intelSupply.timelineTitle")}>
              <InteractiveComparisonChart
                data={timelinePoints}
                primaryLabel={t("table.listed")}
                secondaryLabel={t("table.sold")}
                unitSuffix={` ${t("statuses.KG")}`}
                emptyLabel={t("intelSupply.timelineEmpty")}
              />
            </FarmerInfoCard>

            <FarmerInfoCard title={t("intelSupply.statusBreakdownTitle")}>
              <HorizontalBreakdownChart
                items={statusItems}
                emptyLabel={t("supplySub.statusDistEmpty")}
                valueFormatter={(v) => `${formatNumber(v, locale)} ${t("statuses.KG")}`}
              />
            </FarmerInfoCard>
          </div>

          <FarmerInfoCard
            title={t("intelSupply.actionableAlertsTitle")}
            subtitle={t("intelSupply.actionableAlertsSubtitle")}
            actions={
              <FarmerButton href="/farmer/supply" variant="secondary" size="sm">
                {t("actions.openSupplyModule")}
              </FarmerButton>
            }
          >
            <FarmerDataTable
              columns={readinessCols}
              rows={readinessList}
              getRowKey={(r) => r.id}
              emptyTitle={t("intelSupply.emptyTitle")}
              emptySubtitle={t("intelSupply.emptySubtitle")}
            />
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
