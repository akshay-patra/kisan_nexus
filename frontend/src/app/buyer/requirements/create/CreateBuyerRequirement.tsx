"use client";

import { useEffect, useMemo, useState } from "react";
import {
  ArrowLeft,
  ArrowRight,
  Check,
  ClipboardCheck,
  Info,
  LoaderCircle,
  Save,
} from "lucide-react";
import { BuyerButton, BuyerSectionHeader, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  createBuyerRequirementDraft,
  fetchBuyerRequirementDetails,
  fetchBuyerRequirementProducts,
  publishBuyerRequirement,
  updateBuyerRequirementStage6,
  type BuyerRequirementDetailsDto,
  type BuyerRequirementDraftPayload,
  type BuyerRequirementProductDto,
} from "@/lib/buyerPortalApi";

const STEPS = [
  "stepProduct",
  "stepQuality",
  "stepPricing",
  "stepDelivery",
  "stepAdditional",
  "stepReview",
] as const;

const INITIAL_FORM: BuyerRequirementDraftPayload = {
  productId: null,
  requestedQuantity: null,
  unit: "KG",
  targetPricePerUnit: null,
  targetPriceMinPerUnit: null,
  targetPriceMaxPerUnit: null,
  minQuality: null,
  maxQuality: null,
  varietyPreference: "",
  qualitySpecifications: "",
  moistureMaxPercent: null,
  packagingRequirements: "",
  qualityInspectionRequired: false,
  minimumAcceptableQuantity: null,
  pricePreference: "NEGOTIABLE",
  deliveryLocation: "",
  deliveryAddress: "",
  deliveryFrom: "",
  requiredBy: "",
  deliveryOrPickupMode: "FLEXIBLE",
  deliveryInstructions: "",
  deliveryWindow: "",
  buyerNotes: "",
  expiresAt: "",
};

const UNITS = ["KG", "QUINTAL", "TON", "LITRE", "PIECE", "DOZEN", "BAG", "BOX"];
const GRADES = ["A", "B", "C"];

