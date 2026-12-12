"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { AlertTriangle, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { listUnifiedComplaints, type UnifiedComplaintDto } from "@/lib/farmerStage9Api";
import { FinanceStatusBadge, formatDateTime } from "@/components/farmer/FinanceUi";

export default function ComplaintsModule() {
  const t = useTranslations();
  const [items, setItems] = useState<UnifiedComplaintDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setItems(await listUnifiedComplaints());
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await load();
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage9.complaints.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage9.complaints.subtitle")}</p>
        </div>
        <div className="flex items-center gap-2">
          <Link
            href="/farmer/logistics/issues"
            className="rounded-xl border border-[#D4E6DA] bg-white px-3.5 py-2 text-xs font-semibold text-[#174B35]"
          >
            {t("farmer.portal.items.deliveryIssues")}
          </Link>
          <Link
            href="/farmer/refunds"
            className="rounded-xl border border-[#D4E6DA] bg-white px-3.5 py-2 text-xs font-semibold text-[#174B35]"
          >
            {t("farmer.portal.items.refundsDisputes")}
          </Link>
          <button
            type="button"
            onClick={() => void load()}
            disabled={loading}
            className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            {t("farmer.stage9.common.refresh")}
          </button>
        </div>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      {items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <AlertTriangle className="mx-auto h-10 w-10 text-[#168653]/60" />
          <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage9.complaints.empty")}</p>
        </div>
      ) : (
        <div className="space-y-3">
          {items.map((c) => (
            <div key={`${c.sourceType}-${c.sourceId}`} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div className="flex items-center gap-2">
                  <span className="font-mono text-xs font-bold text-[#174B35]">{c.reference}</span>
                  <span className="rounded-full bg-[#F6F8F5] px-2 py-0.5 text-[11px] font-semibold text-[#64748B]">
                    {c.sourceType}
                  </span>
                </div>
                <FinanceStatusBadge status={c.status} />
              </div>
              <h2 className="text-base font-bold text-[#1E2933]">
                {c.subject} —{" "}
                <Link href={`/farmer/orders/${c.orderId}`} className="font-mono text-sm text-[#168653] hover:underline">
                  {c.orderNumber}
                </Link>
              </h2>
              <p className="text-sm text-[#64748B]">{c.description}</p>
              {c.resolutionNote && (
                <p className="rounded-xl bg-[#EAF7EF] p-3 text-xs text-[#174B35]">{c.resolutionNote}</p>
              )}
              <p className="text-xs text-[#64748B]">{formatDateTime(c.createdAt)}</p>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
