"use client";

import { useEffect, useState } from "react";
import { Camera, CheckCircle2, MapPin, ShieldCheck, XCircle } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { FarmerStatusBadge } from "@/components/farmer/FarmerUi";
import { fetchSupplyImageBlobUrl, type TrustSignalsDto } from "@/lib/farmerStage5Api";

export function supplyStatusTone(
  status: string
): "success" | "warning" | "info" | "danger" | "neutral" {
  switch (status) {
    case "AVAILABLE":
    case "EVIDENCE_ACCEPTED":
    case "PASSED":
      return "success";
    case "PENDING_VERIFICATION":
    case "PAUSED":
    case "RESERVED":
    case "PARTIALLY_ALLOCATED":
    case "CAPTURE_IN_PROGRESS":
    case "EVIDENCE_FLAGGED":
    case "SCHEDULED":
    case "IN_PROGRESS":
      return "warning";
    case "EVIDENCE_SUBMITTED":
    case "UNDER_REVIEW":
    case "SOLD":
      return "info";
    case "REJECTED":
    case "EVIDENCE_REJECTED":
    case "EXPIRED":
    case "FAILED":
    case "CANCELLED":
      return "danger";
    default:
      return "neutral";
  }
}

export function TrustSignalsGrid({ trust }: { trust: TrustSignalsDto }) {
  const t = useTranslations("farmer.stage5.trust");

  const items = [
    {
      key: "farmerVerified",
      active: trust.farmerAccountVerified,
      icon: ShieldCheck,
      label: t("farmerVerified"),
    },
    {
      key: "cameraRecorded",
      active: trust.cameraCaptureEvidenceRecorded,
      icon: Camera,
      label: t("cameraRecorded"),
    },
    {
      key: "locationRecorded",
      active: trust.locationEvidenceRecorded,
      icon: MapPin,
      label: t("locationRecorded"),
    },
    {
      key: "physicallyInspected",
      active: trust.qualityPhysicallyInspected,
      icon: CheckCircle2,
      label: t("physicallyInspected"),
    },
  ];

  return (
    <div>
      <p className="mb-2.5 text-xs font-semibold uppercase tracking-wider text-[#64748B]">
        {t("heading")}
      </p>
      <div className="grid gap-2.5 sm:grid-cols-2">
        {items.map((item) => {
          const Icon = item.icon;
          return (
            <div
              key={item.key}
              className={`flex items-center justify-between gap-2 rounded-xl border px-3.5 py-2.5 text-xs ${
                item.active
                  ? "border-[#168653]/30 bg-[#EAF7EF]/60 text-[#174B35]"
                  : "border-[#E5EAE5] bg-[#F6F8F5] text-[#64748B]"
              }`}
            >
              <span className="flex items-center gap-2 font-medium">
                <Icon className="h-4 w-4 shrink-0" />
                {item.label}
              </span>
              <FarmerStatusBadge tone={item.active ? "success" : "neutral"}>
                {item.active ? (
                  <CheckCircle2 className="h-3 w-3" />
                ) : (
                  <XCircle className="h-3 w-3" />
                )}
                {item.active ? t("recorded") : t("pending")}
              </FarmerStatusBadge>
            </div>
          );
        })}
      </div>
    </div>
  );
}

export function SupplyEvidenceImageThumb({
  listingId,
  imageId,
  alt,
  className = "h-36 w-full object-cover",
}: {
  listingId: number;
  imageId: number;
  alt: string;
  className?: string;
}) {
  const [blobUrl, setBlobUrl] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    let objectUrl: string | null = null;
    void fetchSupplyImageBlobUrl(listingId, imageId)
      .then((url) => {
        if (!active) {
          URL.revokeObjectURL(url);
          return;
        }
        objectUrl = url;
        setBlobUrl(url);
      })
      .catch(() => {
        if (active) setBlobUrl(null);
      });
    return () => {
      active = false;
      if (objectUrl) {
        URL.revokeObjectURL(objectUrl);
      }
    };
  }, [listingId, imageId]);

  if (!blobUrl) {
    return (
      <div className="flex h-36 w-full items-center justify-center bg-[#F6F8F5] text-xs text-[#64748B]">
        <Camera className="h-5 w-5 opacity-50" />
      </div>
    );
  }

  return (
    // eslint-disable-next-line @next/next/no-img-element
    <img src={blobUrl} alt={alt} className={className} />
  );
}
