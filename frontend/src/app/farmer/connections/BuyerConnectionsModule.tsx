"use client";

import Link from "next/link";
import { useCallback, useEffect, useMemo, useState } from "react";
import { Handshake, MapPin, ShieldCheck, XCircle } from "lucide-react";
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
  FarmerTabs,
} from "@/components/farmer/FarmerUi";
import {
  connectionStatusTone,
  useStage6Labels,
} from "@/components/farmer/MarketplaceUi";
import {
  closeBuyerConnection,
  fetchMyConnections,
  Stage6ApiError,
  type BuyerConnectionDto,
} from "@/lib/farmerStage6Api";

export default function BuyerConnectionsModule() {
  const t = useTranslations("farmer.stage6.connections");
  const tCommon = useTranslations("farmer.stage6.common");
  const tNav = useTranslations("farmer.portal");
  const { categoryLabel, connectionStatusLabel } = useStage6Labels();

  const [connections, setConnections] = useState<BuyerConnectionDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState("ALL");
  const [busyId, setBusyId] = useState<number | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(
    null
  );

  const loadConnections = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const list = await fetchMyConnections();
      setConnections(list);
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
      await loadConnections();
    });
    return () => {
      cancelled = true;
    };
  }, [loadConnections]);

  const filtered = useMemo(() => {
    if (activeTab === "ALL") return connections;
    return connections.filter((c) => c.status === activeTab);
  }, [connections, activeTab]);

  const handleClose = async (connectionId: number) => {
    setBusyId(connectionId);
    setFeedback(null);
    try {
      const updated = await closeBuyerConnection(connectionId);
      setConnections((prev) =>
        prev.map((c) => (c.connectionId === connectionId ? updated : c))
      );
      setFeedback({ tone: "success", message: tCommon("closeConnection") });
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
          <FarmerButton href="/farmer/buyers">{tNav("items.discoverBuyers")}</FarmerButton>
        }
      />

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      <FarmerTabs
        activeKey={activeTab}
        onChange={setActiveTab}
        tabs={[
          { key: "ALL", label: t("tabs.ALL") },
          { key: "ACCEPTED", label: t("tabs.ACCEPTED") },
          { key: "PENDING", label: t("tabs.PENDING") },
          { key: "DECLINED", label: t("tabs.DECLINED") },
          { key: "CLOSED", label: t("tabs.CLOSED") },
        ]}
      />

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadConnections()}
        />
      ) : filtered.length === 0 ? (
        <FarmerEmptyState
          icon={Handshake}
          title={t("emptyTitle")}
          subtitle={t("emptySubtitle")}
          action={
            <FarmerButton href="/farmer/buyers">{tNav("items.discoverBuyers")}</FarmerButton>
          }
        />
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {filtered.map((conn) => (
            <FarmerInfoCard
              key={conn.connectionId}
              title={
                <Link
                  href={`/farmer/buyers/${conn.buyerId}`}
                  className="text-[#174B35] hover:underline"
                >
                  {conn.buyerDisplayName}
                </Link>
              }
              subtitle={`${categoryLabel(conn.buyerCategory)} · ${t("initiatedBy", { role: conn.initiatedBy })}`}
              actions={
                <FarmerStatusBadge tone={connectionStatusTone(conn.status)}>
                  {connectionStatusLabel(conn.status)}
                </FarmerStatusBadge>
              }
            >
              <div className="space-y-3 text-xs">
                <div className="flex flex-wrap items-center gap-3 text-[#64748B]">
                  <span className="inline-flex items-center gap-1">
                    <MapPin className="h-3.5 w-3.5 text-[#168653]" />
                    {conn.registeredLocation || tCommon("notProvided")}
                  </span>
                  <span className="inline-flex items-center gap-1">
                    <ShieldCheck className="h-3.5 w-3.5 text-[#168653]" />
                    {conn.buyerVerificationStatus}
                  </span>
                </div>

                {conn.requestNote && (
                  <p className="rounded-xl bg-[#F6F8F5] p-3 text-[#1E2933]">
                    <span className="font-semibold">{t("requestNote")}: </span>
                    {conn.requestNote}
                  </p>
                )}

                {conn.responseNote && (
                  <p className="rounded-xl border border-[#168653]/20 bg-[#EAF7EF]/50 p-3 text-[#1E2933]">
                    <span className="font-semibold">{t("responseNote")}: </span>
                    {conn.responseNote}
                  </p>
                )}

                <div className="flex flex-wrap items-center justify-between gap-2 border-t border-[#E5EAE5] pt-3">
                  <span className="text-[#64748B]">
                    {new Date(conn.updatedAt).toLocaleString("en-IN", {
                      day: "2-digit",
                      month: "short",
                      year: "numeric",
                    })}
                  </span>
                  <div className="flex gap-2">
                    <FarmerButton
                      variant="secondary"
                      size="sm"
                      href={`/farmer/buyers/${conn.buyerId}`}
                    >
                      {tCommon("viewProfile")}
                    </FarmerButton>
                    {(conn.status === "PENDING" || conn.status === "ACCEPTED") && (
                      <FarmerButton
                        variant="ghost"
                        size="sm"
                        disabled={busyId === conn.connectionId}
                        onClick={() => void handleClose(conn.connectionId)}
                      >
                        <XCircle className="h-3.5 w-3.5 text-rose-600" />
                        {tCommon("closeConnection")}
                      </FarmerButton>
                    )}
                  </div>
                </div>
              </div>
            </FarmerInfoCard>
          ))}
        </div>
      )}
    </div>
  );
}
