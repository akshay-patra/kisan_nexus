"use client";

import { useState } from "react";
import {
  AlertTriangle,
  CheckCircle2,
  HelpCircle,
  MessageSquarePlus,
  Send,
  Sparkles,
  XCircle,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
  FarmerSelect,
  FarmerStatusBadge,
  type BadgeTone,
} from "@/components/farmer/FarmerUi";
import {
  submitFarmerOffer,
  type OfferDto,
} from "@/lib/farmerStage7Api";
import { ApiError } from "@/lib/api/apiError";
import {
  Stage6ApiError,
  submitBuyerInquiry,
  type BuyerInquiryDto,
  type EligibleSupplyOptionDto,
  type MatchFactorResultDto,
} from "@/lib/farmerStage6Api";
import {
  ALL_QUANTITY_UNITS,
  areUnitsCompatible,
  computeCompatibleDefaultQuantity,
  convertPricePerUnit,
  convertQuantity,
  getCompatibleUnits,
  type QuantityUnit,
} from "@/lib/quantityUnits";

export function matchTierTone(tier: string | null | undefined): BadgeTone {
  switch (tier) {
    case "STRONG_MATCH":
      return "success";
    case "GOOD_MATCH":
      return "info";
    case "PARTIAL_MATCH":
      return "warning";
    case "NOT_SUITABLE":
      return "danger";
    default:
      return "neutral";
  }
}

export function factorStatusTone(status: string): BadgeTone {
  switch (status) {
    case "COMPATIBLE":
      return "success";
    case "PARTIAL":
      return "warning";
    case "MISMATCH":
      return "danger";
    default:
      return "neutral";
  }
}

export function inquiryStatusTone(status: string): BadgeTone {
  switch (status) {
    case "ACCEPTED":
    case "RESPONDED":
      return "success";
    case "VIEWED":
    case "SENT":
      return "info";
    case "DECLINED":
    case "EXPIRED":
      return "danger";
    default:
      return "neutral";
  }
}

export function connectionStatusTone(status: string): BadgeTone {
  switch (status) {
    case "ACCEPTED":
      return "success";
    case "PENDING":
      return "warning";
    case "DECLINED":
      return "danger";
    default:
      return "neutral";
  }
}

