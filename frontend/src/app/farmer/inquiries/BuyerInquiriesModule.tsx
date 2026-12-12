"use client";

import Link from "next/link";
import { useCallback, useEffect, useState } from "react";
import { MessageSquare, MessageSquarePlus, Send, XCircle } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerEmptyState,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  inquiryStatusTone,
  useStage6Labels,
} from "@/components/farmer/MarketplaceUi";
import {
  fetchMyInquiries,
  sendInquiryMessage,
  Stage6ApiError,
  withdrawInquiry,
  type BuyerInquiryDto,
} from "@/lib/farmerStage6Api";

export default function BuyerInquiriesModule() {
  const t = useTranslations("farmer.stage6.inquiries");
  const tCommon = useTranslations("farmer.stage6.common");
  const tNav = useTranslations("farmer.portal");
  const { categoryLabel, inquiryStatusLabel } = useStage6Labels();

  const [inquiries, setInquiries] = useState<BuyerInquiryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [replyDrafts, setReplyDrafts] = useState<Record<number, string>>({});
  const [busyId, setBusyId] = useState<number | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const loadInquiries = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await fetchMyInquiries();
      setInquiries(list);
    } catch (err) {
      setError(err instanceof Stage6ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadInquiries();
    });
    return () => {
      cancelled = true;
    };
  }, [loadInquiries]);

  const handleSendReply = async (inquiryId: number) => {
    const text = (replyDrafts[inquiryId] ?? "").trim();
    if (!text || busyId === inquiryId) return;
    setBusyId(inquiryId);
    setFeedback(null);
    try {
      const updated = await sendInquiryMessage(inquiryId, text);
      setReplyDrafts((prev) => ({ ...prev, [inquiryId]: "" }));
      setInquiries((prev) => prev.map((i) => (i.inquiryId === inquiryId ? updated : i)));
      setFeedback({ tone: "success", message: t("messageSent") });
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage6ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setBusyId(null);
    }
  };

  const handleWithdraw = async (inquiryId: number) => {
    setBusyId(inquiryId);
    setFeedback(null);
    try {
      const updated = await withdrawInquiry(inquiryId);
      setInquiries((prev) => prev.map((i) => (i.inquiryId === inquiryId ? updated : i)));
      setFeedback({ tone: "success", message: t("withdrawnSuccess") });
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage6ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setBusyId(null);
    }
  };

  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer" },
          { label: t("title") },
        ]}
        actions={
          <div className="flex flex-wrap gap-2">
            <FarmerButton variant="secondary" href="/farmer/buyers">
              {tNav("items.discoverBuyers")}
            </FarmerButton>
            <FarmerButton href="/farmer/requirements">
              {tNav("items.buyerRequirements")}
            </FarmerButton>
          </div>
        }
      />

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadInquiries()}
        />
      ) : inquiries.length === 0 ? (
        <FarmerEmptyState
          icon={MessageSquarePlus}
          title={t("emptyTitle")}
          subtitle={t("emptySubtitle")}
          action={
            <FarmerButton href="/farmer/buyers">{tNav("items.discoverBuyers")}</FarmerButton>
          }
        />
      ) : (
        <div className="space-y-4">
          {inquiries.map((inq) => {
            const canReply = inq.status !== "WITHDRAWN" && inq.status !== "CLOSED";
            const canWithdraw =
              inq.status === "SENT" || inq.status === "VIEWED" || inq.status === "RESPONDED";
            return (
              <FarmerInfoCard
                key={inq.inquiryId}
                title={
                  <span className="flex flex-wrap items-center gap-2">
                    <span>
                      #{inq.inquiryId} · {inq.cropName}
                      {inq.cropVariety ? ` (${inq.cropVariety})` : ""}
                    </span>
                    <span className="text-xs font-normal text-[#64748B]">→</span>
                    <Link
                      href={`/farmer/buyers/${inq.buyerId}`}
                      className="text-[#174B35] hover:underline"
                    >
                      {inq.buyerDisplayName}
                    </Link>
                  </span>
                }
                subtitle={`${categoryLabel(inq.buyerCategory)} · ${inq.proposedQuantity} ${inq.unit}${inq.proposedPricePerUnit ? ` @ ₹${inq.proposedPricePerUnit}/${inq.unit}` : ""}`}
                actions={
                  <div className="flex items-center gap-2">
                    <FarmerStatusBadge tone={inquiryStatusTone(inq.status)}>
                      {inquiryStatusLabel(inq.status)}
                    </FarmerStatusBadge>
                    {canWithdraw && (
                      <FarmerButton
                        variant="ghost"
                        size="sm"
                        disabled={busyId === inq.inquiryId}
                        onClick={() => void handleWithdraw(inq.inquiryId)}
                      >
                        <XCircle className="h-3.5 w-3.5 text-rose-600" />
                        {tCommon("withdraw")}
                      </FarmerButton>
                    )}
                  </div>
                }
              >
                <div className="space-y-4 text-xs">
                  {inq.buyerResponse && (
                    <div className="rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 p-3.5">
                      <p className="font-semibold text-[#174B35]">{t("buyerResponseLabel")}</p>
                      <p className="mt-1 text-sm text-[#1E2933]">{inq.buyerResponse}</p>
                    </div>
                  )}

                  <div>
                    <p className="mb-2 flex items-center gap-1.5 font-semibold text-[#1E2933]">
                      <MessageSquare className="h-4 w-4 text-[#168653]" />
                      {t("threadHeading")} ({inq.messages.length})
                    </p>
                    <div className="space-y-2">
                      {inq.messages.map((msg) => (
                        <div
                          key={msg.id}
                          className={`rounded-xl border p-3 ${
                            msg.senderRole === "BUYER"
                              ? "border-[#168653]/25 bg-[#EAF7EF]/45"
                              : "border-[#E5EAE5] bg-[#F6F8F5]"
                          }`}
                        >
                          <div className="flex items-center justify-between gap-2 text-[11px] text-[#64748B]">
                            <span className="font-semibold text-[#1E2933]">
                              {msg.senderName} ({msg.senderRole})
                            </span>
                            <span>
                              {new Date(msg.createdAt).toLocaleString("en-IN", {
                                day: "2-digit",
                                month: "short",
                                hour: "2-digit",
                                minute: "2-digit",
                              })}
                            </span>
                          </div>
                          <p className="mt-1 text-xs text-[#1E2933]">{msg.body}</p>
                        </div>
                      ))}
                    </div>
                  </div>

                  {canReply && (
                    <div className="flex flex-col gap-2 sm:flex-row">
                      <input
                        type="text"
                        value={replyDrafts[inq.inquiryId] ?? ""}
                        onChange={(e) =>
                          setReplyDrafts((prev) => ({ ...prev, [inq.inquiryId]: e.target.value }))
                        }
                        placeholder={t("replyPlaceholder")}
                        className="h-10 flex-1 rounded-xl border border-[#E5EAE5] bg-white px-3.5 text-sm text-[#1E2933] outline-none focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF]"
                      />
                      <FarmerButton
                        size="sm"
                        disabled={
                          busyId === inq.inquiryId || !(replyDrafts[inq.inquiryId] ?? "").trim()
                        }
                        onClick={() => void handleSendReply(inq.inquiryId)}
                      >
                        <Send className="h-3.5 w-3.5" />
                        {tCommon("send")}
                      </FarmerButton>
                    </div>
                  )}
                </div>
              </FarmerInfoCard>
            );
          })}
        </div>
      )}
    </div>
  );
}
