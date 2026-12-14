"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { Camera, CheckCircle2, Clock, MapPin, ShieldAlert, ShieldCheck } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerEmptyState,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerKpiCard,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerSelect,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  SupplyEvidenceImageThumb,
  supplyStatusTone,
  TrustSignalsGrid,
} from "@/components/farmer/SupplyTrustSignals";
import {
  fetchSupplyPortalOverview,
  Stage5ApiError,
  type SupplyDetailDto,
} from "@/lib/farmerStage5Api";

function formatDateTime(value: string | null | undefined, fallback: string) {
  if (!value) return fallback;
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return value;
  return d.toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export default function SupplyVerificationModule() {
  const t = useTranslations("farmer.stage5.verification");
  const tHarvest = useTranslations("farmer.stage5.verifiedHarvest");
  const tCommon = useTranslations("farmer.stage5.common");
  const tStatus = useTranslations("farmer.stage5.statuses");
  const tEvidence = useTranslations("farmer.stage5.evidenceStatuses");
  const tInspection = useTranslations("farmer.stage5.inspectionStatuses");
  const tNav = useTranslations("farmer.portal");
  const tMy = useTranslations("farmer.stage5.mySupplies");

  const [supplies, setSupplies] = useState<SupplyDetailDto[]>([]);
  const [selectedId, setSelectedId] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadSupplies = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const overview = await fetchSupplyPortalOverview();
      const list = overview.supplies ?? [];
      setSupplies(list);
      setSelectedId((prev) =>
        prev && list.some((item) => String(item.id) === prev)
          ? prev
          : list[0]
            ? String(list[0].id)
            : ""
      );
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

  const selected = useMemo(
    () => supplies.find((s) => String(s.id) === selectedId) ?? null,
    [supplies, selectedId]
  );

  const acceptedCount = useMemo(
    () => supplies.filter((s) => s.verificationStatus === "EVIDENCE_ACCEPTED").length,
    [supplies]
  );
  const reviewCount = useMemo(
    () =>
      supplies.filter(
        (s) =>
          s.verificationStatus === "EVIDENCE_SUBMITTED" ||
          s.verificationStatus === "UNDER_REVIEW"
      ).length,
    [supplies]
  );
  const flaggedCount = useMemo(
    () =>
      supplies.filter(
        (s) =>
          s.verificationStatus === "EVIDENCE_FLAGGED" ||
          s.verificationStatus === "EVIDENCE_REJECTED"
      ).length,
    [supplies]
  );

  const statusLabel = (code: string) => {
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
  };

  const evidenceLabel = (code: string) => {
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
  };

  const inspectionLabel = (code: string) => {
    switch (code) {
      case "NOT_INSPECTED":
        return tInspection("NOT_INSPECTED");
      case "SCHEDULED":
        return tInspection("SCHEDULED");
      case "IN_PROGRESS":
        return tInspection("IN_PROGRESS");
      case "PASSED":
        return tInspection("PASSED");
      case "FAILED":
        return tInspection("FAILED");
      default:
        return code;
    }
  };

  // Commented by agent, reason: Fix 404 RSC prefetch by pointing Dashboard breadcrumb to /farmer/dashboard instead of non-existent /farmer
  // { label: tNav("items.dashboard"), href: "/farmer" },
  // End commented by agent
  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: tNav("items.mySupplies"), href: "/farmer/supply" },
          { label: t("title") },
        ]}
        actions={
          selected && (
            <FarmerButton href={`/farmer/harvest?listingId=${selected.id}`}>
              <Camera className="h-4 w-4" />
              {t("resubmitEvidence")}
            </FarmerButton>
          )
        }
      />

      <FarmerFeedbackBanner tone="info" message={t("auditNote")} />

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadSupplies()}
        />
      ) : supplies.length === 0 ? (
        <FarmerEmptyState
          icon={ShieldCheck}
          title={tMy("emptyTitle")}
          subtitle={tMy("emptySubtitle")}
          action={
            <FarmerButton href="/farmer/supply/add">{tMy("addSupply")}</FarmerButton>
          }
        />
      ) : (
        <>
          <div className="grid gap-4 sm:grid-cols-3">
            <FarmerKpiCard
              label={tEvidence("EVIDENCE_ACCEPTED")}
              value={acceptedCount}
              icon={CheckCircle2}
            />
            <FarmerKpiCard
              label={tEvidence("UNDER_REVIEW")}
              value={reviewCount}
              icon={Clock}
            />
            <FarmerKpiCard
              label={tEvidence("EVIDENCE_FLAGGED")}
              value={flaggedCount}
              icon={ShieldAlert}
            />
          </div>

          <FarmerInfoCard
            title={t("selectListing")}
            actions={
              selected && (
                <FarmerButton
                  variant="secondary"
                  size="sm"
                  href={`/farmer/supply/${selected.id}`}
                >
                  {tCommon("viewDetails")}
                </FarmerButton>
              )
            }
          >
            <div className="space-y-4">
              <div className="max-w-lg">
                <FarmerSelect
                  label={t("selectListing")}
                  value={selectedId}
                  onChange={(e) => setSelectedId(e.target.value)}
                >
                  {supplies.map((s) => (
                    <option key={s.id} value={s.id}>
                      #{s.id} — {s.cropName || s.productName} ({evidenceLabel(s.verificationStatus)})
                    </option>
                  ))}
                </FarmerSelect>
              </div>

              {selected && (
                <div className="space-y-4">
                  <div className="flex flex-wrap gap-2">
                    <FarmerStatusBadge tone={supplyStatusTone(selected.effectiveStatus)}>
                      {statusLabel(selected.effectiveStatus)}
                    </FarmerStatusBadge>
                    <FarmerStatusBadge tone={supplyStatusTone(selected.verificationStatus)}>
                      {evidenceLabel(selected.verificationStatus)}
                    </FarmerStatusBadge>
                    <FarmerStatusBadge tone={supplyStatusTone(selected.inspectionStatus)}>
                      {inspectionLabel(selected.inspectionStatus)}
                    </FarmerStatusBadge>
                  </div>

                  {selected.evidenceRemarks && (
                    <FarmerFeedbackBanner
                      tone={
                        selected.verificationStatus === "EVIDENCE_REJECTED" ||
                        selected.verificationStatus === "EVIDENCE_FLAGGED"
                          ? "error"
                          : "info"
                      }
                      message={selected.evidenceRemarks}
                    />
                  )}

                  <TrustSignalsGrid trust={selected.trustSignals} />
                </div>
              )}
            </div>
          </FarmerInfoCard>

          {selected && (
            <>
              <FarmerInfoCard title={t("sections.photos")}>
                {selected.images.length === 0 ? (
                  <p className="text-xs text-[#64748B]">{t("noPhotos")}</p>
                ) : (
                  <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                    {selected.images.map((img) => (
                      <div
                        key={img.id}
                        className="overflow-hidden rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]"
                      >
                        <SupplyEvidenceImageThumb
                          listingId={selected.id}
                          imageId={img.id}
                          alt={img.originalFileName || `Photo #${img.id}`}
                          className="h-44 w-full"
                        />
                        <div className="space-y-1 p-3 text-xs">
                          <FarmerStatusBadge
                            tone={img.evidenceSource === "CAMERA_CAPTURE" ? "success" : "warning"}
                          >
                            {img.evidenceSource === "CAMERA_CAPTURE"
                              ? t("sourceCamera")
                              : t("sourceUpload")}
                          </FarmerStatusBadge>
                          <p className="truncate font-mono text-[11px] text-[#64748B]">
                            SHA-256: {img.sha256Hash ? img.sha256Hash.slice(0, 18) : "-"}…
                          </p>
                          <p className="text-[11px] text-[#64748B]">
                            {formatDateTime(img.capturedAt || img.createdAt, "-")}
                          </p>
                        </div>
                      </div>
                    ))}
                  </div>
                )}
              </FarmerInfoCard>

              <div className="grid gap-6 lg:grid-cols-2">
                <FarmerInfoCard title={t("sections.location")}>
                  <p className="mb-3 text-xs text-[#64748B]">{tHarvest("privacyBanner")}</p>
                  {selected.locationEvidence.length === 0 ? (
                    <p className="text-xs text-[#64748B]">{t("noLocation")}</p>
                  ) : (
                    <ul className="space-y-2 text-xs">
                      {selected.locationEvidence.map((loc) => (
                        <li
                          key={loc.id}
                          className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="inline-flex items-center gap-1.5 font-semibold text-[#174B35]">
                              <MapPin className="h-3.5 w-3.5" />
                              {loc.latitude ?? "-"}, {loc.longitude ?? "-"}
                            </span>
                            <FarmerStatusBadge
                              tone={loc.evidenceSource === "BROWSER_GPS" ? "success" : "warning"}
                            >
                              {loc.evidenceSource}
                            </FarmerStatusBadge>
                          </div>
                          <p className="mt-1 text-[#64748B]">
                            {loc.accuracyMeters !== null
                              ? tHarvest("gpsAccuracy", { meters: Math.round(loc.accuracyMeters) })
                              : tCommon("notProvided")}{" "}
                            · {formatDateTime(loc.serverReceivedAt, "-")}
                          </p>
                        </li>
                      ))}
                    </ul>
                  )}
                </FarmerInfoCard>

                <FarmerInfoCard title={t("sections.inspections")}>
                  {selected.inspections.length === 0 ? (
                    <p className="text-xs text-[#64748B]">{t("noInspections")}</p>
                  ) : (
                    <ul className="space-y-2 text-xs">
                      {selected.inspections.map((ins) => (
                        <li
                          key={ins.id}
                          className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3"
                        >
                          <div className="flex items-center justify-between gap-2">
                            <span className="font-semibold text-[#1E2933]">
                              {ins.gradeObserved || selected.quality}
                            </span>
                            <FarmerStatusBadge tone={supplyStatusTone(ins.inspectionStatus)}>
                              {inspectionLabel(ins.inspectionStatus)}
                            </FarmerStatusBadge>
                          </div>
                          {ins.notes && <p className="mt-1 text-[#64748B]">{ins.notes}</p>}
                          <p className="mt-1 text-[#64748B]">
                            {formatDateTime(ins.inspectedAt || ins.createdAt, "-")}
                          </p>
                        </li>
                      ))}
                    </ul>
                  )}
                </FarmerInfoCard>
              </div>
            </>
          )}
        </>
      )}
    </div>
  );
}
