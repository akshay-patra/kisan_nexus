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
  Stage6ApiError,
  submitBuyerInquiry,
  type BuyerInquiryDto,
  type EligibleSupplyOptionDto,
  type MatchFactorResultDto,
} from "@/lib/farmerStage6Api";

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
  eligibleSupplies,
  onSubmitted,
}: {
  buyerId: number;
  buyerName: string;
  requirementId?: number | null;
  defaultSupplyId?: number | null;
  defaultQuantity?: number | null;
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
  const [proposedQuantity, setProposedQuantity] = useState(
    defaultQuantity
      ? String(defaultQuantity)
      : initialSupply
        ? String(initialSupply.remainingQuantity)
        : ""
  );
  const [unit, setUnit] = useState<"KG" | "QUINTAL" | "TON">(initialSupply?.unit ?? "QUINTAL");
  const [proposedPrice, setProposedPrice] = useState(
    initialSupply ? String(initialSupply.expectedPricePerUnit) : ""
  );
  const [message, setMessage] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const handleSupplyChange = (idStr: string) => {
    setSelectedSupplyId(idStr);
    const chosen = eligibleSupplies.find((s) => String(s.supplyId) === idStr);
    if (chosen) {
      setUnit(chosen.unit);
      setProposedPrice(String(chosen.expectedPricePerUnit));
      if (!defaultQuantity) {
        setProposedQuantity(String(chosen.remainingQuantity));
      }
    }
  };

  const handleSubmit = async () => {
    if (!selectedSupplyId || Number(proposedQuantity) <= 0 || !message.trim() || submitting) {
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
              onChange={(e) => setUnit(e.target.value as "KG" | "QUINTAL" | "TON")}
            >
              <option value="KG">KG</option>
              <option value="QUINTAL">QUINTAL</option>
              <option value="TON">TON</option>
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
