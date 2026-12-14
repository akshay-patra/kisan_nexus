"use client";

import { useCallback, useEffect, useState } from "react";
import { useParams, useRouter } from "next/navigation";
import {
  ArrowLeft,
  Camera,
  CheckCircle2,
  MapPin,
  PauseCircle,
  Pencil,
  PlayCircle,
  ShieldCheck,
  Trash2,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { ALL_QUANTITY_UNITS, type QuantityUnit } from "@/lib/quantityUnits";
import {
  FarmerButton,
  FarmerConfirmDialog,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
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
  deleteSupplyImage,
  deleteSupplyStage5,
  fetchSupplyDetail,
  Stage5ApiError,
  transitionSupplyStatus,
  updateSupplyStage5,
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

export default function SupplyDetailView() {
  const params = useParams<{ id: string }>();
  const router = useRouter();
  const listingId = Number(params?.id);

  const tDetails = useTranslations("farmer.stage5.details");
  const tAdd = useTranslations("farmer.stage5.addSupply.fields");
  const tVer = useTranslations("farmer.stage5.verification");
  const tHarvest = useTranslations("farmer.stage5.verifiedHarvest");
  const tMy = useTranslations("farmer.stage5.mySupplies");
  const tCommon = useTranslations("farmer.stage5.common");
  const tStatus = useTranslations("farmer.stage5.statuses");
  const tEvidence = useTranslations("farmer.stage5.evidenceStatuses");
  const tInspection = useTranslations("farmer.stage5.inspectionStatuses");
  const tNav = useTranslations("farmer.portal");

  const [supply, setSupply] = useState<SupplyDetailDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const [editing, setEditing] = useState(false);
  const [saving, setSaving] = useState(false);
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false);

  const [quantityAvailable, setQuantityAvailable] = useState("");
  const [unit, setUnit] = useState<QuantityUnit>("QUINTAL");
  const [expectedPricePerUnit, setExpectedPricePerUnit] = useState("");
  const [quality, setQuality] = useState<"A" | "B" | "C">("A");
  const [cropVariety, setCropVariety] = useState("");
  const [plotReference, setPlotReference] = useState("");
  const [location, setLocation] = useState("");
  const [packagingDetails, setPackagingDetails] = useState("");
  const [harvestDate, setHarvestDate] = useState("");
  const [availableFrom, setAvailableFrom] = useState("");
  const [availableUntil, setAvailableUntil] = useState("");
  const [description, setDescription] = useState("");

  const populateForm = useCallback((s: SupplyDetailDto) => {
    setQuantityAvailable(String(s.quantityAvailable));
    setUnit(s.unit);
    setExpectedPricePerUnit(String(s.expectedPricePerUnit));
    setQuality(s.quality);
    setCropVariety(s.cropVariety ?? "");
    setPlotReference(s.plotReference ?? "");
    setLocation(s.location ?? "");
    setPackagingDetails(s.packagingDetails ?? "");
    setHarvestDate(s.harvestDate ?? "");
    setAvailableFrom(s.availableFrom ?? "");
    setAvailableUntil(s.availableUntil ?? "");
    setDescription(s.description ?? "");
  }, []);

  const loadDetail = useCallback(async () => {
    if (!Number.isFinite(listingId) || listingId <= 0) {
      setError("Invalid supply ID");
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const detail = await fetchSupplyDetail(listingId);
      setSupply(detail);
      populateForm(detail);
    } catch (err) {
      setError(err instanceof Stage5ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [listingId, populateForm, tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadDetail();
    });
  return () => {
      cancelled = true;
    };
  }, [loadDetail]);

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

  const handleSaveUpdate = async () => {
    if (!supply) return;
    setSaving(true);
    setFeedback(null);
    try {
      const updated = await updateSupplyStage5(supply.id, {
        quantityAvailable: Number(quantityAvailable),
        unit,
        expectedPricePerUnit: Number(expectedPricePerUnit),
        quality,
        cropVariety: cropVariety.trim() || undefined,
        plotReference: plotReference.trim() || undefined,
        location: location.trim() || undefined,
        packagingDetails: packagingDetails.trim() || undefined,
        harvestDate: harvestDate || null,
        availableFrom: availableFrom || null,
        availableUntil: availableUntil || null,
        description: description.trim() || undefined,
      });
      setSupply(updated);
      populateForm(updated);
      setEditing(false);
      setFeedback({ tone: "success", message: tDetails("updateSuccess") });
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const handleTransition = async (
    targetStatus: "PENDING_VERIFICATION" | "AVAILABLE" | "PAUSED"
  ) => {
    if (!supply) return;
    setSaving(true);
    setFeedback(null);
    try {
      const reason =
        targetStatus === "PAUSED"
          ? "Paused from Supply Details"
          : targetStatus === "PENDING_VERIFICATION"
            ? "Submitted for Admin verification from Supply Details"
            : "Resumed verified supply listing";
      const updated = await transitionSupplyStatus(
        supply.id,
        targetStatus,
        reason
      );
      setSupply(updated);
      populateForm(updated);
      setFeedback({ tone: "success", message: tMy("statusUpdated") });
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const canSubmitForVerification = Boolean(
    supply &&
      (supply.status === "DRAFT" ||
        supply.status === "REJECTED" ||
        (supply.status === "PAUSED" &&
          supply.verificationStatus !== "EVIDENCE_ACCEPTED"))
  );
  const canResumeVerified = Boolean(
    supply &&
      supply.status === "PAUSED" &&
      supply.verificationStatus === "EVIDENCE_ACCEPTED"
  );

  const handleDeleteImage = async (imageId: number) => {
    if (!supply) return;
    setSaving(true);
    try {
      await deleteSupplyImage(supply.id, imageId);
      await loadDetail();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  const handleDeleteListing = async () => {
    if (!supply) return;
    setSaving(true);
    try {
      await deleteSupplyStage5(supply.id);
      router.push("/farmer/supply");
    } catch (err) {
      setConfirmDeleteOpen(false);
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSaving(false);
    }
  };

  // Commented by agent, reason: Fix 404 RSC prefetch by pointing Dashboard breadcrumb to /farmer/dashboard instead of non-existent /farmer
  // { label: tNav("items.dashboard"), href: "/farmer" },
  // End commented by agent
  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <FarmerPageHeader
        title={supply ? `${supply.cropName || supply.productName} #${supply.id}` : tDetails("title")}
        description={tDetails("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: tNav("items.mySupplies"), href: "/farmer/supply" },
          { label: tDetails("title") },
        ]}
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <FarmerButton variant="secondary" href="/farmer/supply">
              <ArrowLeft className="h-4 w-4" />
              {tDetails("backToSupplies")}
            </FarmerButton>
            {supply && (
              <>
                <FarmerButton
                  variant="secondary"
                  href={`/farmer/harvest?listingId=${supply.id}`}
                >
                  <Camera className="h-4 w-4" />
                  {tMy("captureEvidence")}
                </FarmerButton>
                {canSubmitForVerification && (
                  <FarmerButton
                    disabled={saving}
                    onClick={() => void handleTransition("PENDING_VERIFICATION")}
                  >
                    <PlayCircle className="h-4 w-4" />
                    {tMy("submitForVerification")}
                  </FarmerButton>
                )}
                {canResumeVerified && (
                  <FarmerButton
                    disabled={saving}
                    onClick={() => void handleTransition("AVAILABLE")}
                  >
                    <PlayCircle className="h-4 w-4" />
                    {tMy("resume")}
                  </FarmerButton>
                )}
                {supply.status === "AVAILABLE" && (
                  <FarmerButton
                    variant="secondary"
                    disabled={saving}
                    onClick={() => void handleTransition("PAUSED")}
                  >
                    <PauseCircle className="h-4 w-4" />
                    {tMy("pause")}
                  </FarmerButton>
                )}
              </>
            )}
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
      ) : error || !supply ? (
        <FarmerErrorState
          title={tDetails("title")}
          subtitle={error ?? tCommon("notProvided")}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadDetail()}
        />
      ) : (
        <>
          <FarmerFeedbackBanner tone="info" message={tDetails("editNotice")} />

          {supply.evidenceRemarks && (
            <FarmerFeedbackBanner
              tone={
                supply.verificationStatus === "EVIDENCE_REJECTED" ||
                supply.verificationStatus === "EVIDENCE_FLAGGED"
                  ? "error"
                  : "info"
              }
              message={supply.evidenceRemarks}
            />
          )}

          {/* Status Overview + Trust Signals */}
          <FarmerInfoCard
            title={tVer("sections.evidenceSummary")}
            actions={
              <div className="flex flex-wrap gap-2">
                <FarmerStatusBadge tone={supplyStatusTone(supply.effectiveStatus)}>
                  {statusLabel(supply.effectiveStatus)}
                </FarmerStatusBadge>
                <FarmerStatusBadge tone={supplyStatusTone(supply.verificationStatus)}>
                  {evidenceLabel(supply.verificationStatus)}
                </FarmerStatusBadge>
                <FarmerStatusBadge tone={supplyStatusTone(supply.inspectionStatus)}>
                  {inspectionLabel(supply.inspectionStatus)}
                </FarmerStatusBadge>
              </div>
            }
          >
            <TrustSignalsGrid trust={supply.trustSignals} />
          </FarmerInfoCard>

          {/* Details & Inline Edit Card */}
          <FarmerInfoCard
            title={tDetails("title")}
            actions={
              <div className="flex items-center gap-2">
                {!editing ? (
                  <FarmerButton variant="secondary" size="sm" onClick={() => setEditing(true)}>
                    <Pencil className="h-3.5 w-3.5" />
                    {tCommon("edit")}
                  </FarmerButton>
                ) : (
                  <FarmerButton
                    variant="secondary"
                    size="sm"
                    onClick={() => {
                      populateForm(supply);
                      setEditing(false);
                    }}
                  >
                    {tCommon("cancel")}
                  </FarmerButton>
                )}
                {Number(supply.quantityReserved ?? 0) <= 0 && (
                  <FarmerButton
                    variant="danger"
                    size="sm"
                    disabled={saving}
                    onClick={() => setConfirmDeleteOpen(true)}
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                    {tCommon("delete")}
                  </FarmerButton>
                )}
              </div>
            }
          >
            {editing ? (
              <div className="space-y-4">
                <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                  <FarmerInput
                    label={tAdd("quantityAvailable")}
                    type="number"
                    min="0.01"
                    step="0.01"
                    value={quantityAvailable}
                    onChange={(e) => setQuantityAvailable(e.target.value)}
                  />
                  <FarmerSelect
                    label={tAdd("unit")}
                    value={unit}
                    onChange={(e) => setUnit(e.target.value as QuantityUnit)}
                  >
                    {ALL_QUANTITY_UNITS.map((u) => (
                      <option key={u} value={u}>
                        {u}
                      </option>
                    ))}
                  </FarmerSelect>
                  <FarmerInput
                    label={tAdd("expectedPrice")}
                    type="number"
                    min="0.01"
                    step="0.01"
                    value={expectedPricePerUnit}
                    onChange={(e) => setExpectedPricePerUnit(e.target.value)}
                  />
                  <FarmerSelect
                    label={tAdd("quality")}
                    value={quality}
                    onChange={(e) => setQuality(e.target.value as "A" | "B" | "C")}
                  >
                    <option value="A">Grade A</option>
                    <option value="B">Grade B</option>
                    <option value="C">Grade C</option>
                  </FarmerSelect>
                  <FarmerInput
                    label={tAdd("cropVariety")}
                    value={cropVariety}
                    onChange={(e) => setCropVariety(e.target.value)}
                  />
                  <FarmerInput
                    label={tAdd("plotReference")}
                    value={plotReference}
                    onChange={(e) => setPlotReference(e.target.value)}
                  />
                  <FarmerInput
                    label={tAdd("readableLocation")}
                    value={location}
                    onChange={(e) => setLocation(e.target.value)}
                  />
                  <FarmerInput
                    label={tAdd("packagingDetails")}
                    value={packagingDetails}
                    onChange={(e) => setPackagingDetails(e.target.value)}
                  />
                  <FarmerInput
                    label={tAdd("harvestDate")}
                    type="date"
                    value={harvestDate}
                    onChange={(e) => setHarvestDate(e.target.value)}
                  />
                  <FarmerInput
                    label={tAdd("availableFrom")}
                    type="date"
                    value={availableFrom}
                    onChange={(e) => setAvailableFrom(e.target.value)}
                  />
                  <FarmerInput
                    label={tAdd("availableUntil")}
                    type="date"
                    value={availableUntil}
                    onChange={(e) => setAvailableUntil(e.target.value)}
                  />
                </div>
                <div>
                  <label className="mb-1.5 block text-sm font-medium text-[#1E2933]">
                    {tAdd("description")}
                  </label>
                  <textarea
                    rows={3}
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] outline-none focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF]"
                  />
                </div>
                <div className="flex justify-end">
                  <FarmerButton disabled={saving} onClick={() => void handleSaveUpdate()}>
                    <CheckCircle2 className="h-4 w-4" />
                    {saving ? tCommon("saving") : tCommon("saveChanges")}
                  </FarmerButton>
                </div>
              </div>
            ) : (
              <div className="grid gap-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("produceName")}</p>
                  <p className="font-semibold text-[#1E2933]">
                    {supply.cropName || supply.productName}{" "}
                    {supply.cropVariety ? `(${supply.cropVariety})` : ""}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("registeredFarm")}</p>
                  <p className="font-semibold text-[#1E2933]">
                    {supply.farmName || tCommon("notProvided")}
                    {supply.plotReference ? ` · ${supply.plotReference}` : ""}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("readableLocation")}</p>
                  <p className="font-semibold text-[#1E2933]">
                    {supply.location || tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("quantityAvailable")}</p>
                  <p className="font-semibold text-[#1E2933]">
                    {supply.remainingQuantity} / {supply.quantityAvailable} {supply.unit}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("expectedPrice")}</p>
                  <p className="font-semibold text-[#174B35]">
                    ₹{Number(supply.expectedPricePerUnit).toLocaleString("en-IN")} / {supply.unit}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("quality")}</p>
                  <p className="font-semibold text-[#1E2933]">Grade {supply.quality}</p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("harvestDate")}</p>
                  <p className="font-semibold text-[#1E2933]">
                    {supply.harvestDate || tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("availableFrom")}</p>
                  <p className="font-semibold text-[#1E2933]">
                    {supply.availableFrom} → {supply.availableUntil || tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{tAdd("packagingDetails")}</p>
                  <p className="font-semibold text-[#1E2933]">
                    {supply.packagingDetails || tCommon("notProvided")}
                  </p>
                </div>
                {supply.description && (
                  <div className="sm:col-span-2 lg:col-span-3">
                    <p className="text-xs text-[#64748B]">{tAdd("description")}</p>
                    <p className="mt-0.5 text-sm text-[#1E2933]">{supply.description}</p>
                  </div>
                )}
              </div>
            )}
          </FarmerInfoCard>

          {/* Photos & File Integrity */}
          <FarmerInfoCard
            title={tVer("sections.photos")}
            actions={
              <FarmerButton
                variant="secondary"
                size="sm"
                href={`/farmer/harvest?listingId=${supply.id}`}
              >
                <Camera className="h-3.5 w-3.5" />
                {tMy("captureEvidence")}
              </FarmerButton>
            }
          >
            {supply.images.length === 0 ? (
              <p className="text-xs text-[#64748B]">{tVer("noPhotos")}</p>
            ) : (
              <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {supply.images.map((img) => (
                  <div
                    key={img.id}
                    className="overflow-hidden rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]"
                  >
                    <SupplyEvidenceImageThumb
                      listingId={supply.id}
                      imageId={img.id}
                      alt={img.originalFileName || `Evidence #${img.id}`}
                      className="h-44 w-full"
                    />
                    <div className="space-y-1.5 p-3 text-xs">
                      <div className="flex items-center justify-between gap-2">
                        <FarmerStatusBadge
                          tone={img.evidenceSource === "CAMERA_CAPTURE" ? "success" : "warning"}
                        >
                          {img.evidenceSource === "CAMERA_CAPTURE"
                            ? tVer("sourceCamera")
                            : tVer("sourceUpload")}
                        </FarmerStatusBadge>
                        <button
                          type="button"
                          disabled={saving}
                          onClick={() => void handleDeleteImage(img.id)}
                          className="text-rose-600 hover:underline disabled:opacity-50"
                        >
                          {tCommon("delete")}
                        </button>
                      </div>
                      <p className="truncate font-mono text-[11px] text-[#64748B]">
                        SHA-256: {img.sha256Hash ? img.sha256Hash.slice(0, 16) : "-"}…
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

          {/* Owner Location Evidence & Inspections & History */}
          <div className="grid gap-6 lg:grid-cols-2">
            <FarmerInfoCard title={tVer("sections.location")}>
              <p className="mb-3 text-xs text-[#64748B]">{tHarvest("privacyBanner")}</p>
              {supply.locationEvidence.length === 0 ? (
                <p className="text-xs text-[#64748B]">{tVer("noLocation")}</p>
              ) : (
                <ul className="space-y-2.5 text-xs">
                  {supply.locationEvidence.map((loc) => (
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

            <FarmerInfoCard title={tVer("sections.inspections")}>
              <p className="mb-3 text-xs text-[#64748B]">{tVer("auditNote")}</p>
              {supply.inspections.length === 0 ? (
                <p className="text-xs text-[#64748B]">{tVer("noInspections")}</p>
              ) : (
                <ul className="space-y-2.5 text-xs">
                  {supply.inspections.map((ins) => (
                    <li
                      key={ins.id}
                      className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3"
                    >
                      <div className="flex items-center justify-between gap-2">
                        <span className="inline-flex items-center gap-1.5 font-semibold text-[#1E2933]">
                          <ShieldCheck className="h-3.5 w-3.5 text-[#168653]" />
                          {ins.gradeObserved || supply.quality}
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

          <div className="grid gap-6 lg:grid-cols-2">
            <FarmerInfoCard title={tVer("sections.history")}>
              <ul className="divide-y divide-[#E5EAE5] text-xs">
                {supply.statusHistory.map((h) => (
                  <li key={h.id} className="flex items-center justify-between gap-2 py-2.5">
                    <div>
                      <FarmerStatusBadge tone={supplyStatusTone(h.toStatus)}>
                        {statusLabel(h.toStatus)}
                      </FarmerStatusBadge>
                      {h.reason && <p className="mt-1 text-[#64748B]">{h.reason}</p>}
                    </div>
                    <span className="text-[#64748B]">{formatDateTime(h.changedAt, "-")}</span>
                  </li>
                ))}
              </ul>
            </FarmerInfoCard>

            <FarmerInfoCard title={tVer("sections.audit")}>
              <ul className="divide-y divide-[#E5EAE5] text-xs">
                {supply.auditHistory.map((a) => (
                  <li key={a.id} className="flex items-center justify-between gap-2 py-2.5">
                    <span className="font-mono font-medium text-[#1E2933]">{a.action}</span>
                    <span className="text-[#64748B]">{formatDateTime(a.occurredAt, "-")}</span>
                  </li>
                ))}
              </ul>
            </FarmerInfoCard>
          </div>
        </>
      )}

      <FarmerConfirmDialog
        open={confirmDeleteOpen}
        title={tCommon("confirmDelete")}
        description={tMy("deletePrompt", {
          name: supply?.cropName || supply?.productName || "",
        })}
        cancelLabel={tCommon("cancel")}
        confirmLabel={tCommon("delete")}
        destructive
        onCancel={() => setConfirmDeleteOpen(false)}
        onConfirm={() => void handleDeleteListing()}
      />
    </div>
  );
}
