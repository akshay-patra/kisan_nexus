"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useMemo, useState } from "react";
import {
  ArrowLeft,
  ArrowRight,
  Camera,
  CheckCircle2,
  FileCheck2,
  IndianRupee,
  MapPin,
  Package,
  Sprout,
  Calendar,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { ALL_QUANTITY_UNITS, type QuantityUnit } from "@/lib/quantityUnits";
import {
  FarmerButton,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerSelect,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import { VerifiedHarvestCapturePanel } from "@/components/farmer/VerifiedHarvestCapturePanel";
import {
  fetchFarmerCrops,
  fetchFarmerFarms,
  type FarmerCropItem,
  type FarmerFarmItem,
  type ProductCatalogOption,
} from "@/lib/farmerStage4Api";
import {
  createSupplyStage5,
  Stage5ApiError,
  transitionSupplyStatus,
  updateSupplyStage5,
  type SupplyDetailDto,
} from "@/lib/farmerStage5Api";

function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

export default function AddFarmerSupply() {
  const router = useRouter();
  const t = useTranslations("farmer.stage5.addSupply");
  const tCommon = useTranslations("farmer.stage5.common");
  const tHarvest = useTranslations("farmer.stage5.verifiedHarvest");
  const tNav = useTranslations("farmer.portal");

  const [step, setStep] = useState(1);
  const [loadingContext, setLoadingContext] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [crops, setCrops] = useState<FarmerCropItem[]>([]);
  const [farms, setFarms] = useState<FarmerFarmItem[]>([]);
  const [productOptions, setProductOptions] = useState<ProductCatalogOption[]>([]);

  const [selectedCropId, setSelectedCropId] = useState("");
  const [selectedProductId, setSelectedProductId] = useState("");
  const [productName, setProductName] = useState("");
  const [cropVariety, setCropVariety] = useState("");
  const [selectedFarmId, setSelectedFarmId] = useState("");
  const [plotReference, setPlotReference] = useState("");
  const [location, setLocation] = useState("");
  const [quantityAvailable, setQuantityAvailable] = useState("");
  const [unit, setUnit] = useState<QuantityUnit>("QUINTAL");
  const [packagingDetails, setPackagingDetails] = useState("");
  const [expectedPricePerUnit, setExpectedPricePerUnit] = useState("");
  const [harvestDate, setHarvestDate] = useState(todayIso());
  const [availableFrom, setAvailableFrom] = useState(todayIso());
  const [availableUntil, setAvailableUntil] = useState("");
  const [quality, setQuality] = useState<"A" | "B" | "C">("A");
  const [description, setDescription] = useState("");

  const [draftListing, setDraftListing] = useState<SupplyDetailDto | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const loadContext = useCallback(async () => {
    setLoadingContext(true);
    setLoadError(null);
    try {
      const [cropRes, farmRes] = await Promise.all([fetchFarmerCrops(), fetchFarmerFarms()]);
      setCrops(cropRes.crops ?? []);
      setProductOptions(cropRes.productOptions ?? []);
      setFarms(farmRes.farms ?? []);

      if (farmRes.farms?.length && !selectedFarmId) {
        const firstFarm = farmRes.farms[0];
        setSelectedFarmId(String(firstFarm.id));
        const loc = [firstFarm.village, firstFarm.taluka, firstFarm.district, firstFarm.state]
          .filter(Boolean)
          .join(", ");
        if (loc) setLocation(loc);
      }
    } catch (err) {
      setLoadError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setLoadingContext(false);
    }
  }, [selectedFarmId, tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadContext();
    });
  return () => {
      cancelled = true;
    };
  }, [loadContext]);

  const stepsMeta = useMemo(
    () => [
      { id: 1, title: t("steps.s1"), icon: Sprout },
      { id: 2, title: t("steps.s2"), icon: MapPin },
      { id: 3, title: t("steps.s3"), icon: Package },
      { id: 4, title: t("steps.s4"), icon: IndianRupee },
      { id: 5, title: t("steps.s5"), icon: Calendar },
      { id: 6, title: t("steps.s6"), icon: FileCheck2 },
      { id: 7, title: t("steps.s7"), icon: Camera },
      { id: 8, title: t("steps.s8"), icon: CheckCircle2 },
    ],
    [t]
  );

  const handleSelectCrop = (cropIdStr: string) => {
    setSelectedCropId(cropIdStr);
    const crop = crops.find((c) => String(c.id) === cropIdStr);
    if (!crop) return;
    if (crop.productId) setSelectedProductId(String(crop.productId));
    setProductName(crop.cropName);
    if (crop.cropVariety) setCropVariety(crop.cropVariety);
    if (crop.plotReference) setPlotReference(crop.plotReference);
    if (crop.farmId) handleSelectFarm(String(crop.farmId));
    if (crop.actualHarvestDate || crop.expectedHarvestDate) {
      setHarvestDate(crop.actualHarvestDate || crop.expectedHarvestDate || todayIso());
    }
  };

  const handleSelectProduct = (prodIdStr: string) => {
    setSelectedProductId(prodIdStr);
    const prod = productOptions.find((p) => String(p.id) === prodIdStr);
    if (prod) {
      setProductName(prod.name);
    } else if (!prodIdStr) {
      setProductName("");
    }
  };

  const handleCustomProductNameChange = (value: string) => {
    setProductName(value);
    const trimmed = value.trim().toLowerCase();
    const matched = productOptions.find((p) => p.name.trim().toLowerCase() === trimmed);
    setSelectedProductId(matched ? String(matched.id) : "");
  };

  const handleSelectFarm = (farmIdStr: string) => {
    setSelectedFarmId(farmIdStr);
    const farm = farms.find((f) => String(f.id) === farmIdStr);
    if (!farm) return;
    const readable = [farm.village, farm.taluka, farm.district, farm.state]
      .filter(Boolean)
      .join(", ");
    if (readable) {
      setLocation(readable);
    } else if (farm.farmAddress) {
      setLocation(farm.farmAddress);
    }
  };

  const stepValid = useMemo(() => {
    if (step === 1) {
      return Boolean(selectedCropId || selectedProductId || productName.trim());
    }
    if (step === 2) {
      return Boolean(location.trim() || selectedFarmId);
    }
    if (step === 3) {
      return Number(quantityAvailable) > 0;
    }
    if (step === 4) {
      return Number(expectedPricePerUnit) > 0;
    }
    if (step === 5) {
      if (availableFrom && availableUntil && availableUntil < availableFrom) {
        return false;
      }
      return Boolean(availableFrom);
    }
    return true;
  }, [
    step,
    selectedCropId,
    selectedProductId,
    productName,
    location,
    selectedFarmId,
    quantityAvailable,
    expectedPricePerUnit,
    availableFrom,
    availableUntil,
  ]);

  const allRequiredValid =
    Boolean(selectedCropId || selectedProductId || productName.trim()) &&
    Number(quantityAvailable) > 0 &&
    Number(expectedPricePerUnit) > 0 &&
    Boolean(availableFrom) &&
    !(availableUntil && availableUntil < availableFrom);

  const persistSupply = async (mode: "draft" | "submit" | "capture") => {
    if (!allRequiredValid) return;
    setSubmitting(true);
    setFeedback(null);
    try {
      const saveAsDraft = mode === "draft" || mode === "capture";
      let saved: SupplyDetailDto;
      if (draftListing) {
        saved = await updateSupplyStage5(draftListing.id, {
          cropId: selectedCropId ? Number(selectedCropId) : null,
          farmId: selectedFarmId ? Number(selectedFarmId) : null,
          cropVariety: cropVariety.trim() || undefined,
          plotReference: plotReference.trim() || undefined,
          quantityAvailable: Number(quantityAvailable),
          unit,
          expectedPricePerUnit: Number(expectedPricePerUnit),
          quality,
          location: location.trim() || undefined,
          packagingDetails: packagingDetails.trim() || undefined,
          description: description.trim() || undefined,
          harvestDate: harvestDate || null,
          availableFrom: availableFrom || null,
          availableUntil: availableUntil || null,
        });
        if (!saveAsDraft && saved.status === "DRAFT") {
          saved = await transitionSupplyStatus(
            saved.id,
            "PENDING_VERIFICATION",
            "Submitted supply listing for verification"
          );
        }
      } else {
        const selectedCatalogOption = productOptions.find(
          (p) => String(p.id) === selectedProductId
        );
        const catalogMatchesInput =
          selectedCatalogOption &&
          (!productName.trim() ||
            selectedCatalogOption.name.trim().toLowerCase() ===
              productName.trim().toLowerCase());
        saved = await createSupplyStage5({
          cropId: selectedCropId ? Number(selectedCropId) : null,
          farmId: selectedFarmId ? Number(selectedFarmId) : null,
          productId: catalogMatchesInput ? Number(selectedProductId) : null,
          productName: productName.trim() || undefined,
          cropVariety: cropVariety.trim() || undefined,
          plotReference: plotReference.trim() || undefined,
          quantityAvailable: Number(quantityAvailable),
          unit,
          expectedPricePerUnit: Number(expectedPricePerUnit),
          currency: "INR",
          quality,
          location: location.trim() || undefined,
          packagingDetails: packagingDetails.trim() || undefined,
          description: description.trim() || undefined,
          harvestDate: harvestDate || null,
          availableFrom: availableFrom || null,
          availableUntil: availableUntil || null,
          saveAsDraft,
        });
      }

      setDraftListing(saved);
      if (mode === "capture") {
        setStep(7);
        setFeedback({ tone: "success", message: t("createdSuccess") });
      } else {
        setFeedback({ tone: "success", message: t("createdSuccess") });
        router.push(`/farmer/supply/${saved.id}`);
      }
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage5ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSubmitting(false);
    }
  };

  const estimatedValue =
    Number(quantityAvailable) > 0 && Number(expectedPricePerUnit) > 0
      ? Number(quantityAvailable) * Number(expectedPricePerUnit)
      : 0;

  // Commented by agent, reason: Fix 404 RSC prefetch by pointing Dashboard breadcrumb to /farmer/dashboard instead of non-existent /farmer
  // { label: tNav("items.dashboard"), href: "/farmer" },
  // End commented by agent
  return (
    <div className="mx-auto max-w-5xl space-y-6">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: tNav("items.mySupplies"), href: "/farmer/supply" },
          { label: t("title") },
        ]}
        badge={
          <FarmerStatusBadge tone="info">{t("stepLabel", { step })}</FarmerStatusBadge>
        }
      />

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      {loadingContext ? (
        <FarmerLoadingState rows={3} />
      ) : loadError ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={loadError}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadContext()}
        />
      ) : (
        <>
          {/* 8-Step Horizontal Stepper */}
          <div className="grid grid-cols-2 gap-2 rounded-2xl border border-[#E5EAE5] bg-white p-3 sm:grid-cols-4 lg:grid-cols-8">
            {stepsMeta.map((item) => {
              const Icon = item.icon;
              const isCurrent = item.id === step;
              const isDone = item.id < step;

  return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setStep(item.id)}
                  className={`flex flex-col items-center gap-1.5 rounded-xl px-2 py-2.5 text-center text-xs transition-all ${
                    isCurrent
                      ? "bg-[#174B35] font-semibold text-white shadow-xs"
                      : isDone
                        ? "bg-[#EAF7EF] font-semibold text-[#174B35]"
                        : "bg-[#F6F8F5] text-[#64748B] hover:bg-[#EAF7EF]/50"
                  }`}
                >
                  <Icon className="h-4 w-4 shrink-0" />
                  <span className="line-clamp-2 leading-tight">{item.title}</span>
                </button>
              );
            })}
          </div>

          <FarmerInfoCard
            title={`${step}. ${stepsMeta[step - 1].title}`}
            subtitle={t("stepLabel", { step })}
          >
            {/* Step 1: Crop Selection */}
            {step === 1 && (
              <div className="space-y-4">
                <p className="text-xs text-[#64748B]">{t("optionalCropNote")}</p>
                <div className="grid gap-4 sm:grid-cols-2">
                  <FarmerSelect
                    label={t("fields.registeredCrop")}
                    value={selectedCropId}
                    onChange={(e) => handleSelectCrop(e.target.value)}
                  >
                    <option value="">{tCommon("notProvided")}</option>
                    {crops.map((crop) => (
                      <option key={crop.id} value={crop.id}>
                        {crop.cropName}
                        {crop.cropVariety ? ` (${crop.cropVariety})` : ""}
                        {crop.farmName ? ` — ${crop.farmName}` : ""}
                      </option>
                    ))}
                  </FarmerSelect>

                  <FarmerSelect
                    label={t("fields.produceName")}
                    value={selectedProductId}
                    onChange={(e) => handleSelectProduct(e.target.value)}
                  >
                    <option value="">{tCommon("notProvided")}</option>
                    {productOptions.map((opt) => (
                      <option key={opt.id} value={opt.id}>
                        {opt.name}
                      </option>
                    ))}
                  </FarmerSelect>

                  <FarmerInput
                    label={t("fields.produceName")}
                    value={productName}
                    onChange={(e) => handleCustomProductNameChange(e.target.value)}
                    placeholder="Wheat / Onion / Tomato"
                  />

                  <FarmerInput
                    label={t("fields.cropVariety")}
                    value={cropVariety}
                    onChange={(e) => setCropVariety(e.target.value)}
                    placeholder="Lokwan / Nashik Red"
                  />
                </div>
                <div>
                  <Link
                    href="/farmer/crops"
                    className="text-xs font-semibold text-[#168653] hover:underline"
                  >
                    {t("registerMissingCrop")} →
                  </Link>
                </div>
              </div>
            )}

            {/* Step 2: Farm & Plot */}
            {step === 2 && (
              <div className="space-y-4">
                <div className="grid gap-4 sm:grid-cols-2">
                  <FarmerSelect
                    label={t("fields.registeredFarm")}
                    value={selectedFarmId}
                    onChange={(e) => handleSelectFarm(e.target.value)}
                  >
                    <option value="">{tCommon("notProvided")}</option>
                    {farms.map((farm) => (
                      <option key={farm.id} value={farm.id}>
                        {farm.farmName} ({farm.village || farm.district || farm.totalArea})
                      </option>
                    ))}
                  </FarmerSelect>

                  <FarmerInput
                    label={t("fields.plotReference")}
                    value={plotReference}
                    onChange={(e) => setPlotReference(e.target.value)}
                    placeholder="Plot B2 / Gat 14"
                  />

                  <div className="sm:col-span-2">
                    <FarmerInput
                      label={t("fields.readableLocation")}
                      icon={MapPin}
                      value={location}
                      onChange={(e) => setLocation(e.target.value)}
                      placeholder="Lasalgaon, Nashik, Maharashtra"
                    />
                  </div>
                </div>
                <div>
                  <Link
                    href="/farmer/farms"
                    className="text-xs font-semibold text-[#168653] hover:underline"
                  >
                    {t("registerMissingFarm")} →
                  </Link>
                </div>
              </div>
            )}

            {/* Step 3: Quantity */}
            {step === 3 && (
              <div className="grid gap-4 sm:grid-cols-2">
                <FarmerInput
                  label={t("fields.quantityAvailable")}
                  type="number"
                  min="0.01"
                  step="0.01"
                  value={quantityAvailable}
                  onChange={(e) => setQuantityAvailable(e.target.value)}
                  placeholder="25"
                />
                <FarmerSelect
                  label={t("fields.unit")}
                  value={unit}
                  onChange={(e) => setUnit(e.target.value as QuantityUnit)}
                >
                  {ALL_QUANTITY_UNITS.map((u) => (
                    <option key={u} value={u}>
                      {u}
                    </option>
                  ))}
                </FarmerSelect>
                <div className="sm:col-span-2">
                  <FarmerInput
                    label={t("fields.packagingDetails")}
                    value={packagingDetails}
                    onChange={(e) => setPackagingDetails(e.target.value)}
                    placeholder="50 kg ventilated jute sacks"
                  />
                </div>
              </div>
            )}

            {/* Step 4: Pricing */}
            {step === 4 && (
              <div className="space-y-4">
                <div className="grid gap-4 sm:grid-cols-2">
                  <FarmerInput
                    label={`${t("fields.expectedPrice")} (₹ / ${unit})`}
                    type="number"
                    min="0.01"
                    step="0.01"
                    icon={IndianRupee}
                    value={expectedPricePerUnit}
                    onChange={(e) => setExpectedPricePerUnit(e.target.value)}
                    placeholder="2400"
                  />
                  <FarmerInput
                    label={t("fields.currency")}
                    value="INR (₹)"
                    disabled
                  />
                </div>
                {estimatedValue > 0 && (
                  <div className="rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 px-4 py-3 text-sm font-semibold text-[#174B35]">
                    ₹{estimatedValue.toLocaleString("en-IN", { maximumFractionDigits: 2 })} (
                    {quantityAvailable} {unit} × ₹{expectedPricePerUnit})
                  </div>
                )}
              </div>
            )}

            {/* Step 5: Harvest & Dates */}
            {step === 5 && (
              <div className="grid gap-4 sm:grid-cols-3">
                <FarmerInput
                  label={t("fields.harvestDate")}
                  type="date"
                  value={harvestDate}
                  onChange={(e) => setHarvestDate(e.target.value)}
                />
                <FarmerInput
                  label={t("fields.availableFrom")}
                  type="date"
                  value={availableFrom}
                  onChange={(e) => setAvailableFrom(e.target.value)}
                />
                <FarmerInput
                  label={t("fields.availableUntil")}
                  type="date"
                  value={availableUntil}
                  min={availableFrom || undefined}
                  onChange={(e) => setAvailableUntil(e.target.value)}
                />
              </div>
            )}

            {/* Step 6: Product Info */}
            {step === 6 && (
              <div className="space-y-4">
                <div className="sm:w-64">
                  <FarmerSelect
                    label={t("fields.quality")}
                    value={quality}
                    onChange={(e) => setQuality(e.target.value as "A" | "B" | "C")}
                  >
                    <option value="A">Grade A</option>
                    <option value="B">Grade B</option>
                    <option value="C">Grade C</option>
                  </FarmerSelect>
                </div>
                <div>
                  <label className="mb-1.5 block text-sm font-medium text-[#1E2933]">
                    {t("fields.description")}
                  </label>
                  <textarea
                    rows={4}
                    value={description}
                    onChange={(e) => setDescription(e.target.value)}
                    placeholder="Sun-cured harvest, sorted by size, moisture checked..."
                    className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] outline-none focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF]"
                  />
                </div>
              </div>
            )}

            {/* Step 7: Camera & Images */}
            {step === 7 && (
              <div className="space-y-4">
                <FarmerFeedbackBanner tone="info" message={t("cameraNote")} />
                {draftListing ? (
                  <VerifiedHarvestCapturePanel
                    key={draftListing.id}
                    supply={draftListing}
                    onSubmitted={(res) => setDraftListing(res.supply)}
                  />
                ) : (
                  <div className="rounded-2xl border border-dashed border-[#168653]/35 bg-[#EAF7EF]/40 p-5 text-center">
                    <Camera className="mx-auto h-8 w-8 text-[#168653]" />
                    <p className="mt-2 text-sm font-semibold text-[#174B35]">
                      {tHarvest("startSession")}
                    </p>
                    <p className="mt-1 text-xs text-[#64748B]">{t("cameraNote")}</p>
                    <div className="mt-4 flex flex-wrap justify-center gap-3">
                      <FarmerButton
                        disabled={!allRequiredValid || submitting}
                        onClick={() => void persistSupply("capture")}
                      >
                        <Camera className="h-4 w-4" />
                        {t("submitWithEvidence")}
                      </FarmerButton>
                    </div>
                  </div>
                )}
              </div>
            )}

            {/* Step 8: Review & Submit */}
            {step === 8 && (
              <div className="space-y-5">
                <div className="grid gap-3 rounded-2xl border border-[#E5EAE5] bg-[#F6F8F5] p-4 text-sm sm:grid-cols-2">
                  <div>
                    <p className="text-xs text-[#64748B]">{t("fields.produceName")}</p>
                    <p className="font-semibold text-[#1E2933]">
                      {productName || tCommon("notProvided")}{" "}
                      {cropVariety ? `(${cropVariety})` : ""}
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-[#64748B]">{t("fields.readableLocation")}</p>
                    <p className="font-semibold text-[#1E2933]">
                      {location || tCommon("notProvided")}
                      {plotReference ? ` · ${plotReference}` : ""}
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-[#64748B]">{t("fields.quantityAvailable")}</p>
                    <p className="font-semibold text-[#1E2933]">
                      {quantityAvailable || "0"} {unit}
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-[#64748B]">{t("fields.expectedPrice")}</p>
                    <p className="font-semibold text-[#174B35]">
                      ₹{expectedPricePerUnit || "0"} / {unit}
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-[#64748B]">{t("fields.harvestDate")}</p>
                    <p className="font-semibold text-[#1E2933]">
                      {harvestDate || tCommon("notProvided")} ({availableFrom} →{" "}
                      {availableUntil || tCommon("notProvided")})
                    </p>
                  </div>
                  <div>
                    <p className="text-xs text-[#64748B]">{t("fields.quality")}</p>
                    <p className="font-semibold text-[#1E2933]">Grade {quality}</p>
                  </div>
                </div>

                {draftListing && (
                  <FarmerFeedbackBanner
                    tone="success"
                    message={`${tHarvest("submitSuccess")} (${draftListing.images.length})`}
                  />
                )}

                <div className="flex flex-wrap items-center justify-end gap-3">
                  <FarmerButton
                    variant="secondary"
                    disabled={!allRequiredValid || submitting}
                    onClick={() => void persistSupply("draft")}
                  >
                    {submitting ? tCommon("saving") : t("saveDraft")}
                  </FarmerButton>
                  <FarmerButton
                    variant="secondary"
                    disabled={!allRequiredValid || submitting}
                    onClick={() => void persistSupply("capture")}
                  >
                    <Camera className="h-4 w-4" />
                    {t("submitWithEvidence")}
                  </FarmerButton>
                  <FarmerButton
                    disabled={!allRequiredValid || submitting}
                    onClick={() => void persistSupply("submit")}
                  >
                    <CheckCircle2 className="h-4 w-4" />
                    {submitting ? tCommon("saving") : t("submitSupply")}
                  </FarmerButton>
                </div>
              </div>
            )}

            {/* Step Navigation Footer */}
            <div className="mt-6 flex items-center justify-between border-t border-[#E5EAE5] pt-4">
              <FarmerButton
                variant="secondary"
                disabled={step <= 1}
                onClick={() => setStep((s) => Math.max(1, s - 1))}
              >
                <ArrowLeft className="h-4 w-4" />
                {tCommon("previous")}
              </FarmerButton>
              {step < 8 && (
                <FarmerButton
                  disabled={!stepValid}
                  onClick={() => setStep((s) => Math.min(8, s + 1))}
                >
                  {tCommon("next")}
                  <ArrowRight className="h-4 w-4" />
                </FarmerButton>
              )}
            </div>
          </FarmerInfoCard>
        </>
      )}
    </div>
  );
}
