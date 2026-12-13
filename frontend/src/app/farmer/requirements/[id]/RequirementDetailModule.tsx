"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { useParams } from "next/navigation";
import { ArrowLeft, Building2, Calendar, MapPin, Package, ShieldCheck } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  MatchFactorBreakdownPanel,
  MatchScoreBadge,
  SendFormalOfferPanel,
  SendInquiryPanel,
  useStage6Labels,
} from "@/components/farmer/MarketplaceUi";
import {
  fetchRequirementDetail,
  Stage6ApiError,
  type RequirementDetailResponse,
} from "@/lib/farmerStage6Api";
import { computeCompatibleDefaultQuantity } from "@/lib/quantityUnits";

export default function RequirementDetailModule() {
  const params = useParams<{ id: string }>();
  const requirementId = Number(params?.id);

  const t = useTranslations("farmer.stage6.requirements.detail");
  const tReq = useTranslations("farmer.stage6.requirements");
  const tCommon = useTranslations("farmer.stage6.common");
  const tNav = useTranslations("farmer.portal");
  const { categoryLabel } = useStage6Labels();

  const [detail, setDetail] = useState<RequirementDetailResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadDetail = useCallback(async () => {
    if (!Number.isFinite(requirementId) || requirementId <= 0) {
      setError("Invalid requirement ID");
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const res = await fetchRequirementDetail(requirementId);
      setDetail(res);
    } catch (err) {
      setError(err instanceof Stage6ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [requirementId, tCommon]);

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

  const req = detail?.requirement;
  const buyer = detail?.buyer;
  const topMatch = detail?.existingMatches?.[0] ?? null;

  const canInquireRequirement = Boolean(
    req && !req.expired && (req.status === "OPEN" || req.status === "PARTIALLY_FULFILLED")
  );
  const defaultSupply =
    (topMatch
      ? detail?.eligibleSupplies.find((s) => s.supplyId === topMatch.supplyListingId)
      : null) ??
    detail?.eligibleSupplies?.[0] ??
    null;
  const compatibleDefault =
    req && defaultSupply
      ? computeCompatibleDefaultQuantity(
        Number(defaultSupply.remainingQuantity),
        defaultSupply.unit,
        Number(req.requestedQuantity),
        req.unit
      )
      : null;

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <FarmerPageHeader
        title={req ? `${req.cropName} #${req.requirementId}` : t("title")}
        description={req ? `${req.buyerDisplayName} · ${categoryLabel(req.buyerCategory)}` : undefined}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer" },
          { label: tNav("items.buyerRequirements"), href: "/farmer/requirements" },
          { label: t("title") },
        ]}
        actions={
          <div className="flex flex-wrap gap-2">
            <FarmerButton variant="secondary" href="/farmer/requirements">
              <ArrowLeft className="h-4 w-4" />
              {tCommon("back")}
            </FarmerButton>
            {buyer && (
              <FarmerButton variant="secondary" href={`/farmer/buyers/${buyer.buyerId}`}>
                <Building2 className="h-4 w-4" />
                {tCommon("viewProfile")}
              </FarmerButton>
            )}
          </div>
        }
      />

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error || !detail || !req || !buyer ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error ?? tCommon("notProvided")}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadDetail()}
        />
      ) : (
        <>
          <FarmerInfoCard
            title={t("title")}
            actions={
              <div className="flex flex-wrap items-center gap-2">
                <MatchScoreBadge
                  score={req.farmerBestMatchScore}
                  tier={req.farmerBestMatchTier}
                />
                <FarmerStatusBadge tone={req.expired ? "danger" : "success"}>
                  {req.effectiveStatus}
                </FarmerStatusBadge>
              </div>
            }
          >
            <div className="grid gap-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
              <div>
                <p className="text-xs text-[#64748B]">{t("quantity")}</p>
                <p className="mt-0.5 font-bold text-[#1E2933]">
                  {req.requestedQuantity} {req.unit}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#64748B]">{t("targetPrice")}</p>
                <p className="mt-0.5 font-bold text-[#174B35]">
                  {req.targetPricePerUnit !== null
                    ? `₹${Number(req.targetPricePerUnit).toLocaleString("en-IN")} / ${req.unit}`
                    : tReq("targetPriceMissing")}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#64748B]">{t("quality")}</p>
                <p className="mt-0.5 font-semibold text-[#1E2933]">
                  Grade {req.minQuality}
                  {req.maxQuality ? ` – ${req.maxQuality}` : ""}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#64748B]">{t("deliveryLocation")}</p>
                <p className="mt-0.5 inline-flex items-center gap-1 font-semibold text-[#1E2933]">
                  <MapPin className="h-4 w-4 text-[#168653]" />
                  {req.deliveryLocation || tCommon("notProvided")}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#64748B]">{t("requiredBy")}</p>
                <p className="mt-0.5 inline-flex items-center gap-1 font-semibold text-[#1E2933]">
                  <Calendar className="h-4 w-4 text-[#168653]" />
                  {req.requiredBy}
                  {req.deliveryWindow ? ` (${req.deliveryWindow})` : ""}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#64748B]">{t("deliveryMode")}</p>
                <p className="mt-0.5 font-semibold text-[#1E2933]">
                  {req.deliveryOrPickupMode || tCommon("notProvided")}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#64748B]">{t("packaging")}</p>
                <p className="mt-0.5 inline-flex items-center gap-1 font-semibold text-[#1E2933]">
                  <Package className="h-4 w-4 text-[#168653]" />
                  {req.packagingRequirements || tCommon("notProvided")}
                </p>
              </div>
              <div>
                <p className="text-xs text-[#64748B]">{tCommon("viewProfile")}</p>
                <p className="mt-0.5 inline-flex items-center gap-1 font-semibold text-[#174B35]">
                  <ShieldCheck className="h-4 w-4 text-[#168653]" />
                  <Link href={`/farmer/buyers/${buyer.buyerId}`} className="hover:underline">
                    {buyer.displayName}
                  </Link>
                </p>
              </div>
            </div>
          </FarmerInfoCard>

          {topMatch && (
            <FarmerInfoCard
              title={tCommon("viewMatch")}
              actions={
                <FarmerButton
                  variant="secondary"
                  size="sm"
                  href={`/farmer/matches/${topMatch.matchId}`}
                >
                  {tCommon("viewMatch")}
                </FarmerButton>
              }
            >
              <MatchFactorBreakdownPanel
                factors={topMatch.factors}
                missingFields={topMatch.missingFields}
              />
            </FarmerInfoCard>
          )}

          {canInquireRequirement ? (
            <div className="space-y-6">
              <SendInquiryPanel
                buyerId={req.buyerId}
                buyerName={req.buyerDisplayName}
                requirementId={req.requirementId}
                defaultSupplyId={topMatch?.supplyListingId ?? null}
                defaultQuantity={compatibleDefault ? compatibleDefault.quantity : null}
                requirementUnit={req.unit}
                requirementQuantity={Number(req.requestedQuantity)}
                eligibleSupplies={detail.eligibleSupplies}
              />
              <SendFormalOfferPanel
                buyerName={req.buyerDisplayName}
                requirementId={req.requirementId}
                defaultSupplyId={topMatch?.supplyListingId ?? null}
                defaultQuantity={compatibleDefault ? compatibleDefault.quantity : null}
                requirementUnit={req.unit}
                requirementQuantity={Number(req.requestedQuantity)}
                eligibleSupplies={detail.eligibleSupplies}
              />
            </div>
          ) : (
            <FarmerFeedbackBanner
              tone="error"
              message={`This buyer requirement (${req.effectiveStatus}) is closed or expired and no longer accepts inquiries or offers.`}
            />
          )}
        </>
      )}
    </div>
  );
}
