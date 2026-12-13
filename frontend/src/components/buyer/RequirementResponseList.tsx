"use client";

import { useState } from "react";
import { BadgeCheck, MapPin, MessageSquareText, PackageCheck } from "lucide-react";
import { BuyerButton, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import {
  respondToBuyerRequirementInquiry,
  type BuyerRequirementInquiryDto,
} from "@/lib/buyerPortalApi";
import { useTranslations } from "@/i18n/I18nProvider";

const TERMINAL_STATUSES = new Set(["ACCEPTED", "DECLINED", "WITHDRAWN", "EXPIRED", "CLOSED"]);

export default function RequirementResponseList({
  responses,
  onUpdated,
}: {
  responses: BuyerRequirementInquiryDto[];
  onUpdated: (response: BuyerRequirementInquiryDto) => void;
}) {
  const t = useTranslations("buyer.requirements");
  const tStage7 = useTranslations("buyer.portal.stage7");
  const [messages, setMessages] = useState<Record<number, string>>({});
  const [sending, setSending] = useState<number | null>(null);
  const [feedback, setFeedback] = useState<Record<number, string>>({});
  const [errors, setErrors] = useState<Record<number, string>>({});

  const sendClarification = async (response: BuyerRequirementInquiryDto) => {
    const message = (messages[response.inquiryId] ?? "").trim();
    if (!message || sending !== null) return;
    setSending(response.inquiryId);
    setErrors((previous) => ({ ...previous, [response.inquiryId]: "" }));
    try {
      const updated = await respondToBuyerRequirementInquiry(response.inquiryId, message);
      onUpdated(updated);
      setMessages((previous) => ({ ...previous, [response.inquiryId]: "" }));
      setFeedback((previous) => ({
        ...previous,
        [response.inquiryId]: t("clarificationSent"),
      }));
    } catch (error) {
      setErrors((previous) => ({
        ...previous,
        [response.inquiryId]: error instanceof Error ? error.message : t("retry"),
      }));
    } finally {
      setSending(null);
    }
  };

  return (
    <div className="space-y-4">
      {responses.map((response) => {
        const snapshot = response.supplySnapshot;
        const terminal = TERMINAL_STATUSES.has(response.status);
        return (
          <article
            key={response.inquiryId}
            className="space-y-4 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-5"
          >
            <header className="flex flex-wrap items-start justify-between gap-3">
              <div className="min-w-0">
                <p className="text-[11px] font-bold uppercase tracking-wide text-[#168653]">
                  {t("initialResponseNote")}
                </p>
                <h3 className="mt-1 text-base font-bold text-[#174B35]">{response.farmerName}</h3>
                <p className="mt-1 text-sm text-[#475569]">
                  {response.cropName}
                  {response.cropVariety ? ` · ${response.cropVariety}` : ""}
                </p>
              </div>
              <BuyerStatusBadge status={response.status} />
            </header>

            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <Metric label={t("proposedQuantity")} value={`${response.proposedQuantity} ${response.unit}`} />
              <Metric
                label={t("proposedPrice")}
                value={response.proposedPricePerUnit == null
                  ? t("notAvailable")
                  : `₹${response.proposedPricePerUnit} / ${response.unit}`}
              />
              <Metric
                label={t("availableQuantity")}
                value={snapshot ? `${snapshot.remainingQuantity} ${snapshot.unit}` : t("notAvailable")}
              />
              <Metric
                label={t("quality")}
                value={snapshot?.quality ?? t("notAvailable")}
              />
            </div>

            <div className="flex flex-wrap gap-x-5 gap-y-2 text-xs text-[#64748B]">
              <span className="inline-flex items-center gap-1.5">
                <MapPin className="h-3.5 w-3.5 text-[#168653]" />
                {snapshot?.approximateLocation ?? t("notAvailable")}
              </span>
              <span className="inline-flex items-center gap-1.5">
                <BadgeCheck className="h-3.5 w-3.5 text-[#168653]" />
                {t("verification")}: {snapshot?.supplierVerification ?? t("notAvailable")}
              </span>
              <span className="inline-flex items-center gap-1.5">
                <PackageCheck className="h-3.5 w-3.5 text-[#168653]" />
                {t("evidence")}: {snapshot?.evidenceStatus ?? t("notAvailable")} · {snapshot?.inspectionStatus ?? t("notAvailable")}
              </span>
            </div>

            <p className="rounded-xl bg-[#F6F8F5] p-3 text-xs leading-5 text-[#475569]">
              {t("listingAvailability")}: {snapshot?.availableFrom ?? t("notAvailable")}
              {snapshot?.availableUntil ? ` – ${snapshot.availableUntil}` : ""}
              {" · "}{t("availabilityDisclaimer")}
            </p>

            <div className="rounded-xl border border-[#E5EAE5] p-3">
              <div className="mb-1 flex items-center gap-2 text-xs font-semibold text-[#174B35]">
                <MessageSquareText className="h-4 w-4" />
                {t("supplier")}
              </div>
              <p className="whitespace-pre-wrap text-sm leading-6 text-[#475569]">{response.message}</p>
              {response.buyerResponse && (
                <p className="mt-3 border-t border-[#E5EAE5] pt-3 text-sm text-[#174B35]">
                  {response.buyerResponse}
                </p>
              )}
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3">
              <BuyerButton
                href={`/buyer/marketplace/${response.supplyListingId}`}
                variant="secondary"
                size="sm"
              >
                {t("viewSupplierListing")}
              </BuyerButton>
              <BuyerButton
                href={`/buyer/offers/create?listingId=${response.supplyListingId}&requirementId=${response.requirementId}`}
                size="sm"
              >
                {tStage7("makeOffer")}
              </BuyerButton>
              {terminal && <p className="text-xs text-[#64748B]">{t("responseClosed")}</p>}
            </div>

            {!terminal && (
              <div className="space-y-2 border-t border-[#E5EAE5] pt-4">
                <label className="block text-xs font-semibold text-[#174B35]">
                  {t("clarificationLabel")}
                  <textarea
                    rows={2}
                    maxLength={1200}
                    value={messages[response.inquiryId] ?? ""}
                    onChange={(event) =>
                      setMessages((previous) => ({
                        ...previous,
                        [response.inquiryId]: event.target.value,
                      }))
                    }
                    placeholder={t("clarificationPlaceholder")}
                    className="mt-2 w-full rounded-xl border border-[#E5EAE5] bg-white px-3 py-2.5 text-sm font-normal text-[#1E2933] outline-none focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF]"
                  />
                </label>
                {feedback[response.inquiryId] && (
                  <p role="status" className="text-xs font-medium text-[#168653]">
                    {feedback[response.inquiryId]}
                  </p>
                )}
                {errors[response.inquiryId] && (
                  <p role="alert" className="text-xs font-medium text-rose-700">
                    {errors[response.inquiryId]}
                  </p>
                )}
                <div className="flex justify-end">
                  <BuyerButton
                    size="sm"
                    disabled={sending !== null || !(messages[response.inquiryId] ?? "").trim()}
                    onClick={() => void sendClarification(response)}
                  >
                    {sending === response.inquiryId ? t("loading") : t("sendClarification")}
                  </BuyerButton>
                </div>
              </div>
            )}
          </article>
        );
      })}
    </div>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-xl bg-[#F6F8F5] px-3 py-2.5">
      <p className="text-[10px] font-semibold uppercase tracking-wide text-[#64748B]">{label}</p>
      <p className="mt-1 text-sm font-semibold text-[#174B35]">{value}</p>
    </div>
  );
}
