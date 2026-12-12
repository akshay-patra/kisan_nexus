"use client";

import { useCallback, useEffect, useState } from "react";
import { useParams } from "next/navigation";
import {
  ArrowLeft,
  CheckCircle2,
  Handshake,
  MapPin,
  PackageCheck,
  ShieldCheck,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  connectionStatusTone,
  SendInquiryPanel,
  useStage6Labels,
} from "@/components/farmer/MarketplaceUi";
import {
  closeBuyerConnection,
  fetchBuyerProfileDetail,
  fetchEligibleSupplies,
  requestBuyerConnection,
  Stage6ApiError,
  type EligibleSupplyOptionDto,
  type PublicBuyerDetailDto,
} from "@/lib/farmerStage6Api";

export default function BuyerProfileDetailModule() {
  const params = useParams<{ id: string }>();
  const buyerId = Number(params?.id);

  const t = useTranslations("farmer.stage6.buyers.detail");
  const tBuyers = useTranslations("farmer.stage6.buyers");
  const tCommon = useTranslations("farmer.stage6.common");
  const tNav = useTranslations("farmer.portal");
  const { categoryLabel, connectionStatusLabel } = useStage6Labels();

  const [buyer, setBuyer] = useState<PublicBuyerDetailDto | null>(null);
  const [eligibleSupplies, setEligibleSupplies] = useState<EligibleSupplyOptionDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [connectionNote, setConnectionNote] = useState("");
  const [connBusy, setConnBusy] = useState(false);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const loadProfile = useCallback(async () => {
    if (!Number.isFinite(buyerId) || buyerId <= 0) {
      setError("Invalid buyer ID");
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const [profileRes, suppliesRes] = await Promise.all([
        fetchBuyerProfileDetail(buyerId),
        fetchEligibleSupplies(),
      ]);
      setBuyer(profileRes);
      setEligibleSupplies(suppliesRes);
    } catch (err) {
      setError(err instanceof Stage6ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [buyerId, tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadProfile();
    });
    return () => {
      cancelled = true;
    };
  }, [loadProfile]);

  const handleRequestConnection = async () => {
    if (!buyer || connBusy) return;
    setConnBusy(true);
    setFeedback(null);
    try {
      await requestBuyerConnection(buyer.buyerId, connectionNote.trim() || undefined);
      setConnectionNote("");
      setFeedback({ tone: "success", message: t("connectionSent") });
      await loadProfile();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage6ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setConnBusy(false);
    }
  };

  const handleCloseConnection = async () => {
    if (!buyer?.connectionId || connBusy) return;
    setConnBusy(true);
    setFeedback(null);
    try {
      await closeBuyerConnection(buyer.connectionId);
      setFeedback({ tone: "success", message: t("connectionClosed") });
      await loadProfile();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage6ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setConnBusy(false);
    }
  };

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <FarmerPageHeader
        title={buyer ? buyer.displayName : tCommon("viewProfile")}
        description={buyer ? categoryLabel(buyer.buyerCategory) : undefined}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer" },
          { label: tNav("items.discoverBuyers"), href: "/farmer/buyers" },
          { label: buyer?.displayName ?? tCommon("viewProfile") },
        ]}
        actions={
          <FarmerButton variant="secondary" href="/farmer/buyers">
            <ArrowLeft className="h-4 w-4" />
            {tCommon("back")}
          </FarmerButton>
        }
      />

      <FarmerFeedbackBanner tone="info" message={tBuyers("privacyNote")} />

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error || !buyer ? (
        <FarmerErrorState
          title={tCommon("viewProfile")}
          subtitle={error ?? tCommon("notProvided")}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadProfile()}
        />
      ) : (
        <>
          {/* Profile Summary & Connection Controls */}
          <FarmerInfoCard
            title={t("about")}
            actions={
              <div className="flex flex-wrap items-center gap-2">
                <FarmerStatusBadge
                  tone={buyer.verificationStatus === "VERIFIED" ? "success" : "neutral"}
                >
                  <ShieldCheck className="h-3.5 w-3.5" />
                  {buyer.verificationStatus}
                </FarmerStatusBadge>
                <FarmerStatusBadge tone={connectionStatusTone(buyer.connectionStatus)}>
                  <Handshake className="h-3.5 w-3.5" />
                  {connectionStatusLabel(buyer.connectionStatus)}
                </FarmerStatusBadge>
              </div>
            }
          >
            <div className="space-y-4">
              {buyer.businessDescription && (
                <p className="text-sm leading-relaxed text-[#1E2933]">
                  {buyer.businessDescription}
                </p>
              )}

              <div className="grid gap-4 text-sm sm:grid-cols-2 lg:grid-cols-3">
                <div>
                  <p className="text-xs text-[#64748B]">{tBuyers("filters.location")}</p>
                  <p className="mt-0.5 inline-flex items-center gap-1 font-semibold text-[#1E2933]">
                    <MapPin className="h-4 w-4 text-[#168653]" />
                    {buyer.registeredLocation || tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("preferredVarieties")}</p>
                  <p className="mt-0.5 font-semibold text-[#1E2933]">
                    {buyer.preferredVarieties || tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("quantityRange")}</p>
                  <p className="mt-0.5 font-semibold text-[#1E2933]">
                    {buyer.minOrderQuantity || buyer.maxOrderQuantity
                      ? `${buyer.minOrderQuantity ?? "0"} – ${buyer.maxOrderQuantity ?? "∞"} ${buyer.quantityUnit ?? ""}`
                      : tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("expectedQuality")}</p>
                  <p className="mt-0.5 font-semibold text-[#1E2933]">
                    {buyer.expectedQuality ? `Grade ${buyer.expectedQuality}` : tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("frequency")}</p>
                  <p className="mt-0.5 font-semibold text-[#1E2933]">
                    {buyer.purchasingFrequency || tCommon("notProvided")}
                  </p>
                </div>
                <div>
                  <p className="text-xs text-[#64748B]">{t("deliveryPref")}</p>
                  <p className="mt-0.5 font-semibold text-[#1E2933]">
                    {buyer.deliveryPreference || tCommon("notProvided")}
                  </p>
                </div>
              </div>

              {/* Explicit Connection Request / Close */}
              <div className="border-t border-[#E5EAE5] pt-4">
                {buyer.connectionStatus === "NONE" ||
                buyer.connectionStatus === "DECLINED" ||
                buyer.connectionStatus === "CLOSED" ? (
                  <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
                    <div className="flex-1">
                      <FarmerInput
                        label={tCommon("requestConnection")}
                        value={connectionNote}
                        onChange={(e) => setConnectionNote(e.target.value)}
                        placeholder={t("connectionNotePlaceholder")}
                      />
                    </div>
                    <FarmerButton
                      disabled={connBusy}
                      onClick={() => void handleRequestConnection()}
                    >
                      <Handshake className="h-4 w-4" />
                      {tCommon("requestConnection")}
                    </FarmerButton>
                  </div>
                ) : (
                  <div className="flex flex-wrap items-center justify-between gap-3">
                    <span className="inline-flex items-center gap-2 text-xs font-semibold text-[#174B35]">
                      <CheckCircle2 className="h-4 w-4 text-[#168653]" />
                      {connectionStatusLabel(buyer.connectionStatus)}
                    </span>
                    <div className="flex gap-2">
                      <FarmerButton variant="secondary" size="sm" href="/farmer/connections">
                        {tNav("items.buyerConnections")}
                      </FarmerButton>
                      <FarmerButton
                        variant="ghost"
                        size="sm"
                        disabled={connBusy}
                        onClick={() => void handleCloseConnection()}
                      >
                        {tCommon("closeConnection")}
                      </FarmerButton>
                    </div>
                  </div>
                )}
              </div>
            </div>
          </FarmerInfoCard>

          {/* Crop Preferences */}
          {buyer.cropPreferences.length > 0 && (
            <FarmerInfoCard title={t("preferences")}>
              <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
                {buyer.cropPreferences.map((pref) => (
                  <div
                    key={pref.id}
                    className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3.5 text-xs"
                  >
                    <p className="text-sm font-bold text-[#1E2933]">{pref.cropName}</p>
                    <p className="mt-1 text-[#64748B]">
                      {pref.preferredVariety || tCommon("notProvided")}
                      {pref.preferredQuality ? ` · Grade ${pref.preferredQuality}` : ""}
                    </p>
                    {(pref.minQuantity || pref.maxQuantity) && (
                      <p className="mt-1 font-medium text-[#174B35]">
                        {pref.minQuantity ?? 0} – {pref.maxQuantity ?? "∞"} {pref.unit ?? ""}
                      </p>
                    )}
                  </div>
                ))}
              </div>
            </FarmerInfoCard>
          )}

          {/* Active Requirements */}
          <FarmerInfoCard title={t("requirements")}>
            {buyer.activeRequirements.length === 0 ? (
              <p className="text-xs text-[#64748B]">{tCommon("notProvided")}</p>
            ) : (
              <div className="space-y-3">
                {buyer.activeRequirements.map((req) => (
                  <div
                    key={req.requirementId}
                    className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4"
                  >
                    <div className="space-y-1">
                      <div className="flex items-center gap-2">
                        <PackageCheck className="h-4 w-4 text-[#168653]" />
                        <span className="font-bold text-[#1E2933]">{req.cropName}</span>
                        {req.varietyPreference && (
                          <span className="text-xs text-[#64748B]">({req.varietyPreference})</span>
                        )}
                      </div>
                      <p className="text-xs text-[#64748B]">
                        {req.requestedQuantity} {req.unit} · Grade {req.minQuality} ·{" "}
                        {req.deliveryLocation || tCommon("notProvided")} · {req.requiredBy}
                      </p>
                    </div>
                    <FarmerButton
                      variant="secondary"
                      size="sm"
                      href={`/farmer/requirements/${req.requirementId}`}
                    >
                      {tCommon("viewRequirement")}
                    </FarmerButton>
                  </div>
                ))}
              </div>
            )}
          </FarmerInfoCard>

          {/* Direct Inquiry Form */}
          <SendInquiryPanel
            buyerId={buyer.buyerId}
            buyerName={buyer.displayName}
            eligibleSupplies={eligibleSupplies}
          />
        </>
      )}
    </div>
  );
}
