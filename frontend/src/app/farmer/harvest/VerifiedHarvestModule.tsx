"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { useSearchParams } from "next/navigation";
import { Camera, Plus, ShieldCheck } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerEmptyState,
  FarmerErrorState,
  FarmerInfoCard,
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
import { VerifiedHarvestCapturePanel } from "@/components/farmer/VerifiedHarvestCapturePanel";
import {
  fetchSupplyPortalOverview,
  Stage5ApiError,
  type SupplyDetailDto,
} from "@/lib/farmerStage5Api";

export default function VerifiedHarvestModule() {
  const searchParams = useSearchParams();
  const initialListingId = searchParams.get("listingId");

  const t = useTranslations("farmer.stage5.verifiedHarvest");
  const tCommon = useTranslations("farmer.stage5.common");
  const tVer = useTranslations("farmer.stage5.verification");
  const tMy = useTranslations("farmer.stage5.mySupplies");
  const tNav = useTranslations("farmer.portal");
  const tEvidence = useTranslations("farmer.stage5.evidenceStatuses");

  const [supplies, setSupplies] = useState<SupplyDetailDto[]>([]);
  const [selectedId, setSelectedId] = useState<string>(initialListingId ?? "");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadSupplies = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const overview = await fetchSupplyPortalOverview();
      const list = overview.supplies ?? [];
      setSupplies(list);
      setSelectedId((prev) => {
        if (prev && list.some((item) => String(item.id) === prev)) return prev;
        if (initialListingId && list.some((item) => String(item.id) === initialListingId)) {
          return initialListingId;
        }
        return list[0] ? String(list[0].id) : "";
      });
    } catch (err) {
      setError(err instanceof Stage5ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [initialListingId, tCommon]);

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

  const selectedSupply = useMemo(
    () => supplies.find((s) => String(s.id) === selectedId) ?? null,
    [supplies, selectedId]
  );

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
          <FarmerButton variant="secondary" href="/farmer/supply/verification">
            <ShieldCheck className="h-4 w-4" />
            {tNav("items.supplyVerification")}
          </FarmerButton>
        }
      />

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
          icon={Camera}
          title={t("noSuppliesTitle")}
          subtitle={t("noSuppliesSubtitle")}
          action={
            <FarmerButton href="/farmer/supply/add">
              <Plus className="h-4 w-4" />
              {tMy("addSupply")}
            </FarmerButton>
          }
        />
      ) : (
        <>
          <FarmerInfoCard
            title={t("selectSupply")}
            actions={
              selectedSupply && (
                <div className="flex items-center gap-2">
                  <FarmerStatusBadge tone={supplyStatusTone(selectedSupply.verificationStatus)}>
                    {evidenceLabel(selectedSupply.verificationStatus)}
                  </FarmerStatusBadge>
                  <FarmerButton
                    variant="ghost"
                    size="sm"
                    href={`/farmer/supply/${selectedSupply.id}`}
                  >
                    {tCommon("viewDetails")}
                  </FarmerButton>
                </div>
              )
            }
          >
            <div className="space-y-4">
              <div className="max-w-lg">
                <FarmerSelect
                  label={t("selectSupply")}
                  value={selectedId}
                  onChange={(e) => setSelectedId(e.target.value)}
                >
                  {supplies.map((s) => (
                    <option key={s.id} value={s.id}>
                      #{s.id} — {s.cropName || s.productName} ({s.remainingQuantity} {s.unit} ·{" "}
                      {s.location || s.farmName || "-"})
                    </option>
                  ))}
                </FarmerSelect>
              </div>
              {selectedSupply && <TrustSignalsGrid trust={selectedSupply.trustSignals} />}
            </div>
          </FarmerInfoCard>

          {selectedSupply && (
            <>
              <VerifiedHarvestCapturePanel
                key={selectedSupply.id}
                supply={selectedSupply}
                onSubmitted={(result) => {
                  setSupplies((prev) =>
                    prev.map((item) => (item.id === result.supply.id ? result.supply : item))
                  );
                }}
              />

              {selectedSupply.images.length > 0 && (
                <FarmerInfoCard title={tVer("sections.photos")}>
                  <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
                    {selectedSupply.images.map((img) => (
                      <div
                        key={img.id}
                        className="overflow-hidden rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]"
                      >
                        <SupplyEvidenceImageThumb
                          listingId={selectedSupply.id}
                          imageId={img.id}
                          alt={img.originalFileName || `Photo #${img.id}`}
                          className="h-36 w-full"
                        />
                        <div className="p-2.5 text-[11px] text-[#64748B]">
                          <FarmerStatusBadge
                            tone={img.evidenceSource === "CAMERA_CAPTURE" ? "success" : "warning"}
                          >
                            {img.evidenceSource === "CAMERA_CAPTURE"
                              ? tVer("sourceCamera")
                              : tVer("sourceUpload")}
                          </FarmerStatusBadge>
                          <p className="mt-1 truncate font-mono">
                            {img.sha256Hash ? `${img.sha256Hash.slice(0, 14)}…` : "-"}
                          </p>
                        </div>
                      </div>
                    ))}
                  </div>
                </FarmerInfoCard>
              )}
            </>
          )}
        </>
      )}
    </div>
  );
}
