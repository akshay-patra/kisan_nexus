"use client";

import { ArrowRight, CheckCircle2, Layers } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerInfoCard,
  FarmerPageHeader,
  FarmerStatusBadge,
} from "./FarmerUi";

export type PlannedModuleKey =
  | "intelligence"
  | "farms"
  | "crops"
  | "documents"
  | "harvest"
  | "supplyVerification"
  | "buyers"
  | "requirements"
  | "inquiries"
  | "bids"
  | "negotiations"
  | "orderHistory"
  | "pickupSchedule"
  | "deliveryTracking"
  | "collectionCentres"
  | "earnings"
  | "payments"
  | "settlements"
  | "transactions"
  | "notifications"
  | "messages"
  | "support"
  | "settings"
  | "security";

export function PlannedModuleView({
  moduleKey,
  stage,
}: {
  moduleKey: PlannedModuleKey;
  stage: number;
}) {
  const t = useTranslations("farmer.portal");

  return (
    <div className="mx-auto w-full max-w-6xl px-4 py-6 sm:px-6 sm:py-7 lg:px-8">
      <FarmerPageHeader
        title={t(`modules.${moduleKey}.title`)}
        description={t(`modules.${moduleKey}.subtitle`)}
        badge={
          <FarmerStatusBadge tone="info">
            {t("stageLabel", { stage })}
          </FarmerStatusBadge>
        }
        actions={
          <FarmerButton variant="secondary" href="/farmer/dashboard">
            {t("backToDashboard")}
            <ArrowRight className="h-4 w-4" />
          </FarmerButton>
        }
      />

      <div className="grid gap-5 lg:grid-cols-[1.4fr_1fr]">
        <FarmerInfoCard
          title={t("plannedCapabilitiesHeading")}
          subtitle={t("uiFoundationBadge")}
        >
          <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-4">
            <div className="flex items-start gap-3">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#168653]">
                <Layers className="h-4.5 w-4.5" />
              </div>
              <div>
                <p className="text-sm font-semibold text-[#1E2933]">
                  {t("placeholderNoticeTitle")}
                </p>
                <p className="mt-1 text-xs leading-relaxed text-[#64748B]">
                  {t("placeholderNoticeBody", { stage })}
                </p>
              </div>
            </div>
          </div>

          <ul className="mt-5 space-y-3">
            {(["cap1", "cap2", "cap3"] as const).map((capKey) => (
              <li
                key={capKey}
                className="flex items-center gap-3 rounded-xl border border-[#E5EAE5] bg-white px-4 py-3 text-sm text-[#1E2933]"
              >
                <CheckCircle2 className="h-4 w-4 shrink-0 text-[#168653]" />
                <span>{t(`modules.${moduleKey}.${capKey}`)}</span>
              </li>
            ))}
          </ul>
        </FarmerInfoCard>

        <FarmerInfoCard title={t("quickNavigationHeading")}>
          <div className="flex flex-col gap-2.5">
            <FarmerButton variant="secondary" href="/farmer/dashboard" className="justify-between">
              <span>{t("backToDashboard")}</span>
              <ArrowRight className="h-4 w-4 text-[#168653]" />
            </FarmerButton>
            <FarmerButton variant="secondary" href="/farmer/supply" className="justify-between">
              <span>{t("openSupplies")}</span>
              <ArrowRight className="h-4 w-4 text-[#168653]" />
            </FarmerButton>
            <FarmerButton variant="secondary" href="/farmer/matches" className="justify-between">
              <span>{t("openMatches")}</span>
              <ArrowRight className="h-4 w-4 text-[#168653]" />
            </FarmerButton>
            <FarmerButton variant="secondary" href="/farmer/orders" className="justify-between">
              <span>{t("openOrders")}</span>
              <ArrowRight className="h-4 w-4 text-[#168653]" />
            </FarmerButton>
            <FarmerButton variant="secondary" href="/farmer/profile" className="justify-between">
              <span>{t("openProfile")}</span>
              <ArrowRight className="h-4 w-4 text-[#168653]" />
            </FarmerButton>
          </div>
        </FarmerInfoCard>
      </div>
    </div>
  );
}