export function useStage6Labels() {
  const tCat = useTranslations("farmer.stage6.categories");
  const tTier = useTranslations("farmer.stage6.tiers");
  const tFS = useTranslations("farmer.stage6.factorStatus");
  const tFN = useTranslations("farmer.stage6.factors");
  const tInq = useTranslations("farmer.stage6.inquiryStatuses");
  const tConn = useTranslations("farmer.stage6.connectionStatuses");
  const tCommon = useTranslations("farmer.stage6.common");

  const categoryLabel = (cat: string | null | undefined) => {
    switch (cat) {
      case "RETAIL":
        return tCat("RETAIL");
      case "WHOLESALE":
        return tCat("WHOLESALE");
      case "BULK":
        return tCat("BULK");
      case "PROCESSOR":
        return tCat("PROCESSOR");
      case "EXPORTER":
        return tCat("EXPORTER");
      case "INSTITUTIONAL":
        return tCat("INSTITUTIONAL");
      case "GROCERY":
        return tCat("GROCERY");
      case "RESTAURANT_HOTEL":
        return tCat("RESTAURANT_HOTEL");
      case "TRADER":
        return tCat("TRADER");
      case "FPO_ORG":
        return tCat("FPO_ORG");
      default:
        return tCommon("notProvided");
    }
  };

  const tierLabel = (tier: string | null | undefined) => {
    switch (tier) {
      case "STRONG_MATCH":
        return tTier("STRONG_MATCH");
      case "GOOD_MATCH":
        return tTier("GOOD_MATCH");
      case "PARTIAL_MATCH":
        return tTier("PARTIAL_MATCH");
      case "NOT_SUITABLE":
        return tTier("NOT_SUITABLE");
      default:
        return tCommon("unknown");
    }
  };

  const factorStatusLabel = (status: string) => {
    switch (status) {
      case "COMPATIBLE":
        return tFS("COMPATIBLE");
      case "PARTIAL":
        return tFS("PARTIAL");
      case "MISMATCH":
        return tFS("MISMATCH");
      default:
        return tFS("UNKNOWN");
    }
  };

  const factorNameLabel = (factor: string) => {
    switch (factor) {
      case "CROP":
        return tFN("CROP");
      case "QUANTITY":
        return tFN("QUANTITY");
      case "LOCATION":
        return tFN("LOCATION");
      case "PRICE":
        return tFN("PRICE");
      case "VARIETY":
        return tFN("VARIETY");
      case "QUALITY":
        return tFN("QUALITY");
      case "AVAILABILITY":
        return tFN("AVAILABILITY");
      default:
        return factor;
    }
  };

  const inquiryStatusLabel = (status: string) => {
    switch (status) {
      case "SENT":
        return tInq("SENT");
      case "VIEWED":
        return tInq("VIEWED");
      case "RESPONDED":
        return tInq("RESPONDED");
      case "ACCEPTED":
        return tInq("ACCEPTED");
      case "DECLINED":
        return tInq("DECLINED");
      case "WITHDRAWN":
        return tInq("WITHDRAWN");
      case "EXPIRED":
        return tInq("EXPIRED");
      case "CLOSED":
        return tInq("CLOSED");
      default:
        return status;
    }
  };

  const connectionStatusLabel = (status: string) => {
    switch (status) {
      case "ACCEPTED":
        return tConn("ACCEPTED");
      case "PENDING":
        return tConn("PENDING");
      case "DECLINED":
        return tConn("DECLINED");
      case "CLOSED":
        return tConn("CLOSED");
      default:
        return tConn("NONE");
    }
  };

  return {
    categoryLabel,
    tierLabel,
    factorStatusLabel,
    factorNameLabel,
    inquiryStatusLabel,
    connectionStatusLabel,
  };
}

export function MatchScoreBadge({
  score,
  tier,
}: {
  score: number | null | undefined;
  tier: string | null | undefined;
}) {
  const { tierLabel } = useStage6Labels();
  if (score === null || score === undefined || !tier) return null;
  return (
    <FarmerStatusBadge tone={matchTierTone(tier)}>
      <Sparkles className="h-3.5 w-3.5" />
      {tierLabel(tier)} · {Math.round(Number(score))}%
    </FarmerStatusBadge>
  );
}

export function MatchFactorBreakdownPanel({
  factors,
  missingFields,
}: {
  factors: MatchFactorResultDto[];
  missingFields: string[];
}) {
  const tMatches = useTranslations("farmer.stage6.matches");
  const { factorNameLabel, factorStatusLabel } = useStage6Labels();

  const statusIcon = (status: string) => {
    switch (status) {
      case "COMPATIBLE":
        return <CheckCircle2 className="h-4 w-4 text-[#168653]" />;
      case "PARTIAL":
        return <AlertTriangle className="h-4 w-4 text-amber-600" />;
      case "MISMATCH":
        return <XCircle className="h-4 w-4 text-rose-600" />;
      default:
        return <HelpCircle className="h-4 w-4 text-[#64748B]" />;
    }
  };

  return (
    <div className="space-y-3">
      {missingFields.length > 0 && (
        <FarmerFeedbackBanner
          tone="info"
          message={tMatches("missingFieldsNote", { fields: missingFields.join(", ") })}
        />
      )}
      <div className="space-y-2.5">
        {factors.map((f) => {
          const pct = f.weight > 0 ? Math.min(100, Math.round((f.earnedScore / f.weight) * 100)) : 0;
          return (
            <div
              key={f.factor}
              className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3.5"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  {statusIcon(f.status)}
                  <span className="text-sm font-semibold text-[#1E2933]">
                    {factorNameLabel(f.factor)}
                  </span>
                  <span className="text-xs text-[#64748B]">
                    ({f.earnedScore} / {f.weight})
                  </span>
                </div>
                <FarmerStatusBadge tone={factorStatusTone(f.status)}>
                  {factorStatusLabel(f.status)}
                </FarmerStatusBadge>
              </div>
              <div className="mt-2 h-1.5 w-full overflow-hidden rounded-full bg-[#E5EAE5]">
                <div
                  className={`h-full rounded-full transition-all ${
                    f.status === "COMPATIBLE"
                      ? "bg-[#168653]"
                      : f.status === "PARTIAL"
                        ? "bg-amber-500"
                        : f.status === "MISMATCH"
                          ? "bg-rose-500"
                          : "bg-slate-400"
                  }`}
                  style={{ width: `${pct}%` }}
                />
              </div>
              <p className="mt-2 text-xs text-[#64748B]">{f.detail}</p>
            </div>
          );
        })}
      </div>
    </div>
  );
}