export default function CreateBuyerRequirement() {
  const t = useTranslations("buyer.createRequirement");
  const [products, setProducts] = useState<BuyerRequirementProductDto[]>([]);
  const [form, setForm] = useState<BuyerRequirementDraftPayload>(INITIAL_FORM);
  const [step, setStep] = useState(0);
  const [requirementId, setRequirementId] = useState<number | null>(null);
  const [savedStatus, setSavedStatus] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);

  useEffect(() => {
    let cancelled = false;
    void (async () => {
      const search = new URLSearchParams(window.location.search);
      const rawId = Number(search.get("id"));
      const editId = Number.isSafeInteger(rawId) && rawId > 0 ? rawId : null;
      try {
        const [catalog, details] = await Promise.all([
          fetchBuyerRequirementProducts(),
          editId ? fetchBuyerRequirementDetails(editId) : Promise.resolve(null),
        ]);
        if (cancelled) return;
        setProducts(catalog);
        if (details) {
          setRequirementId(editId);
          setSavedStatus(details.overview.status);
          setForm(fromDetails(details));
        }
      } catch (loadError) {
        if (!cancelled) {
          setError(loadError instanceof Error ? loadError.message : t("loadingRequirement"));
        }
      } finally {
        if (!cancelled) setLoading(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [t]);

  const categories = useMemo(
    () => [...new Set(products.map((product) => product.category).filter((value): value is string => Boolean(value)))],
    [products]
  );
  const selectedProduct = products.find((product) => product.id === form.productId) ?? null;
  const category = selectedProduct?.category ?? "";
  const categoryProducts = products.filter((product) => !category || product.category === category);
  const stepTitles = STEPS.map((key) => t(key));

  const update = <K extends keyof BuyerRequirementDraftPayload>(
    key: K,
    value: BuyerRequirementDraftPayload[K]
  ) => {
    setForm((current) => ({ ...current, [key]: value }));
    setError(null);
    setSuccess(null);
  };

  const selectProduct = (value: string) => {
    const productId = value ? Number(value) : null;
    const product = products.find((item) => item.id === productId);
    setForm((current) => ({
      ...current,
      productId,
      varietyPreference: current.varietyPreference || product?.variety || "",
      unit: product?.baseUnit || current.unit || "KG",
      minQuality: current.minQuality || product?.defaultGrade || null,
    }));
    setError(null);
    setSuccess(null);
  };

  const validationKey = (targetStep: number): string | null => {
    if (targetStep === 0) {
      if (!form.productId) return "productRequiredError";
      if (!form.requestedQuantity || form.requestedQuantity <= 0) return "quantityError";
      if (!form.unit) return "stepRequiredError";
    }
    if (targetStep === 1 && !form.minQuality) return "qualityError";
    if (targetStep === 2) {
      const minimum = form.targetPriceMinPerUnit;
      const maximum = form.targetPriceMaxPerUnit;
      if (minimum != null && maximum != null && minimum > maximum) return "priceRangeError";
    }
    if (targetStep === 3) {
      if (!form.deliveryLocation?.trim()) return "locationError";
      if (!form.requiredBy || form.requiredBy < localDateToday()) return "dateError";
      if (form.deliveryFrom && form.deliveryFrom > form.requiredBy) return "dateError";
      if (form.expiresAt && form.expiresAt < localDateToday()) return "dateError";
    }
    if (targetStep === 1 && form.moistureMaxPercent != null
      && (form.moistureMaxPercent < 0 || form.moistureMaxPercent > 100)) {
      return "moistureError";
    }
    return null;
  };

  const goNext = () => {
    const issue = validationKey(step);
    if (issue) {
      setError(t(issue));
      return;
    }
    setError(null);
    setStep((current) => Math.min(STEPS.length - 1, current + 1));
  };

  const saveDraft = async () => {
    setSubmitting(true);
    setError(null);
    setSuccess(null);
    try {
      const saved = requirementId
        ? await updateBuyerRequirementStage6(requirementId, form)
        : await createBuyerRequirementDraft(form);
      setRequirementId(saved.overview.id);
      setSavedStatus(saved.overview.status);
      setSuccess(t(requirementId ? "requirementUpdated" : "draftSaved"));
    } catch (saveError) {
      setError(saveError instanceof Error ? saveError.message : t("draftSaved"));
    } finally {
      setSubmitting(false);
    }
  };

  const publish = async () => {
    for (let index = 0; index <= 3; index += 1) {
      const issue = validationKey(index);
      if (issue) {
        setStep(index);
        setError(t(issue));
        return;
      }
    }
    setSubmitting(true);
    setError(null);
    setSuccess(null);
    try {
      let id = requirementId;
      let status = savedStatus;
      if (id) {
        const updated = await updateBuyerRequirementStage6(id, form);
        status = updated.overview.status;
      } else {
        const saved = await createBuyerRequirementDraft(form);
        id = saved.overview.id;
        status = saved.overview.status;
        setRequirementId(id);
      }
      if (status === "DRAFT" && id) {
        const published = await publishBuyerRequirement(id);
        setSavedStatus(published.overview.status);
      } else {
        setSavedStatus(status);
      }
      setSuccess(t("published"));
    } catch (publishError) {
      setError(publishError instanceof Error ? publishError.message : t("publishRequirement"));
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) {
    return (
      <main className="mx-auto max-w-[1080px] p-4 sm:p-6 lg:p-8">
        <div className="flex items-center gap-2 rounded-2xl bg-white p-6 text-sm text-[#64748B]">
          <LoaderCircle className="h-4 w-4 animate-spin" />
          {requirementId ? t("loadingRequirement") : t("loadingProducts")}
        </div>
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-[1080px] space-y-5 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader
        eyebrow={t("eyebrow")}
        title={t("heading")}
        subtitle={t("subtitle")}
        action={
          <BuyerButton href="/buyer/requirements" variant="secondary" size="sm">
            <ArrowLeft className="h-4 w-4" />
            {t("viewRequirements")}
          </BuyerButton>
        }
      />

      {error && <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
      {success && (
        <div role="status" className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#168653]/25 bg-[#EAF7EF] p-3 text-sm text-[#174B35]">
          <span>{success}</span>
          {requirementId && (
            <BuyerButton href={`/buyer/requirements/${requirementId}`} variant="secondary" size="sm">
              {t("viewRequirements")}
            </BuyerButton>
          )}
        </div>
      )}
      {products.length === 0 ? (
        <div role="alert" className="rounded-2xl border border-amber-200 bg-amber-50 p-5 text-sm text-amber-900">
          {t("productRequiredError")}
        </div>
      ) : (
        <>
          <div className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-6">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <p className="text-xs font-semibold text-[#64748B]">
                {t("stepNumber", { current: step + 1 })}
              </p>
              {savedStatus && <BuyerStatusBadge status={savedStatus} />}
            </div>
            <div className="h-2 overflow-hidden rounded-full bg-[#EAF7EF]">
              <div
                className="h-full rounded-full bg-[#168653] transition-all"
                style={{ width: `${((step + 1) / STEPS.length) * 100}%` }}
              />
            </div>
            <nav aria-label={t("heading")} className="grid grid-cols-3 gap-2 sm:grid-cols-6">
              {stepTitles.map((title, index) => (
                <button
                  type="button"
                  key={title}
                  onClick={() => index <= step && setStep(index)}
                  disabled={index > step}
                  aria-current={index === step ? "step" : undefined}
                  className={`flex min-h-11 items-center gap-1.5 rounded-xl border px-2 py-2 text-left text-[10px] font-semibold sm:text-xs ${
                    index === step
                      ? "border-[#168653]/40 bg-[#EAF7EF] text-[#174B35]"
                      : index < step
                        ? "border-[#E5EAE5] bg-white text-[#475569]"
                        : "cursor-not-allowed border-[#E5EAE5] bg-[#F6F8F5] text-[#94A3B8]"
                  }`}
                >
                  {index < step ? <Check className="h-3.5 w-3.5 shrink-0" /> : <span>{index + 1}.</span>}
                  <span>{title}</span>
                </button>
              ))}
            </nav>

            <section className="min-h-[320px] space-y-4 pt-3">
              <h2 className="text-base font-bold text-[#174B35]">{stepTitles[step]}</h2>
              {step === 0 && (
                <div className="grid gap-4 sm:grid-cols-2">
                  <Field label={t("categoryLabel")}>
                    <select
                      value={category}
                      onChange={(event) => {
                        const nextProduct = products.find((product) => product.category === event.target.value);
                        setForm((current) => ({
                          ...current,
                          productId: nextProduct?.id ?? null,
                          varietyPreference: nextProduct?.variety ?? "",
                          unit: nextProduct?.baseUnit ?? "KG",
                          minQuality: nextProduct?.defaultGrade ?? null,
                        }));
                      }}
                      className={inputClass}
                    >
                      <option value="">{t("productPlaceholder")}</option>
                      {categories.map((item) => <option key={item} value={item}>{item}</option>)}
                    </select>
                  </Field>
                  <Field label={t("productLabel")}>
                    <select value={form.productId ?? ""} onChange={(event) => selectProduct(event.target.value)} className={inputClass}>
                      <option value="">{t("productPlaceholder")}</option>
                      {categoryProducts.map((product) => (
                        <option key={product.id} value={product.id}>{product.name}</option>
                      ))}
                    </select>
                  </Field>
                  <Field label={t("varietyLabel")}>
                    <input value={form.varietyPreference ?? ""} onChange={(event) => update("varietyPreference", event.target.value)} maxLength={120} className={inputClass} />
                  </Field>
                  <Field label={t("quantityRequiredLabel")}>
                    <input
                      type="number"
                      min="0.001"
                      step="0.001"
                      value={form.requestedQuantity ?? ""}
                      onChange={(event) => update("requestedQuantity", numberOrNull(event.target.value))}
                      className={inputClass}
                    />
                  </Field>
                  <Field label={t("unitLabel")}>
                    <select value={form.unit ?? "KG"} onChange={(event) => update("unit", event.target.value)} className={inputClass}>
                      {UNITS.map((unit) => <option key={unit} value={unit}>{unit}</option>)}
                    </select>
                  </Field>
                </div>
              )}
              {step === 1 && (
                <div className="grid gap-4 sm:grid-cols-2">
                  <Field label={t("requiredQualityLabel")}>
                    <select value={form.minQuality ?? ""} onChange={(event) => update("minQuality", event.target.value || null)} className={inputClass}>
                      <option value="">{t("requiredQualityPlaceholder")}</option>
                      {GRADES.map((grade) => <option key={grade} value={grade}>Grade {grade}</option>)}
                    </select>
                  </Field>
                  <Field label={t("maxQualityLabel")}>
                    <select value={form.maxQuality ?? ""} onChange={(event) => update("maxQuality", event.target.value || null)} className={inputClass}>
                      <option value="">—</option>
                      {GRADES.map((grade) => <option key={grade} value={grade}>Grade {grade}</option>)}
                    </select>
                  </Field>
                  <Field label={t("qualitySpecificationsLabel")} className="sm:col-span-2">
                    <textarea rows={3} value={form.qualitySpecifications ?? ""} onChange={(event) => update("qualitySpecifications", event.target.value)} maxLength={1000} className={inputClass} />
                  </Field>
                  <Field label={t("moistureMaxLabel")}>
                    <input type="number" min="0" max="100" step="0.01" value={form.moistureMaxPercent ?? ""} onChange={(event) => update("moistureMaxPercent", numberOrNull(event.target.value))} className={inputClass} />
                  </Field>
                  <Field label={t("packagingLabel")}>
                    <input value={form.packagingRequirements ?? ""} onChange={(event) => update("packagingRequirements", event.target.value)} maxLength={300} className={inputClass} />
                  </Field>
                  <label className="flex items-center gap-2 text-sm text-[#475569] sm:col-span-2">
                    <input type="checkbox" checked={Boolean(form.qualityInspectionRequired)} onChange={(event) => update("qualityInspectionRequired", event.target.checked)} className="h-4 w-4 accent-[#168653]" />
                    {t("inspectionRequiredLabel")}
                  </label>
                </div>
              )}
              {step === 2 && (
                <div className="grid gap-4 sm:grid-cols-2">
                  <Field label={t("targetPriceLabel")}>
                    <input type="number" min="0.01" step="0.01" value={form.targetPricePerUnit ?? ""} onChange={(event) => update("targetPricePerUnit", numberOrNull(event.target.value))} className={inputClass} />
                  </Field>
                  <Field label={t("pricePreferenceLabel")}>
                    <select value={form.pricePreference ?? "NEGOTIABLE"} onChange={(event) => update("pricePreference", event.target.value as "FIXED" | "NEGOTIABLE")} className={inputClass}>
                      <option value="FIXED">{t("fixedPrice")}</option>
                      <option value="NEGOTIABLE">{t("negotiablePrice")}</option>
                    </select>
                  </Field>
                  <Field label={t("minimumPriceLabel")}>
                    <input type="number" min="0.01" step="0.01" value={form.targetPriceMinPerUnit ?? ""} onChange={(event) => update("targetPriceMinPerUnit", numberOrNull(event.target.value))} className={inputClass} />
                  </Field>
                  <Field label={t("maximumPriceLabel")}>
                    <input type="number" min="0.01" step="0.01" value={form.targetPriceMaxPerUnit ?? ""} onChange={(event) => update("targetPriceMaxPerUnit", numberOrNull(event.target.value))} className={inputClass} />
                  </Field>
                  <Field label={t("minimumAcceptableQuantityLabel")}>
                    <input type="number" min="0.001" step="0.001" value={form.minimumAcceptableQuantity ?? ""} onChange={(event) => update("minimumAcceptableQuantity", numberOrNull(event.target.value))} className={inputClass} />
                  </Field>
                  <p className="rounded-xl bg-[#F6F8F5] p-3 text-xs leading-5 text-[#64748B] sm:col-span-2">
                    {t("targetPriceLabel")}: {form.targetPricePerUnit ? `₹${form.targetPricePerUnit} / ${form.unit}` : "—"}
                  </p>
                </div>
              )}
              {step === 3 && (
                <div className="grid gap-4 sm:grid-cols-2">
                  <Field label={t("deliveryLocationLabel")}>
                    <input value={form.deliveryLocation ?? ""} onChange={(event) => update("deliveryLocation", event.target.value)} maxLength={500} placeholder={t("deliveryLocationPlaceholder")} className={inputClass} />
                  </Field>
                  <Field label={t("deliveryAddressLabel")}>
                    <textarea rows={2} value={form.deliveryAddress ?? ""} onChange={(event) => update("deliveryAddress", event.target.value)} maxLength={1000} className={inputClass} />
                  </Field>
                  <Field label={t("deliveryFromLabel")}>
                    <input type="date" value={form.deliveryFrom ?? ""} onChange={(event) => update("deliveryFrom", event.target.value)} className={inputClass} />
                  </Field>
                  <Field label={t("requiredByLabel")}>
                    <input type="date" min={localDateToday()} value={form.requiredBy ?? ""} onChange={(event) => update("requiredBy", event.target.value)} className={inputClass} />
                  </Field>
                  <Field label={t("deliveryModeLabel")}>
                    <select value={form.deliveryOrPickupMode ?? "FLEXIBLE"} onChange={(event) => update("deliveryOrPickupMode", event.target.value as "PICKUP" | "DELIVERY" | "FLEXIBLE")} className={inputClass}>
                      <option value="PICKUP">{t("pickupOption")}</option>
                      <option value="DELIVERY">{t("deliveryOption")}</option>
                      <option value="FLEXIBLE">{t("flexibleOption")}</option>
                    </select>
                  </Field>
                  <Field label={t("deliveryInstructionsLabel")} className="sm:col-span-2">
                    <textarea rows={2} value={form.deliveryInstructions ?? ""} onChange={(event) => update("deliveryInstructions", event.target.value)} maxLength={1000} className={inputClass} />
                  </Field>
                </div>
              )}
              {step === 4 && (
                <div className="space-y-4">
                  <Field label={t("expiryLabel")}>
                    <input type="date" min={localDateToday()} value={form.expiresAt ?? ""} onChange={(event) => update("expiresAt", event.target.value)} className={inputClass} />
                  </Field>
                  <Field label={t("notesLabel")}>
                    <textarea rows={4} value={form.buyerNotes ?? ""} onChange={(event) => update("buyerNotes", event.target.value)} maxLength={4000} className={inputClass} />
                  </Field>
                  <div className="grid gap-3 sm:grid-cols-2">
                    <InfoNote icon={Info} text={t("unsupportedPayment")} />
                    <InfoNote icon={Info} text={t("unsupportedAttachments")} />
                  </div>
                </div>
              )}
              {step === 5 && (
                <div className="space-y-4">
                  <p className="text-sm text-[#64748B]">{t("reviewSubtitle")}</p>
                  <div className="grid gap-3 rounded-2xl bg-[#F6F8F5] p-4 sm:grid-cols-2">
                    <ReviewItem label={t("productLabel")} value={selectedProduct?.name} />
                    <ReviewItem label={t("categoryLabel")} value={selectedProduct?.category} />
                    <ReviewItem label={t("varietyLabel")} value={form.varietyPreference} />
                    <ReviewItem label={t("quantityRequiredLabel")} value={`${form.requestedQuantity ?? "—"} ${form.unit ?? ""}`} />
                    <ReviewItem label={t("requiredQualityLabel")} value={form.minQuality ? `Grade ${form.minQuality}` : null} />
                    <ReviewItem label={t("maxQualityLabel")} value={form.maxQuality ? `Grade ${form.maxQuality}` : null} />
                    <ReviewItem label={t("qualitySpecificationsLabel")} value={form.qualitySpecifications} />
                    <ReviewItem label={t("moistureMaxLabel")} value={form.moistureMaxPercent == null ? null : `${form.moistureMaxPercent}%`} />
                    <ReviewItem label={t("packagingLabel")} value={form.packagingRequirements} />
                    <ReviewItem label={t("targetPriceLabel")} value={form.targetPricePerUnit == null ? null : `₹${form.targetPricePerUnit} / ${form.unit}`} />
                    <ReviewItem label={t("minimumPriceLabel")} value={form.targetPriceMinPerUnit == null ? null : `₹${form.targetPriceMinPerUnit} / ${form.unit}`} />
                    <ReviewItem label={t("maximumPriceLabel")} value={form.targetPriceMaxPerUnit == null ? null : `₹${form.targetPriceMaxPerUnit} / ${form.unit}`} />
                    <ReviewItem label={t("deliveryLocationLabel")} value={form.deliveryLocation} />
                    <ReviewItem label={t("deliveryAddressLabel")} value={form.deliveryAddress} />
                    <ReviewItem label={t("requiredByLabel")} value={form.requiredBy} />
                    <ReviewItem label={t("deliveryModeLabel")} value={form.deliveryOrPickupMode} />
                    <ReviewItem label={t("expiryLabel")} value={form.expiresAt} />
                    <ReviewItem label={t("notesLabel")} value={form.buyerNotes} />
                  </div>
                  <p className="rounded-xl border border-[#E5EAE5] bg-white p-3 text-xs text-[#64748B]">{t("editBeforePublish")}</p>
                </div>
              )}
            </section>

            <footer className="flex flex-wrap items-center justify-between gap-3 border-t border-[#E5EAE5] pt-4">
              <BuyerButton variant="secondary" size="sm" disabled={step === 0 || submitting} onClick={() => setStep((current) => Math.max(0, current - 1))}>
                <ArrowLeft className="h-4 w-4" />
                {t("previous")}
              </BuyerButton>
              <div className="flex flex-wrap gap-2">
                <BuyerButton variant="secondary" size="sm" disabled={submitting} onClick={() => void saveDraft()}>
                  <Save className="h-4 w-4" />
                  {requirementId && savedStatus !== "DRAFT" ? t("saveChanges") : t("saveDraft")}
                </BuyerButton>
                {step < 5 ? (
                  <BuyerButton size="sm" disabled={submitting} onClick={goNext}>
                    {t("next")}
                    <ArrowRight className="h-4 w-4" />
                  </BuyerButton>
                ) : (
                  <BuyerButton size="sm" disabled={submitting || (requirementId !== null && savedStatus !== "DRAFT") } onClick={() => void publish()}>
                    <ClipboardCheck className="h-4 w-4" />
                    {submitting ? t("loadingRequirement") : t("publishRequirement")}
                  </BuyerButton>
                )}
              </div>
            </footer>
          </div>
        </>
      )}
    </main>
  );
}

const inputClass = "min-h-10 w-full rounded-xl border border-[#E5EAE5] bg-white px-3 py-2 text-sm text-[#1E2933] outline-none focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF]";

function Field({
  label,
  children,
  className = "",
}: {
  label: string;
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <label className={`block space-y-1.5 text-xs font-semibold text-[#475569] ${className}`}>
      <span>{label}</span>
      {children}
    </label>
  );
}

function ReviewItem({ label, value }: { label: string; value: string | number | null | undefined }) {
  return (
    <div className="min-w-0 rounded-xl bg-white px-3 py-2.5">
      <p className="text-[10px] font-semibold uppercase tracking-wide text-[#64748B]">{label}</p>
      <p className="mt-1 whitespace-pre-wrap break-words text-sm font-medium text-[#174B35]">
        {value || "—"}
      </p>
    </div>
  );
}

function InfoNote({
  icon: Icon,
  text,
}: {
  icon: typeof Info;
  text: string;
}) {
  return (
    <div className="flex gap-2 rounded-xl bg-[#F6F8F5] p-3 text-xs leading-5 text-[#64748B]">
      <Icon className="mt-0.5 h-4 w-4 shrink-0 text-[#168653]" />
      {text}
    </div>
  );
}

function numberOrNull(value: string): number | null {
  if (!value.trim()) return null;
  const parsed = Number(value);
  return Number.isFinite(parsed) ? parsed : null;
}

function localDateToday(): string {
  const today = new Date();
  const offset = today.getTimezoneOffset();
  return new Date(today.getTime() - offset * 60_000).toISOString().slice(0, 10);
}

function fromDetails(details: BuyerRequirementDetailsDto): BuyerRequirementDraftPayload {
  const item = details.overview;
  return {
    productId: item.productId,
    requestedQuantity: item.requestedQuantity,
    unit: item.unit,
    targetPricePerUnit: item.targetPricePerUnit,
    targetPriceMinPerUnit: item.targetPriceMinPerUnit,
    targetPriceMaxPerUnit: item.targetPriceMaxPerUnit,
    minQuality: item.minQuality,
    maxQuality: item.maxQuality,
    varietyPreference: item.variety ?? "",
    qualitySpecifications: details.qualitySpecifications ?? "",
    moistureMaxPercent: details.moistureMaxPercent,
    packagingRequirements: details.packagingRequirements ?? "",
    qualityInspectionRequired: details.qualityInspectionRequired,
    minimumAcceptableQuantity: details.minimumAcceptableQuantity,
    pricePreference: details.pricePreference as "FIXED" | "NEGOTIABLE" | null,
    deliveryLocation: item.deliveryLocation ?? "",
    deliveryAddress: details.deliveryAddress ?? "",
    deliveryFrom: item.deliveryFrom ?? "",
    requiredBy: item.requiredBy ?? "",
    deliveryOrPickupMode: details.deliveryOrPickupMode as "PICKUP" | "DELIVERY" | "FLEXIBLE" | null,
    deliveryInstructions: details.deliveryInstructions ?? "",
    deliveryWindow: details.deliveryWindow ?? "",
    buyerNotes: details.buyerNotes ?? "",
    expiresAt: item.expiresAt ?? "",
  };
}
