"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import {
  ArrowLeft,
  ClipboardList,
  MapPin,
  PackageCheck,
  ShieldCheck,
  Sparkles,
} from "lucide-react";
import {
  BuyerButton,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";
import RequirementResponseList from "@/components/buyer/RequirementResponseList";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  fetchBuyerRequirementDetails,
  fetchBuyerRequirementInquiries,
  fetchBuyerRequirementMatches,
  updateBuyerRequirementStatus,
  type BuyerRequirementDetailsDto,
  type BuyerRequirementInquiryDto,
  type BuyerRequirementMatchDto,
} from "@/lib/buyerPortalApi";

export default function RequirementDetails() {
  const t = useTranslations("buyer.requirements");
  const tc = useTranslations("buyer.createRequirement");
  const [requirementId, setRequirementId] = useState<number | null | undefined>(undefined);
  const [details, setDetails] = useState<BuyerRequirementDetailsDto | null>(null);
  const [matches, setMatches] = useState<BuyerRequirementMatchDto[]>([]);
  const [responses, setResponses] = useState<BuyerRequirementInquiryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [updating, setUpdating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [minPrice, setMinPrice] = useState("");
  const [maxPrice, setMaxPrice] = useState("");
  const [minQuantity, setMinQuantity] = useState("");
  const [location, setLocation] = useState("");
  const [quality, setQuality] = useState("");
  const [supplierType, setSupplierType] = useState("ALL");

  useEffect(() => {
    const rawId = Number(window.location.pathname.split("/").filter(Boolean).pop());
    const parsedId = Number.isSafeInteger(rawId) && rawId > 0 ? rawId : null;
    void Promise.resolve().then(() => {
      setRequirementId(parsedId);
      if (parsedId === null) {
        setError(t("noRequirementsTitle"));
        setLoading(false);
      }
    });
  }, [t]);

  const load = useCallback(async () => {
    if (requirementId === undefined) return;
    if (requirementId === null) {
      setLoading(false);
      setError(t("noRequirementsTitle"));
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [nextDetails, nextMatches, nextResponses] = await Promise.all([
        fetchBuyerRequirementDetails(requirementId),
        fetchBuyerRequirementMatches(requirementId),
        fetchBuyerRequirementInquiries(),
      ]);
      setDetails(nextDetails);
      setMatches(nextMatches);
      setResponses(nextResponses.filter((response) => response.requirementId === requirementId));
    } catch (loadError) {
      setError(loadError instanceof Error ? loadError.message : t("retry"));
    } finally {
      setLoading(false);
    }
  }, [requirementId, t]);

  useEffect(() => {
    if (requirementId !== undefined) void Promise.resolve().then(() => load());
  }, [load, requirementId]);

  const visibleMatches = useMemo(() => {
    const minP = minPrice ? Number(minPrice) : null;
    const maxP = maxPrice ? Number(maxPrice) : null;
    const minQ = minQuantity ? Number(minQuantity) : null;
    return matches.filter((match) => {
      if (supplierType !== "ALL" && match.supplierType !== supplierType) return false;
      if (minP !== null && match.listedPricePerUnit < minP) return false;
      if (maxP !== null && match.listedPricePerUnit > maxP) return false;
      if (minQ !== null && match.availableQuantity < minQ) return false;
      if (quality && match.quality !== quality) return false;
      if (location && !(match.approximateLocation ?? "").toLowerCase().includes(location.toLowerCase())) return false;
      return true;
    });
  }, [location, matches, maxPrice, minPrice, minQuantity, quality, supplierType]);

  const runAction = async (action: "PAUSE" | "REOPEN" | "CLOSE" | "CANCEL") => {
    if (!details || !requirementId || updating) return;
    if (action === "CANCEL" && !window.confirm(t("confirmCancel"))) return;
    setUpdating(true);
    setError(null);
    setMessage(null);
    try {
      const updated = await updateBuyerRequirementStatus(requirementId, action);
      setDetails(updated);
      setMessage(t("statusUpdated"));
    } catch (actionError) {
      setError(actionError instanceof Error ? actionError.message : t("retry"));
    } finally {
      setUpdating(false);
    }
  };

  const updateResponse = (updated: BuyerRequirementInquiryDto) => {
    setResponses((current) =>
      current.map((response) =>
        response.inquiryId === updated.inquiryId ? updated : response
      )
    );
  };

  if (loading) {
    return (
      <main className="mx-auto max-w-[1200px] space-y-4 p-4 sm:p-6 lg:p-8">
        <div className="h-24 animate-pulse rounded-2xl bg-[#E5EAE5]" />
        <div className="h-72 animate-pulse rounded-2xl bg-[#E5EAE5]" />
      </main>
    );
  }

  if (!details) {
    return (
      <main className="mx-auto max-w-[1200px] p-4 sm:p-6 lg:p-8">
        <ErrorPanel message={error ?? t("retry")} onRetry={() => void load()} retryLabel={t("retry")} />
      </main>
    );
  }

  const item = details.overview;
  const canEdit = ["DRAFT", "OPEN", "PAUSED"].includes(item.status)
    && !responses.some((response) => response.status === "ACCEPTED");
  const canPause = ["OPEN", "MATCHED", "PARTIALLY_FULFILLED"].includes(item.status);
  const canReopen = ["PAUSED", "CLOSED"].includes(item.status);
  const canClose = ["DRAFT", "OPEN", "MATCHED", "PARTIALLY_FULFILLED", "PAUSED"].includes(item.status);
  const canCancel = ["DRAFT", "OPEN", "MATCHED", "PARTIALLY_FULFILLED", "PAUSED"].includes(item.status)
    && !responses.some((response) => response.status === "ACCEPTED");

  return (
    <main className="mx-auto max-w-[1200px] space-y-6 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader
        eyebrow={t("eyebrow")}
        title={t("requirementNumber", { id: item.id })}
        subtitle={`${item.cropName ?? t("notAvailable")}${item.variety ? ` · ${item.variety}` : ""}`}
        badge={<BuyerStatusBadge status={item.status} />}
        action={
          <div className="flex flex-wrap gap-2">
            <BuyerButton href="/buyer/requirements" variant="secondary" size="sm">
              <ArrowLeft className="h-4 w-4" />
              {t("heading")}
            </BuyerButton>
            {canEdit && (
              <BuyerButton href={`/buyer/requirements/create?id=${item.id}`} size="sm">
                {t("edit")}
              </BuyerButton>
            )}
          </div>
        }
      />

      {error && <p role="alert" className="rounded-xl border border-rose-200 bg-rose-50 p-3 text-sm text-rose-800">{error}</p>}
      {message && <p role="status" className="rounded-xl border border-[#168653]/25 bg-[#EAF7EF] p-3 text-sm text-[#174B35]">{message}</p>}

      <section className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h2 className="flex items-center gap-2 text-base font-bold text-[#174B35]">
            <ClipboardList className="h-5 w-5" />
            {t("heading")}
          </h2>
          <div className="flex flex-wrap gap-2">
            {canPause && <BuyerButton variant="secondary" size="sm" disabled={updating} onClick={() => void runAction("PAUSE")}>{t("pause")}</BuyerButton>}
            {canReopen && <BuyerButton variant="secondary" size="sm" disabled={updating} onClick={() => void runAction("REOPEN")}>{t("reopen")}</BuyerButton>}
            {canClose && <BuyerButton variant="secondary" size="sm" disabled={updating} onClick={() => void runAction("CLOSE")}>{t("close")}</BuyerButton>}
            {canCancel && <BuyerButton variant="danger" size="sm" disabled={updating} onClick={() => void runAction("CANCEL")}>{t("cancel")}</BuyerButton>}
          </div>
        </div>
        {canEdit && <p className="text-xs text-[#64748B]">{tc("existingRequirementNote")}</p>}
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          <DetailItem label={t("crop")} value={`${item.cropName ?? "—"}${item.variety ? ` · ${item.variety}` : ""}`} />
          <DetailItem label={t("quantity")} value={`${item.requestedQuantity ?? "—"} ${item.unit ?? ""}`} />
          <DetailItem label={t("quality")} value={`${item.minQuality ?? "—"}${item.maxQuality ? ` – ${item.maxQuality}` : ""}`} />
          <DetailItem label={t("price")} value={priceLabel(item)} />
          <DetailItem label={t("location")} value={item.deliveryLocation} icon={MapPin} />
          <DetailItem label={tc("deliveryAddressLabel")} value={details.deliveryAddress} />
          <DetailItem label={tc("deliveryFromLabel")} value={item.deliveryFrom} />
          <DetailItem label={t("deliveryDate")} value={item.requiredBy} />
          <DetailItem label={tc("expiryLabel")} value={item.expiresAt} />
          <DetailItem label={tc("minimumAcceptableQuantityLabel")} value={details.minimumAcceptableQuantity == null ? null : `${details.minimumAcceptableQuantity} ${item.unit ?? ""}`} />
          <DetailItem label={tc("pricePreferenceLabel")} value={details.pricePreference} />
          <DetailItem label={tc("deliveryModeLabel")} value={details.deliveryOrPickupMode} />
          <DetailItem label={tc("qualitySpecificationsLabel")} value={details.qualitySpecifications} />
          <DetailItem label={tc("moistureMaxLabel")} value={details.moistureMaxPercent == null ? null : `${details.moistureMaxPercent}%`} />
          <DetailItem label={tc("packagingLabel")} value={details.packagingRequirements} />
          <DetailItem label={tc("inspectionRequiredLabel")} value={details.qualityInspectionRequired ? "Yes" : "No"} />
          <DetailItem label={tc("deliveryInstructionsLabel")} value={details.deliveryInstructions} />
          <DetailItem label={tc("notesLabel")} value={details.buyerNotes} />
          <DetailItem label={t("createdDate")} value={formatDate(item.createdAt)} />
          <DetailItem label={t("responseCount")} value={String(item.responsesReceived)} />
        </div>
      </section>

      <section id="matches" className="scroll-mt-24 space-y-4">
        <BuyerSectionHeader
          eyebrow={t("eyebrow")}
          title={t("matchesHeading")}
          subtitle={t("matchesSubtitle")}
          badge={<Sparkles className="h-5 w-5 text-[#168653]" />}
        />
        <p className="rounded-xl bg-[#F6F8F5] p-3 text-xs leading-5 text-[#475569]">{t("ruleBasedNote")}</p>
        <div className="grid gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:grid-cols-2 lg:grid-cols-6">
          <FilterField label={t("minPriceFilter")} value={minPrice} onChange={setMinPrice} type="number" />
          <FilterField label={t("maxPriceFilter")} value={maxPrice} onChange={setMaxPrice} type="number" />
          <FilterField label={t("minQuantityFilter")} value={minQuantity} onChange={setMinQuantity} type="number" />
          <FilterField label={t("locationFilter")} value={location} onChange={setLocation} />
          <label className="space-y-1 text-[11px] font-semibold text-[#475569]">
            <span>{t("qualityFilter")}</span>
            <select value={quality} onChange={(event) => setQuality(event.target.value)} className={filterClass}>
              <option value="">{t("tabAll")}</option>
              {GRADES.map((grade) => <option key={grade} value={grade}>Grade {grade}</option>)}
            </select>
          </label>
          <label className="space-y-1 text-[11px] font-semibold text-[#475569]">
            <span>{t("supplierType")}</span>
            <select value={supplierType} onChange={(event) => setSupplierType(event.target.value)} className={filterClass}>
              <option value="ALL">{t("tabAll")}</option>
              <option value="FARMER">{t("farmerSupplier")}</option>
              <option value="FPO" disabled>{t("fpoSupplierBlocked")}</option>
            </select>
          </label>
        </div>
        {visibleMatches.length === 0 ? (
          <div className="rounded-2xl border border-[#E5EAE5] bg-white p-6 text-center text-sm text-[#64748B]">
            {matches.length === 0 ? t("noMatches") : t("noFilterMatches")}
          </div>
        ) : (
          <div className="grid gap-4 lg:grid-cols-2">
            {visibleMatches.map((match) => (
              <MatchCard key={match.supplyListingId} match={match} t={t} />
            ))}
          </div>
        )}
        <p className="text-xs text-[#64748B]">{t("fpoNote")}</p>
      </section>

      <section id="responses" className="scroll-mt-24 space-y-4">
        <BuyerSectionHeader
          eyebrow={t("eyebrow")}
          title={t("responsesHeading")}
          subtitle={t("responsesSubtitle")}
          badge={<BuyerStatusBadge status="ACTIVE" label={`${responses.length}`} />}
        />
        {responses.length === 0 ? (
          <div className="rounded-2xl border border-[#E5EAE5] bg-white p-6 text-sm text-[#64748B]">
            {t("noResponsesDescription")}
          </div>
        ) : (
          <RequirementResponseList responses={responses} onUpdated={updateResponse} />
        )}
      </section>

      <section id="timeline" className="scroll-mt-24 space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-6">
        <BuyerSectionHeader eyebrow={t("eyebrow")} title={t("timelineHeading")} />
        {details.timeline.length === 0 ? (
          <p className="text-sm text-[#64748B]">{t("noTimeline")}</p>
        ) : (
          <ol className="space-y-3">
            {details.timeline.map((event, index) => (
              <li key={`${event.action}-${event.occurredAt}-${index}`} className="flex gap-3">
                <span className="mt-1 h-2.5 w-2.5 shrink-0 rounded-full bg-[#168653]" />
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-[#174B35]">{event.action.replaceAll("_", " ")}</p>
                  <p className="mt-0.5 text-xs text-[#64748B]">
                    {event.actorName} · {formatDate(event.occurredAt)}
                    {event.metadata ? ` · ${event.metadata}` : ""}
                  </p>
                </div>
              </li>
            ))}
          </ol>
        )}
      </section>
    </main>
  );
}

function MatchCard({
  match,
  t,
}: {
  match: BuyerRequirementMatchDto;
  t: (key: string, values?: Record<string, string | number>) => string;
}) {
  return (
    <article className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-5">
      <header className="flex flex-wrap items-start justify-between gap-2">
        <div>
          <h3 className="font-bold text-[#174B35]">{match.supplierName}</h3>
          <p className="mt-1 text-xs text-[#64748B]">{match.cropName}{match.variety ? ` · ${match.variety}` : ""}</p>
        </div>
        <div className="text-right">
          <BuyerStatusBadge status={match.tier} />
          <p className="mt-1 text-sm font-bold text-[#168653]">{match.ruleBasedFitScore}%</p>
          <p className="text-[10px] text-[#64748B]">{t("ruleBasedScore")}</p>
        </div>
      </header>
      <div className="grid grid-cols-2 gap-2 text-xs">
        <DetailItem label={t("availableQuantity")} value={`${match.availableQuantity} ${match.unit}`} />
        <DetailItem label={t("matchedQuantity")} value={`${match.matchedQuantity} ${match.matchedUnit}`} />
        <DetailItem label={t("proposedPrice")} value={`₹${match.listedPricePerUnit} / ${match.unit}`} />
        <DetailItem label={t("quality")} value={match.quality} />
        <DetailItem label={t("approxLocation")} value={match.approximateLocation} icon={MapPin} />
        <DetailItem label={t("listingAvailability")} value={match.availableUntil ? `${match.availableFrom} – ${match.availableUntil}` : match.availableFrom} />
      </div>
      <div className="flex flex-wrap gap-x-4 gap-y-2 text-xs text-[#64748B]">
        <span className="inline-flex items-center gap-1"><ShieldCheck className="h-4 w-4 text-[#168653]" />{match.supplierVerification}</span>
        <span className="inline-flex items-center gap-1"><PackageCheck className="h-4 w-4 text-[#168653]" />{match.evidenceStatus} · {match.inspectionStatus}</span>
      </div>
      <p className="rounded-xl bg-[#F6F8F5] p-3 text-xs text-[#475569]">{match.summary}</p>
      <div>
        <h4 className="text-xs font-bold text-[#174B35]">{t("matchReasons")}</h4>
        <ul className="mt-2 space-y-2">
          {match.reasons.map((reason) => (
            <li key={reason.factor} className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-[#E5EAE5] px-3 py-2 text-xs">
              <span className="font-semibold text-[#475569]">{reason.factor.replaceAll("_", " ")}</span>
              <BuyerStatusBadge status={reason.status} />
              <span className="w-full text-[#64748B]">{reason.explanation}</span>
            </li>
          ))}
        </ul>
      </div>
      <BuyerButton href={`/buyer/marketplace/${match.supplyListingId}`} variant="secondary" size="sm" className="w-full">
        {t("viewSupplierListing")}
      </BuyerButton>
      <p className="text-[10px] leading-4 text-[#64748B]">{match.logisticsNote}</p>
    </article>
  );
}

function DetailItem({
  label,
  value,
  icon: Icon,
}: {
  label: string;
  value: string | null | undefined;
  icon?: typeof MapPin;
}) {
  return (
    <div className="min-w-0 rounded-xl bg-[#F6F8F5] px-3 py-2.5">
      <p className="text-[10px] font-semibold uppercase tracking-wide text-[#64748B]">{label}</p>
      <p className="mt-1 flex items-center gap-1.5 break-words text-sm font-medium text-[#174B35]">
        {Icon && <Icon className="h-3.5 w-3.5 shrink-0 text-[#168653]" />}
        {value || "—"}
      </p>
    </div>
  );
}

function FilterField({
  label,
  value,
  onChange,
  type = "text",
}: {
  label: string;
  value: string;
  onChange: (value: string) => void;
  type?: "text" | "number";
}) {
  return (
    <label className="space-y-1 text-[11px] font-semibold text-[#475569]">
      <span>{label}</span>
      <input type={type} value={value} onChange={(event) => onChange(event.target.value)} className={filterClass} />
    </label>
  );
}

function ErrorPanel({
  message,
  retryLabel,
  onRetry,
}: {
  message: string;
  retryLabel: string;
  onRetry: () => void;
}) {
  return (
    <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
      <span>{message}</span>
      <BuyerButton variant="secondary" size="sm" onClick={onRetry}>{retryLabel}</BuyerButton>
    </div>
  );
}

const filterClass = "h-10 w-full rounded-xl border border-[#E5EAE5] bg-white px-3 text-xs text-[#1E2933] outline-none focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF]";
const GRADES = ["A", "B", "C"];

function priceLabel(item: BuyerRequirementDetailsDto["overview"]): string {
  const minimum = item.targetPriceMinPerUnit;
  const maximum = item.targetPriceMaxPerUnit;
  if (minimum !== null && maximum !== null) return `₹${minimum}–₹${maximum} / ${item.unit ?? ""}`;
  if (minimum !== null) return `₹${minimum}+ / ${item.unit ?? ""}`;
  if (maximum !== null) return `up to ₹${maximum} / ${item.unit ?? ""}`;
  return item.targetPricePerUnit === null ? "—" : `₹${item.targetPricePerUnit} / ${item.unit ?? ""}`;
}

function formatDate(value: string | null | undefined): string {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}