export function SendInquiryPanel({
  buyerId,
  buyerName,
  requirementId,
  defaultSupplyId,
  defaultQuantity,
  requirementUnit,
  requirementQuantity,
  eligibleSupplies,
  onSubmitted,
}: {
  buyerId: number;
  buyerName: string;
  requirementId?: number | null;
  defaultSupplyId?: number | null;
  defaultQuantity?: number | null;
  requirementUnit?: QuantityUnit | null;
  requirementQuantity?: number | null;
  eligibleSupplies: EligibleSupplyOptionDto[];
  onSubmitted?: (created: BuyerInquiryDto) => void;
}) {
  const t = useTranslations("farmer.stage6.inquiries");
  const tCommon = useTranslations("farmer.stage6.common");
  const tReq = useTranslations("farmer.stage6.requirements.detail");

  const initialSupply =
    eligibleSupplies.find((s) => s.supplyId === defaultSupplyId) ?? eligibleSupplies[0] ?? null;

  const [selectedSupplyId, setSelectedSupplyId] = useState(
    initialSupply ? String(initialSupply.supplyId) : ""
  );
  const [unit, setUnit] = useState<QuantityUnit>(initialSupply?.unit ?? "QUINTAL");
  const [proposedQuantity, setProposedQuantity] = useState(
    defaultQuantity
      ? String(defaultQuantity)
      : initialSupply
        ? String(initialSupply.remainingQuantity)
        : ""
  );
  const [proposedPrice, setProposedPrice] = useState(
    initialSupply ? String(initialSupply.expectedPricePerUnit) : ""
  );
  const [message, setMessage] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const selectedSupply =
    eligibleSupplies.find((s) => String(s.supplyId) === selectedSupplyId) ?? initialSupply;
  const availableUnits: QuantityUnit[] = selectedSupply
    ? getCompatibleUnits(selectedSupply.unit)
    : [...ALL_QUANTITY_UNITS];
  const hasIncompatibleRequirementUnit = Boolean(
    requirementUnit && selectedSupply && !areUnitsCompatible(selectedSupply.unit, requirementUnit)
  );

  const handleSupplyChange = (idStr: string) => {
    setSelectedSupplyId(idStr);
    const chosen = eligibleSupplies.find((s) => String(s.supplyId) === idStr);
    if (chosen) {
      setUnit(chosen.unit);
      setProposedPrice(String(chosen.expectedPricePerUnit));
      if (requirementQuantity && requirementUnit && areUnitsCompatible(chosen.unit, requirementUnit)) {
        const computed = computeCompatibleDefaultQuantity(
          Number(chosen.remainingQuantity),
          chosen.unit,
          Number(requirementQuantity),
          requirementUnit
        );
        setProposedQuantity(String(computed.quantity));
      } else if (!defaultQuantity) {
        setProposedQuantity(String(chosen.remainingQuantity));
      }
    }
  };

  const handleUnitChange = (nextUnit: QuantityUnit) => {
    if (nextUnit === unit) return;
    if (areUnitsCompatible(unit, nextUnit)) {
      const qtyNum = Number(proposedQuantity);
      if (proposedQuantity.trim() !== "" && Number.isFinite(qtyNum) && qtyNum > 0) {
        setProposedQuantity(String(convertQuantity(qtyNum, unit, nextUnit)));
      }
      const priceNum = Number(proposedPrice);
      if (proposedPrice.trim() !== "" && Number.isFinite(priceNum) && priceNum > 0) {
        setProposedPrice(String(convertPricePerUnit(priceNum, unit, nextUnit)));
      }
    }
    setUnit(nextUnit);
  };

  const handleSubmit = async () => {
    if (!selectedSupplyId || Number(proposedQuantity) <= 0 || !message.trim() || submitting) {
      return;
    }
    if (selectedSupply && !areUnitsCompatible(unit, selectedSupply.unit)) {
      setFeedback({
        tone: "error",
        message: `Selected unit (${unit}) is incompatible with supply unit (${selectedSupply.unit}).`,
      });
      return;
    }
    if (requirementUnit && !areUnitsCompatible(unit, requirementUnit)) {
      setFeedback({
        tone: "error",
        message: `Selected unit (${unit}) is incompatible with requirement unit (${requirementUnit}).`,
      });
      return;
    }
    setSubmitting(true);
    setFeedback(null);
    try {
      const res = await submitBuyerInquiry({
        buyerId,
        requirementId: requirementId ?? null,
        supplyListingId: Number(selectedSupplyId),
        proposedQuantity: Number(proposedQuantity),
        unit,
        proposedPricePerUnit: proposedPrice.trim() ? Number(proposedPrice) : null,
        message: message.trim(),
      });
      setMessage("");
      setFeedback({ tone: "success", message: t("submittedSuccess") });
      onSubmitted?.(res);
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage6ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <FarmerInfoCard
      title={t("formTitle")}
      subtitle={buyerName}
      actions={<MessageSquarePlus className="h-5 w-5 text-[#168653]" />}
    >
      {feedback && (
        <div className="mb-4">
          <FarmerFeedbackBanner
            tone={feedback.tone}
            message={feedback.message}
            onDismiss={() => setFeedback(null)}
          />
        </div>
      )}

      {eligibleSupplies.length === 0 ? (
        <div className="space-y-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4 text-xs text-[#64748B]">
          <p>{tReq("noEligibleSupplies")}</p>
          <FarmerButton variant="secondary" size="sm" href="/farmer/supply/add">
            {tCommon("sendInquiry")} / + Stage 5
          </FarmerButton>
        </div>
      ) : (
        <div className="space-y-4">
          <FarmerSelect
            label={t("selectSupply")}
            value={selectedSupplyId}
            onChange={(e) => handleSupplyChange(e.target.value)}
          >
            {eligibleSupplies.map((s) => (
              <option key={s.supplyId} value={s.supplyId}>
                #{s.supplyId} {s.cropName || s.productName}
                {s.cropVariety ? ` (${s.cropVariety})` : ""} — {s.remainingQuantity} {s.unit} @ ₹
                {s.expectedPricePerUnit}/{s.unit}
              </option>
            ))}
          </FarmerSelect>

          <div className="grid gap-3 sm:grid-cols-3">
            <FarmerInput
              label={t("proposedQty")}
              type="number"
              min="0.001"
              step="0.001"
              value={proposedQuantity}
              onChange={(e) => setProposedQuantity(e.target.value)}
            />
            <FarmerSelect
              label="Unit"
              value={unit}
              onChange={(e) => handleUnitChange(e.target.value as QuantityUnit)}
            >
              {availableUnits.map((u) => (
                <option key={u} value={u}>
                  {u}
                </option>
              ))}
            </FarmerSelect>
            <FarmerInput
              label={`${t("proposedPrice")} (₹/${unit})`}
              type="number"
              min="0.01"
              step="0.01"
              value={proposedPrice}
              onChange={(e) => setProposedPrice(e.target.value)}
            />
          </div>

          {hasIncompatibleRequirementUnit && (
            <FarmerFeedbackBanner
              tone="error"
              message={`Selected supply unit (${selectedSupply?.unit}) cannot be converted cleanly to requirement unit (${requirementUnit}). Choose a supply with a compatible unit.`}
            />
          )}

          <div>
            <label className="mb-1.5 block text-sm font-medium text-[#1E2933]">
              {t("messageLabel")}
            </label>
            <textarea
              rows={3}
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              placeholder={t("messagePlaceholder")}
              className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] outline-none focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF]"
            />
          </div>

          <div className="flex justify-end">
            <FarmerButton
              disabled={
                submitting ||
                !selectedSupplyId ||
                Number(proposedQuantity) <= 0 ||
                !message.trim()
              }
              onClick={() => void handleSubmit()}
            >
              <Send className="h-4 w-4" />
              {submitting ? tCommon("submitting") : tCommon("sendInquiry")}
            </FarmerButton>
          </div>
        </div>
      )}
    </FarmerInfoCard>
  );
}

