"use client";

import Link from "next/link";
import { useCallback, useEffect, useMemo, useState } from "react";
import {
  AlertTriangle,
  Camera,
  CheckCircle2,
  Clock,
  Eye,
  PackageCheck,
  PauseCircle,
  PlayCircle,
  Plus,
  ShieldCheck,
  Sprout,
  Trash2,
  XCircle,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerConfirmDialog,
  FarmerEmptyState,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerKpiCard,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerSearchField,
  FarmerSelect,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import { SupplyEvidenceImageThumb, supplyStatusTone } from "@/components/farmer/SupplyTrustSignals";
import {
  deleteSupplyStage5,
  fetchSupplyPortalOverview,
  Stage5ApiError,
  transitionSupplyStatus,
  type FarmerSupplyPortalListResponse,
  type SupplyDetailDto,
} from "@/lib/farmerStage5Api";

const PAGE_SIZE = 8;

function formatDateLabel(value: string | null | undefined, fallback: string) {
  if (!value) return fallback;
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return value;
  return parsed.toLocaleDateString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

function formatDateTimeLabel(value: string | null | undefined, fallback: string) {
  if (!value) return fallback;
  const parsed = new Date(value);
  if (Number.isNaN(parsed.getTime())) return value;
  return parsed.toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export default function FarmerSupply() {
  const t = useTranslations("farmer.stage5.mySupplies");
  const tCommon = useTranslations("farmer.stage5.common");
  const tStatus = useTranslations("farmer.stage5.statuses");
  const tEvidence = useTranslations("farmer.stage5.evidenceStatuses");
  const tNav = useTranslations("farmer.portal");

  const [overview, setOverview] = useState<FarmerSupplyPortalListResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const [searchQuery, setSearchQuery] = useState("");
  const [cropFilter, setCropFilter] = useState("ALL");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [verificationFilter, setVerificationFilter] = useState("ALL");
  const [sortBy, setSortBy] = useState<"newest" | "priceDesc" | "qtyDesc">("newest");
  const [page, setPage] = useState(1);

  const [busyId, setBusyId] = useState<number | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<SupplyDetailDto | null>(null);

  const loadSupplies = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchSupplyPortalOverview();
      setOverview(data);
    } catch (err) {
      setError(err instanceof Stage5ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadSupplies();
    });
    return () => {
      cancelled = true;
    };
  }, [loadSupplies]);

  const statusLabel = useCallback(
    (code: string) => {
      switch (code) {
        case "DRAFT":
          return tStatus("DRAFT");
        case "PENDING_VERIFICATION":
          return tStatus("PENDING_VERIFICATION");
        case "AVAILABLE":
          return tStatus("AVAILABLE");
        case "PAUSED":
          return tStatus("PAUSED");
        case "RESERVED":
          return tStatus("RESERVED");
        case "PARTIALLY_ALLOCATED":
          return tStatus("PARTIALLY_ALLOCATED");
        case "SOLD":
          return tStatus("SOLD");
        case "REJECTED":
          return tStatus("REJECTED");
        case "EXPIRED":
          return tStatus("EXPIRED");
        case "CANCELLED":
          return tStatus("CANCELLED");
        default:
          return code;
      }
    },
    [tStatus]
  );

  const evidenceLabel = useCallback(
    (code: string) => {
      switch (code) {
        case "NOT_SUBMITTED":
          return tEvidence("NOT_SUBMITTED");
        case "CAPTURE_IN_PROGRESS":
          return tEvidence("CAPTURE_IN_PROGRESS");
        case "EVIDENCE_SUBMITTED":
          return tEvidence("EVIDENCE_SUBMITTED");
        case "UNDER_REVIEW":
          return tEvidence("UNDER_REVIEW");
        case "EVIDENCE_ACCEPTED":
          return tEvidence("EVIDENCE_ACCEPTED");
        case "EVIDENCE_FLAGGED":
          return tEvidence("EVIDENCE_FLAGGED");
        case "EVIDENCE_REJECTED":
          return tEvidence("EVIDENCE_REJECTED");
        default:
          return code;
      }
    },
    [tEvidence]
  );

  const cropOptions = useMemo(() => {
    const set = new Set<string>();
    for (const s of overview?.supplies ?? []) {
      const label = s.cropName || s.productName;
      if (label) set.add(label);
    }
    return Array.from(set).sort((a, b) => a.localeCompare(b));
  }, [overview]);

  const filteredSupplies = useMemo(() => {
    const items = [...(overview?.supplies ?? [])].filter((item) => {
      const displayName = item.cropName || item.productName;
      if (cropFilter !== "ALL" && displayName !== cropFilter) return false;
      if (statusFilter !== "ALL" && item.effectiveStatus !== statusFilter) return false;
      if (verificationFilter !== "ALL" && item.verificationStatus !== verificationFilter) {
        return false;
      }
      if (searchQuery.trim()) {
        const q = searchQuery.trim().toLowerCase();
        const hay = [
          item.productName,
          item.cropName,
          item.cropVariety,
          item.farmName,
          item.plotReference,
          item.location,
        ]
          .filter(Boolean)
          .join(" ")
          .toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    items.sort((a, b) => {
      if (sortBy === "priceDesc") {
        return Number(b.expectedPricePerUnit) - Number(a.expectedPricePerUnit);
      }
      if (sortBy === "qtyDesc") {
        return Number(b.remainingQuantity) - Number(a.remainingQuantity);
      }
      return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
    });

    return items;
  }, [overview, cropFilter, statusFilter, verificationFilter, searchQuery, sortBy]);

  const totalPages = Math.max(1, Math.ceil(filteredSupplies.length / PAGE_SIZE));
  const safePage = Math.min(page, totalPages);
  const paginatedSupplies = useMemo(
    () => filteredSupplies.slice((safePage - 1) * PAGE_SIZE, safePage * PAGE_SIZE),
    [filteredSupplies, safePage]
  );

  const handlePauseResume = async (item: SupplyDetailDto) => {
    const isVerifiedPaused =
      item.status === "PAUSED" &&
      item.verificationStatus === "EVIDENCE_ACCEPTED";
    const targetStatus =
      item.status === "AVAILABLE"
        ? "PAUSED"
        : isVerifiedPaused
          ? "AVAILABLE"
          : "PENDING_VERIFICATION";
    const reason =
      targetStatus === "PAUSED"
        ? "Paused by farmer from My Supplies"
        : targetStatus === "PENDING_VERIFICATION"
          ? "Submitted for Admin verification from My Supplies"
          : "Resumed verified supply listing by farmer";
    setBusyId(item.id);
    setFeedback(null);
    try {
      await transitionSupplyStatus(item.id, targetStatus, reason);
      setFeedback({ tone: "success", message: t("statusUpdated") });
      await loadSupplies();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setBusyId(null);
    }
  };

  const handleConfirmDelete = async () => {
    if (!deleteTarget) return;
    setBusyId(deleteTarget.id);
    setFeedback(null);
    try {
      await deleteSupplyStage5(deleteTarget.id);
      setDeleteTarget(null);
      setFeedback({ tone: "success", message: t("deletedSuccess") });
      await loadSupplies();
    } catch (err) {
      setDeleteTarget(null);
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setBusyId(null);
    }
  };

  const summary = overview?.summary;

  // Commented by agent, reason: Fix 404 RSC prefetch by pointing Dashboard breadcrumb to /farmer/dashboard instead of non-existent /farmer
  // { label: tNav("items.dashboard"), href: "/farmer" },
  // End commented by agent
  return (
    <div className="mx-auto max-w-7xl space-y-6">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: t("title") },
        ]}
        actions={
          <div className="flex flex-wrap items-center gap-2.5">
            <FarmerButton variant="secondary" href="/farmer/harvest">
              <Camera className="h-4 w-4" />
              {t("verifiedHarvestCta")}
            </FarmerButton>
            <FarmerButton href="/farmer/supply/add">
              <Plus className="h-4 w-4" />
              {t("addSupply")}
            </FarmerButton>
          </div>
        }
      />

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadSupplies()}
        />
      ) : (
        <>
          {/* 6 KPI Overview Cards */}
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6">
            <FarmerKpiCard
              label={t("kpis.total")}
              value={summary?.totalSupplies ?? 0}
              icon={Sprout}
            />
            <FarmerKpiCard
              label={t("kpis.active")}
              value={summary?.activeSupplies ?? 0}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={t("kpis.pending")}
              value={summary?.pendingVerificationSupplies ?? 0}
              icon={Clock}
            />
            <FarmerKpiCard
              label={t("kpis.rejected")}
              value={summary?.rejectedSupplies ?? 0}
              icon={XCircle}
            />
            <FarmerKpiCard
              label={t("kpis.soldOut")}
              value={summary?.soldOutSupplies ?? 0}
              icon={PackageCheck}
            />
            <FarmerKpiCard
              label={t("kpis.expired")}
              value={summary?.expiredSupplies ?? 0}
              icon={AlertTriangle}
            />
          </div>

          {/* Search & Filters */}
          <FarmerInfoCard className="p-4 sm:p-5">
            <div className="grid gap-3 md:grid-cols-2 lg:grid-cols-5">
              <div className="lg:col-span-2">
                <FarmerSearchField
                  value={searchQuery}
                  onChange={(val) => {
                    setSearchQuery(val);
                    setPage(1);
                  }}
                  placeholder={tCommon("searchPlaceholder")}
                  ariaLabel={tCommon("searchPlaceholder")}
                />
              </div>
              <FarmerSelect
                label={t("filters.crop")}
                value={cropFilter}
                onChange={(e) => {
                  setCropFilter(e.target.value);
                  setPage(1);
                }}
              >
                <option value="ALL">{tCommon("all")}</option>
                {cropOptions.map((crop) => (
                  <option key={crop} value={crop}>
                    {crop}
                  </option>
                ))}
              </FarmerSelect>
              <FarmerSelect
                label={t("filters.status")}
                value={statusFilter}
                onChange={(e) => {
                  setStatusFilter(e.target.value);
                  setPage(1);
                }}
              >
                <option value="ALL">{tCommon("all")}</option>
                {[
                  "AVAILABLE",
                  "DRAFT",
                  "PENDING_VERIFICATION",
                  "PAUSED",
                  "PARTIALLY_ALLOCATED",
                  "SOLD",
                  "REJECTED",
                  "EXPIRED",
                ].map((code) => (
                  <option key={code} value={code}>
                    {statusLabel(code)}
                  </option>
                ))}
              </FarmerSelect>
              <FarmerSelect
                label={t("filters.sortBy")}
                value={sortBy}
                onChange={(e) => {
                  setSortBy(e.target.value as "newest" | "priceDesc" | "qtyDesc");
                  setPage(1);
                }}
              >
                <option value="newest">{t("filters.newest")}</option>
                <option value="priceDesc">{t("filters.priceDesc")}</option>
                <option value="qtyDesc">{t("filters.qtyDesc")}</option>
              </FarmerSelect>
            </div>

            <div className="mt-3 flex flex-wrap items-center gap-3">
              <div className="w-full sm:w-64">
                <FarmerSelect
                  label={t("filters.verification")}
                  value={verificationFilter}
                  onChange={(e) => {
                    setVerificationFilter(e.target.value);
                    setPage(1);
                  }}
                >
                  <option value="ALL">{tCommon("all")}</option>
                  {[
                    "NOT_SUBMITTED",
                    "EVIDENCE_SUBMITTED",
                    "UNDER_REVIEW",
                    "EVIDENCE_ACCEPTED",
                    "EVIDENCE_FLAGGED",
                    "EVIDENCE_REJECTED",
                  ].map((code) => (
                    <option key={code} value={code}>
                      {evidenceLabel(code)}
                    </option>
                  ))}
                </FarmerSelect>
              </div>
              <div className="ml-auto flex items-end gap-2 pt-2">
                <FarmerButton variant="secondary" size="sm" href="/farmer/supply/verification">
                  <ShieldCheck className="h-4 w-4" />
                  {tNav("items.supplyVerification")}
                </FarmerButton>
              </div>
            </div>
          </FarmerInfoCard>

          {/* Supply Listings */}
          {filteredSupplies.length === 0 ? (
            <FarmerEmptyState
              icon={Sprout}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
              action={
                <FarmerButton href="/farmer/supply/add">
                  <Plus className="h-4 w-4" />
                  {t("addSupply")}
                </FarmerButton>
              }
            />
          ) : (
            <div className="space-y-4">
              {/* Desktop Table */}
              <div className="hidden overflow-hidden rounded-2xl border border-[#E5EAE5] bg-white shadow-[0_2px_10px_-4px_rgba(23,75,53,0.05)] lg:block">
                <div className="overflow-x-auto">
                  <table className="w-full border-collapse text-left text-sm">
                    <thead>
                      <tr className="border-b border-[#E5EAE5] bg-[#F6F8F5] text-xs font-semibold uppercase tracking-wider text-[#64748B]">
                        <th className="px-4 py-3.5">{t("columns.produce")}</th>
                        <th className="px-4 py-3.5">{t("columns.farmPlot")}</th>
                        <th className="px-4 py-3.5">{t("columns.quantity")}</th>
                        <th className="px-4 py-3.5">{t("columns.price")}</th>
                        <th className="px-4 py-3.5">{t("columns.dates")}</th>
                        <th className="px-4 py-3.5">{t("columns.status")}</th>
                        <th className="px-4 py-3.5 text-right">{tCommon("viewDetails")}</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-[#E5EAE5]/70">
                      {paginatedSupplies.map((item) => {
                        const firstImg = item.images[0];
                        const canPauseResume =
                          item.status === "AVAILABLE" ||
                          item.status === "PAUSED" ||
                          item.status === "DRAFT";
                        const isVerifiedPaused =
                          item.status === "PAUSED" &&
                          item.verificationStatus === "EVIDENCE_ACCEPTED";
                        const canDelete = Number(item.quantityReserved ?? 0) <= 0;
                        return (
                          <tr
                            key={item.id}
                            className="transition-colors hover:bg-[#EAF7EF]/25"
                          >
                            <td className="px-4 py-3.5">
                              <div className="flex items-center gap-3">
                                {firstImg ? (
                                  <SupplyEvidenceImageThumb
                                    listingId={item.id}
                                    imageId={firstImg.id}
                                    alt={item.cropName || item.productName}
                                    className="h-11 w-11 shrink-0 rounded-xl border border-[#E5EAE5]"
                                  />
                                ) : (
                                  <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#168653]">
                                    <Sprout className="h-5 w-5" />
                                  </div>
                                )}
                                <div className="min-w-0">
                                  <Link
                                    href={`/farmer/supply/${item.id}`}
                                    className="font-semibold text-[#1E2933] hover:text-[#168653]"
                                  >
                                    {item.cropName || item.productName}
                                  </Link>
                                  <p className="text-xs text-[#64748B]">
                                    {item.cropVariety || item.productName} · Grade {item.quality}
                                  </p>
                                </div>
                              </div>
                            </td>
                            <td className="px-4 py-3.5 text-xs text-[#1E2933]">
                              <p className="font-medium">
                                {item.farmName || tCommon("notProvided")}
                              </p>
                              <p className="text-[#64748B]">
                                {item.plotReference || item.location || tCommon("notProvided")}
                              </p>
                            </td>
                            <td className="px-4 py-3.5 tabular-nums">
                              <p className="font-semibold text-[#1E2933]">
                                {item.remainingQuantity} / {item.quantityAvailable} {item.unit}
                              </p>
                            </td>
                            <td className="px-4 py-3.5 font-semibold text-[#174B35] tabular-nums">
                              ₹{Number(item.expectedPricePerUnit).toLocaleString("en-IN")} /{" "}
                              {item.unit}
                            </td>
                            <td className="px-4 py-3.5 text-xs text-[#64748B]">
                              <p>{formatDateLabel(item.harvestDate, tCommon("notProvided"))}</p>
                              <p>
                                {formatDateLabel(item.availableFrom, "-")} →{" "}
                                {formatDateLabel(item.availableUntil, "-")}
                              </p>
                            </td>
                            <td className="px-4 py-3.5">
                              <div className="flex flex-col items-start gap-1">
                                <FarmerStatusBadge tone={supplyStatusTone(item.effectiveStatus)}>
                                  {statusLabel(item.effectiveStatus)}
                                </FarmerStatusBadge>
                                <FarmerStatusBadge
                                  tone={supplyStatusTone(item.verificationStatus)}
                                >
                                  {evidenceLabel(item.verificationStatus)}
                                </FarmerStatusBadge>
                              </div>
                            </td>
                            <td className="px-4 py-3.5">
                              <div className="flex items-center justify-end gap-1.5">
                                <FarmerButton
                                  variant="secondary"
                                  size="sm"
                                  href={`/farmer/supply/${item.id}`}
                                >
                                  <Eye className="h-3.5 w-3.5" />
                                  {tCommon("viewDetails")}
                                </FarmerButton>
                                <FarmerButton
                                  variant="ghost"
                                  size="sm"
                                  href={`/farmer/harvest?listingId=${item.id}`}
                                >
                                  <Camera className="h-3.5 w-3.5" />
                                  {t("captureEvidence")}
                                </FarmerButton>
                                {canPauseResume && (
                                  <FarmerButton
                                    variant="secondary"
                                    size="sm"
                                    disabled={busyId === item.id}
                                    onClick={() => void handlePauseResume(item)}
                                  >
                                    {item.status === "AVAILABLE" ? (
                                      <>
                                        <PauseCircle className="h-3.5 w-3.5" />
                                        {t("pause")}
                                      </>
                                    ) : (
                                      <>
                                        <PlayCircle className="h-3.5 w-3.5" />
                                        {isVerifiedPaused ? t("resume") : t("submitForVerification")}
                                      </>
                                    )}
                                  </FarmerButton>
                                )}
                                <FarmerButton
                                  variant="ghost"
                                  size="sm"
                                  disabled={!canDelete || busyId === item.id}
                                  onClick={() => setDeleteTarget(item)}
                                  aria-label={tCommon("delete")}
                                >
                                  <Trash2 className="h-3.5 w-3.5 text-rose-600" />
                                </FarmerButton>
                              </div>
                            </td>
                          </tr>
                        );
                      })}
                    </tbody>
                  </table>
                </div>
              </div>

              {/* Mobile / Tablet Cards */}
              <div className="grid gap-3 lg:hidden">
                {paginatedSupplies.map((item) => {
                  const canPauseResume =
                    item.status === "AVAILABLE" ||
                    item.status === "PAUSED" ||
                    item.status === "DRAFT";
                  const isVerifiedPaused =
                    item.status === "PAUSED" &&
                    item.verificationStatus === "EVIDENCE_ACCEPTED";
                  const canDelete = Number(item.quantityReserved ?? 0) <= 0;
                  return (
                    <div
                      key={item.id}
                      className="rounded-2xl border border-[#E5EAE5] bg-white p-4 shadow-xs"
                    >
                      <div className="flex items-start justify-between gap-3">
                        <div className="min-w-0">
                          <Link
                            href={`/farmer/supply/${item.id}`}
                            className="text-base font-bold text-[#1E2933] hover:text-[#168653]"
                          >
                            {item.cropName || item.productName}
                          </Link>
                          <p className="text-xs text-[#64748B]">
                            {item.cropVariety || item.productName} ·{" "}
                            {item.farmName || item.location || tCommon("notProvided")}
                          </p>
                        </div>
                        <FarmerStatusBadge tone={supplyStatusTone(item.effectiveStatus)}>
                          {statusLabel(item.effectiveStatus)}
                        </FarmerStatusBadge>
                      </div>

                      <div className="mt-3 grid grid-cols-2 gap-2 rounded-xl bg-[#F6F8F5] p-3 text-xs">
                        <div>
                          <p className="text-[#64748B]">{t("columns.quantity")}</p>
                          <p className="font-semibold text-[#1E2933]">
                            {item.remainingQuantity} / {item.quantityAvailable} {item.unit}
                          </p>
                        </div>
                        <div>
                          <p className="text-[#64748B]">{t("columns.price")}</p>
                          <p className="font-semibold text-[#174B35]">
                            ₹{Number(item.expectedPricePerUnit).toLocaleString("en-IN")} /{" "}
                            {item.unit}
                          </p>
                        </div>
                      </div>

                      <div className="mt-3 flex flex-wrap items-center justify-between gap-2">
                        <FarmerStatusBadge tone={supplyStatusTone(item.verificationStatus)}>
                          {evidenceLabel(item.verificationStatus)}
                        </FarmerStatusBadge>
                        <div className="flex flex-wrap gap-2">
                          <FarmerButton
                            variant="secondary"
                            size="sm"
                            href={`/farmer/supply/${item.id}`}
                          >
                            {tCommon("viewDetails")}
                          </FarmerButton>
                          <FarmerButton
                            variant="ghost"
                            size="sm"
                            href={`/farmer/harvest?listingId=${item.id}`}
                          >
                            <Camera className="h-3.5 w-3.5" />
                            {t("captureEvidence")}
                          </FarmerButton>
                          {canPauseResume && (
                            <FarmerButton
                              variant="secondary"
                              size="sm"
                              disabled={busyId === item.id}
                              onClick={() => void handlePauseResume(item)}
                            >
                              {item.status === "AVAILABLE"
                                ? t("pause")
                                : isVerifiedPaused
                                  ? t("resume")
                                  : t("submitForVerification")}
                            </FarmerButton>
                          )}
                          {canDelete && (
                            <FarmerButton
                              variant="ghost"
                              size="sm"
                              disabled={busyId === item.id}
                              onClick={() => setDeleteTarget(item)}
                            >
                              <Trash2 className="h-3.5 w-3.5 text-rose-600" />
                            </FarmerButton>
                          )}
                        </div>
                      </div>
                    </div>
                  );
                })}
              </div>

              {/* Pagination */}
              {totalPages > 1 && (
                <div className="flex items-center justify-between rounded-2xl border border-[#E5EAE5] bg-white px-4 py-3 text-xs">
                  <span className="font-medium text-[#64748B]">
                    {safePage} / {totalPages} ({filteredSupplies.length})
                  </span>
                  <div className="flex items-center gap-2">
                    <FarmerButton
                      variant="secondary"
                      size="sm"
                      disabled={safePage <= 1}
                      onClick={() => setPage((p) => Math.max(1, p - 1))}
                    >
                      {tCommon("previous")}
                    </FarmerButton>
                    <FarmerButton
                      variant="secondary"
                      size="sm"
                      disabled={safePage >= totalPages}
                      onClick={() => setPage((p) => Math.min(totalPages, p + 1))}
                    >
                      {tCommon("next")}
                    </FarmerButton>
                  </div>
                </div>
              )}
            </div>
          )}

          {/* Recent Supply Activity */}
          {(overview?.recentActivity?.length ?? 0) > 0 && (
            <FarmerInfoCard
              title={t("recentActivity")}
              actions={
                <FarmerButton variant="ghost" size="sm" href="/farmer/supply/history">
                  {tCommon("viewDetails")}
                </FarmerButton>
              }
            >
              <ul className="divide-y divide-[#E5EAE5]">
                {overview!.recentActivity.slice(0, 6).map((evt) => (
                  <li
                    key={evt.id}
                    className="flex flex-wrap items-center justify-between gap-2 py-2.5 text-xs"
                  >
                    <div className="flex items-center gap-2">
                      <FarmerStatusBadge tone={supplyStatusTone(evt.toStatus)}>
                        {statusLabel(evt.toStatus)}
                      </FarmerStatusBadge>
                      <span className="font-medium text-[#1E2933]">
                        {evt.reason || `${evt.fromStatus ?? "—"} → ${evt.toStatus}`}
                      </span>
                    </div>
                    <span className="text-[#64748B]">
                      {formatDateTimeLabel(evt.changedAt, "-")}
                    </span>
                  </li>
                ))}
              </ul>
            </FarmerInfoCard>
          )}
        </>
      )}

      <FarmerConfirmDialog
        open={Boolean(deleteTarget)}
        title={tCommon("confirmDelete")}
        description={t("deletePrompt", {
          name: deleteTarget?.cropName || deleteTarget?.productName || "",
        })}
        cancelLabel={tCommon("cancel")}
        confirmLabel={tCommon("delete")}
        destructive
        onCancel={() => setDeleteTarget(null)}
        onConfirm={() => void handleConfirmDelete()}
      />
    </div>
  );
}
