"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { ArrowLeft, CheckCircle2, Sparkles } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerLoadingState,
  FarmerPageHeader,
} from "@/components/farmer/FarmerUi";
import {
  MatchFactorBreakdownPanel,
  MatchScoreBadge,
  SendFormalOfferPanel,
  SendInquiryPanel,
  useStage6Labels,
} from "@/components/farmer/MarketplaceUi";
import {
  fetchMatchDetail,
  Stage6ApiError,
  type MatchDetailResponse,
} from "@/lib/farmerStage6Api";
import { computeCompatibleDefaultQuantity } from "@/lib/quantityUnits";

export default function MatchDetailModule() {
  const params = useParams<{ id: string }>();
  const matchId = Number(params?.id);

  const t = useTranslations("farmer.stage6.matches.detail");
  const tReq = useTranslations("farmer.stage6.requirements");
  const tCommon = useTranslations("farmer.stage6.common");
  const tNav = useTranslations("farmer.portal");
  const { categoryLabel } = useStage6Labels();

  const [detail, setDetail] = useState<MatchDetailResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadMatch = useCallback(async () => {
    if (!Number.isFinite(matchId) || matchId <= 0) {
      setError("Invalid match ID");
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const res = await fetchMatchDetail(matchId);
      setDetail(res);
    } catch (err) {
      setError(err instanceof Stage6ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [matchId, tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadMatch();
    });
    return () => {
      cancelled = true;
    };
  }, [loadMatch]);

  const m = detail?.match;
  const supply = detail?.supply;
  const req = detail?.requirement;
  const buyer = detail?.buyer;
  const todayIso = new Date().toISOString().slice(0, 10);
  const canInquireRequirement = Boolean(
    req && !req.expired && (req.status === "OPEN" || req.status === "PARTIALLY_FULFILLED")
  );
  const isSupplyActionable = Boolean(
    supply &&
      Number(supply.remainingQuantity) > 0 &&
      (!supply.availableUntil || supply.availableUntil >= todayIso)
  );
  const isMatchActionable = Boolean(
    m &&
      m.matchStatus !== "EXPIRED" &&
      m.matchStatus !== "REJECTED" &&
      canInquireRequirement &&
      isSupplyActionable
  );
  const compatibleDefault =
    supply && req
      ? computeCompatibleDefaultQuantity(
          Number(supply.remainingQuantity),
          supply.unit,
          Number(req.requestedQuantity),
          req.unit
        )
      : null;

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <FarmerPageHeader
        title={m ? `${m.cropName} ↔ ${m.buyerDisplayName}` : t("title")}
        description={m?.explanationSummary}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer" },
          { label: tNav("items.smartMatching"), href: "/farmer/matches" },
          { label: t("title") },
        ]}
        actions={
          <div className="flex flex-wrap gap-2">
            <FarmerButton variant="secondary" href="/farmer/matches">
              <ArrowLeft className="h-4 w-4" />
              {tCommon("back")}
            </FarmerButton>
            {buyer && (
              <FarmerButton variant="secondary" href={`/farmer/buyers/${buyer.buyerId}`}>
                {tCommon("viewProfile")}
              </FarmerButton>
            )}
          </div>
        }
      />

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error || !detail || !m || !supply || !req || !buyer ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error ?? tCommon("notProvided")}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadMatch()}
        />
      ) : (
        <>
          <div className="grid gap-6 lg:grid-cols-2">
            <FarmerInfoCard
              title={t("supplySummary")}
              actions={
                <FarmerButton
                  variant="ghost"
                  size="sm"
                  href={`/farmer/supply/${supply.supplyId}`}
                >
                  #{supply.supplyId}
                </FarmerButton>
              }
            >
              <div className="space-y-2 text-xs">
                <p className="text-base font-bold text-[#1E2933]">
                  {supply.cropName || supply.productName}
                  {supply.cropVariety ? ` (${supply.cropVariety})` : ""}
                </p>
                <p className="text-[#64748B]">
                  {supply.remainingQuantity} {supply.unit} · ₹
                  {Number(supply.expectedPricePerUnit).toLocaleString("en-IN")} / {supply.unit} ·
                  Grade {supply.quality}
                </p>
                <p className="text-[#64748B]">
                  {supply.location || tCommon("notProvided")} · {supply.availableFrom} →{" "}
                  {supply.availableUntil || "-"}
                </p>
              </div>
            </FarmerInfoCard>

            <FarmerInfoCard
              title={t("requirementSummary")}
              actions={
                <FarmerButton
                  variant="ghost"
                  size="sm"
                  href={`/farmer/requirements/${req.requirementId}`}
                >
                  #{req.requirementId}
                </FarmerButton>
              }
            >
              <div className="space-y-2 text-xs">
                <p className="text-base font-bold text-[#1E2933]">
                  <Link href={`/farmer/buyers/${buyer.buyerId}`} className="hover:text-[#168653]">
                    {buyer.displayName}
                  </Link>{" "}
                  <span className="text-xs font-normal text-[#64748B]">
                    ({categoryLabel(buyer.buyerCategory)})
                  </span>
                </p>
                <p className="text-[#64748B]">
                  {req.requestedQuantity} {req.unit} ·{" "}
                  {req.targetPricePerUnit !== null
                    ? `₹${Number(req.targetPricePerUnit).toLocaleString("en-IN")} / ${req.unit}`
                    : tReq("targetPriceMissing")}{" "}
                  · Grade {req.minQuality}
                </p>
                <p className="text-[#64748B]">
                  {req.deliveryLocation || tCommon("notProvided")} · Due {req.requiredBy}
                </p>
              </div>
            </FarmerInfoCard>
          </div>

          <FarmerInfoCard
            title={t("factorsHeading")}
            subtitle={t("scoreSummary", { score: Math.round(Number(m.score)) })}
            actions={<MatchScoreBadge score={m.score} tier={m.matchTier} />}
          >
            <MatchFactorBreakdownPanel factors={m.factors} missingFields={m.missingFields} />
          </FarmerInfoCard>

          <FarmerInfoCard
            title={t("recommendationsHeading")}
            actions={<Sparkles className="h-5 w-5 text-[#168653]" />}
          >
            <ul className="space-y-2 text-sm text-[#1E2933]">
              {m.recommendedNextActions.map((act) => (
                <li key={act} className="flex items-start gap-2">
                  <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-[#168653]" />
                  <span>{act}</span>
                </li>
              ))}
            </ul>
          </FarmerInfoCard>

          {isMatchActionable && compatibleDefault ? (
            <div className="space-y-6">
              <SendInquiryPanel
                buyerId={buyer.buyerId}
                buyerName={buyer.displayName}
                requirementId={req.requirementId}
                defaultSupplyId={supply.supplyId}
                defaultQuantity={compatibleDefault.quantity}
                requirementUnit={req.unit}
                requirementQuantity={Number(req.requestedQuantity)}
                eligibleSupplies={[supply]}
              />
              <SendFormalOfferPanel
                buyerName={buyer.displayName}
                requirementId={req.requirementId}
                defaultSupplyId={supply.supplyId}
                defaultQuantity={compatibleDefault.quantity}
                requirementUnit={req.unit}
                requirementQuantity={Number(req.requestedQuantity)}
                eligibleSupplies={[supply]}
              />
            </div>
          ) : (
            <FarmerFeedbackBanner
              tone="error"
              message={`This match (${m.matchStatus}) is no longer actionable because the match, supply lot, or buyer requirement has expired, been exhausted, or closed.`}
            />
          )}
        </>
      )}
    </div>
  );
}