export function SendFormalOfferPanel({
  buyerName,
  requirementId,
  defaultSupplyId,
  defaultQuantity,
  requirementUnit,
  requirementQuantity,
  eligibleSupplies,
  onSubmitted,
}: {
  buyerName: string;
  requirementId: number;
  defaultSupplyId?: number | null;
  defaultQuantity?: number | null;
  requirementUnit?: QuantityUnit | null;
  requirementQuantity?: number | null;
  eligibleSupplies: EligibleSupplyOptionDto[];
  onSubmitted?: (created: OfferDto) => void;
}) {
  const tCommon = useTranslations("farmer.stage6.common");
  const tReq = useTranslations("farmer.stage6.requirements.detail");

  const initialSupply =
    eligibleSupplies.find((s) => s.supplyId === defaultSupplyId) ?? eligibleSupplies[0] ?? null;

  const [selectedSupplyId, setSelectedSupplyId] = useState(
    initialSupply ? String(initialSupply.supplyId) : ""
  );
  const [unit, setUnit] = useState<QuantityUnit>(initialSupply?.unit ?? "QUINTAL");
  const [offeredQuantity, setOfferedQuantity] = useState(
    defaultQuantity
      ? String(defaultQuantity)
      : initialSupply
        ? String(initialSupply.remainingQuantity)
        : ""
  );
  const [offeredPrice, setOfferedPrice] = useState(
    initialSupply ? String(initialSupply.expectedPricePerUnit) : ""
  );
  const [deliveryTerms, setDeliveryTerms] = useState("");
  const [message, setMessage] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [createdOffer, setCreatedOffer] = useState<OfferDto | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const selectedSupply =
    eligibleSupplies.find((s) => String(s.supplyId) === selectedSupplyId) ?? initialSupply;
  const availableUnits: QuantityUnit[] = selectedSupply
    ? getCompatibleUnits(selectedSupply.unit)
    : [...ALL_QUANTITY_UNITS];
  const incompatibleReqUnit = Boolean(
    requirementUnit && selectedSupply && !areUnitsCompatible(selectedSupply.unit, requirementUnit)
  );

  const handleSupplyChange = (idStr: string) => {
    setSelectedSupplyId(idStr);
    const chosen = eligibleSupplies.find((s) => String(s.supplyId) === idStr);
    if (chosen) {
      setUnit(chosen.unit);
      setOfferedPrice(String(chosen.expectedPricePerUnit));
      if (requirementQuantity && requirementUnit && areUnitsCompatible(chosen.unit, requirementUnit)) {
        const computed = computeCompatibleDefaultQuantity(
          Number(chosen.remainingQuantity),
          chosen.unit,
          Number(requirementQuantity),
          requirementUnit
        );
        setOfferedQuantity(String(computed.quantity));
      } else {
        setOfferedQuantity(String(chosen.remainingQuantity));
      }
    }
  };

  const handleUnitChange = (nextUnit: QuantityUnit) => {
    if (nextUnit === unit) return;
    if (areUnitsCompatible(unit, nextUnit)) {
      const qtyNum = Number(offeredQuantity);
      if (offeredQuantity.trim() !== "" && Number.isFinite(qtyNum) && qtyNum > 0) {
        setOfferedQuantity(String(convertQuantity(qtyNum, unit, nextUnit)));
      }
      const priceNum = Number(offeredPrice);
      if (offeredPrice.trim() !== "" && Number.isFinite(priceNum) && priceNum > 0) {
        setOfferedPrice(String(convertPricePerUnit(priceNum, unit, nextUnit)));
      }
    }
    setUnit(nextUnit);
  };

  const handleSubmitOffer = async () => {
    if (submitting || createdOffer || !selectedSupply) return;
    const qtyNum = Number(offeredQuantity);
    const priceNum = Number(offeredPrice);
    if (!Number.isFinite(qtyNum) || qtyNum <= 0) {
      setFeedback({ tone: "error", message: "Offered quantity must be greater than zero." });
      return;
    }
    if (!Number.isFinite(priceNum) || priceNum <= 0) {
      setFeedback({ tone: "error", message: "Offered price per unit must be greater than zero." });
      return;
    }
    if (!areUnitsCompatible(unit, selectedSupply.unit)) {
      setFeedback({
        tone: "error",
        message: `Offer unit (${unit}) is incompatible with supply unit (${selectedSupply.unit}).`,
      });
      return;
    }
    if (requirementUnit && !areUnitsCompatible(unit, requirementUnit)) {
      setFeedback({
        tone: "error",
        message: `Offer unit (${unit}) is incompatible with requirement unit (${requirementUnit}).`,
      });
      return;
    }
    const qtyInSupply = convertQuantity(qtyNum, unit, selectedSupply.unit);
    if (qtyInSupply > Number(selectedSupply.remainingQuantity)) {
      setFeedback({
        tone: "error",
        message: `Offered quantity exceeds available supply (${selectedSupply.remainingQuantity} ${selectedSupply.unit}).`,
      });
      return;
    }

    setSubmitting(true);
    setFeedback(null);
    try {
      const created = await submitFarmerOffer({
        requirementId,
        supplyListingId: selectedSupply.supplyId,
        offeredQuantity: qtyNum,
        unit,
        offeredPricePerUnit: priceNum,
        deliveryTerms: deliveryTerms.trim() || undefined,
        message: message.trim() || undefined,
      });
      setCreatedOffer(created);
      setFeedback({
        tone: "success",
        message: `Formal offer #${created.offerId} submitted (${created.status}).`,
      });
      onSubmitted?.(created);
    } catch (err) {
      const msg =
        err instanceof ApiError || err instanceof Stage6ApiError
          ? err.message
          : tCommon("retry");
      setFeedback({ tone: "error", message: msg });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <FarmerInfoCard
      title="Submit Formal Offer"
      subtitle={`${buyerName} · Requirement #${requirementId}`}
      actions={
        createdOffer ? (
          <FarmerStatusBadge tone="success">{createdOffer.status}</FarmerStatusBadge>
        ) : (
          <CheckCircle2 className="h-5 w-5 text-[#168653]" />
        )
      }
    >
      {feedback && (
        <div className="mb-4">
          <FarmerFeedbackBanner
            tone={feedback.tone}
            message={feedback.message}
            onDismiss={() => setFeedback(null)}
          />
        </div>
      )}

      {createdOffer ? (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 p-4 text-xs text-[#174B35]">
          <div>
            <p className="font-semibold">
              Offer #{createdOffer.offerId} · {createdOffer.status}
            </p>
            <p className="mt-0.5">
              {createdOffer.offeredQuantity} {createdOffer.unit} @ ₹
              {Number(createdOffer.currentProposedPrice).toLocaleString("en-IN")}/
              {createdOffer.unit}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <FarmerButton size="sm" href={`/farmer/bids/${createdOffer.offerId}`}>
              Open Offer
            </FarmerButton>
            <FarmerButton size="sm" variant="secondary" href="/farmer/bids/sent">
              View Sent Offers
            </FarmerButton>
          </div>
        </div>
      ) : eligibleSupplies.length === 0 ? (
        <div className="space-y-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4 text-xs text-[#64748B]">
          <p>{tReq("noEligibleSupplies")}</p>
          <FarmerButton variant="secondary" size="sm" href="/farmer/supply/add">
            + Add Supply Listing
          </FarmerButton>
        </div>
      ) : (
        <div className="space-y-4">
          <FarmerSelect
            label="Select Supply Lot"
            value={selectedSupplyId}
            onChange={(e) => handleSupplyChange(e.target.value)}
          >
            {eligibleSupplies.map((s) => (
              <option key={s.supplyId} value={s.supplyId}>
                #{s.supplyId} {s.cropName || s.productName} — {s.remainingQuantity} {s.unit} @ ₹
                {s.expectedPricePerUnit}/{s.unit}
              </option>
            ))}
          </FarmerSelect>

          <div className="grid gap-3 sm:grid-cols-3">
            <FarmerInput
              label="Offered Quantity"
              type="number"
              min="0.001"
              step="0.001"
              value={offeredQuantity}
              onChange={(e) => setOfferedQuantity(e.target.value)}
            />
            <FarmerSelect
              label="Unit"
              value={unit}
              onChange={(e) => handleUnitChange(e.target.value as QuantityUnit)}
            >
              {availableUnits.map((u) => (
                <option key={u} value={u}>
                  {u}
                </option>
              ))}
            </FarmerSelect>
            <FarmerInput
              label={`Offered Price (₹/${unit})`}
              type="number"
              min="0.01"
              step="0.01"
              value={offeredPrice}
              onChange={(e) => setOfferedPrice(e.target.value)}
            />
          </div>

          {incompatibleReqUnit && (
            <FarmerFeedbackBanner
              tone="error"
              message={`Selected supply unit (${selectedSupply?.unit}) is incompatible with requirement unit (${requirementUnit}).`}
            />
          )}

          <div className="grid gap-3 sm:grid-cols-2">
            <FarmerInput
              label="Delivery / Pickup Terms (optional)"
              value={deliveryTerms}
              onChange={(e) => setDeliveryTerms(e.target.value)}
              placeholder="Farm-gate pickup / 48h dispatch"
            />
            <FarmerInput
              label="Offer Note (optional)"
              value={message}
              onChange={(e) => setMessage(e.target.value)}
              placeholder="Firm commercial quote against your requirement"
            />
          </div>

          <div className="flex justify-end gap-2">
            <FarmerButton variant="secondary" size="sm" href="/farmer/bids/sent">
              View Sent Offers
            </FarmerButton>
            <FarmerButton
              disabled={
                submitting ||
                !selectedSupply ||
                incompatibleReqUnit ||
                Number(offeredQuantity) <= 0 ||
                Number(offeredPrice) <= 0
              }
              onClick={() => void handleSubmitOffer()}
            >
              <Send className="h-4 w-4" />
              {submitting ? tCommon("submitting") : "Submit Formal Offer"}
            </FarmerButton>
          </div>
        </div>
      )}
    </FarmerInfoCard>
  );
}
