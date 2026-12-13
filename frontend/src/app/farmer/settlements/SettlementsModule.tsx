"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { RefreshCw, Wallet } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { createIdempotencyKey } from "@/lib/api/apiClient";
import {
  getFarmerSettlements,
  requestFarmerSettlement,
  type SettlementSummaryDto,
} from "@/lib/farmerStage8Api";
import {
  FinanceKpiCard,
  FinanceStatusBadge,
  GatewayStatusBanner,
  formatDateTime,
  formatInr,
} from "@/components/farmer/FinanceUi";

export default function SettlementsModule() {
  const t = useTranslations();
  const [data, setData] = useState<SettlementSummaryDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [orderId, setOrderId] = useState("");
  const [periodLabel, setPeriodLabel] = useState("");
  const pendingKeyRef = useRef<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await getFarmerSettlements());
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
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

  async function handleRequest(e: React.FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    if (!pendingKeyRef.current) {
      pendingKeyRef.current = createIdempotencyKey("stl");
    }
    try {
      await requestFarmerSettlement({
        orderId: Number(orderId),
        periodLabel: periodLabel.trim() || undefined,
        idempotencyKey: pendingKeyRef.current,
      });
      pendingKeyRef.current = null;
      setOrderId("");
      setPeriodLabel("");
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage8.settlements.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage8.settlements.subtitle")}</p>
        </div>
        <button
          type="button"
          onClick={() => void load()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          {t("farmer.stage8.common.refresh")}
        </button>
      </div>

      {data && (
        <>
          <GatewayStatusBanner
            status={data.payoutGatewayStatus}
            title={t("farmer.stage8.common.gatewayNoticeTitle")}
          />
          <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-5">
            <FinanceKpiCard label={t("farmer.stage8.settlements.eligible")} value={formatInr(data.totalEligibleAmount)} tone="green" />
            <FinanceKpiCard label={t("farmer.stage8.settlements.awaiting")} value={formatInr(data.awaitingSettlement)} tone="amber" />
            <FinanceKpiCard label={t("farmer.stage8.settlements.processing")} value={formatInr(data.processingAmount)} tone="amber" />
            <FinanceKpiCard label={t("farmer.stage8.settlements.completed")} value={formatInr(data.completedAmount)} tone="green" />
            <FinanceKpiCard label={t("farmer.stage8.settlements.failed")} value={formatInr(data.failedAmount)} />
          </div>
        </>
      )}

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      <form onSubmit={(e) => void handleRequest(e)} className="grid grid-cols-1 gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:grid-cols-3 sm:items-end">
        <label className="block text-xs font-semibold text-[#64748B]">
          {t("farmer.stage8.settlements.orderIdLabel")}
          <input
            type="number"
            required
            value={orderId}
            onChange={(e) => setOrderId(e.target.value)}
            className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm text-[#1E2933]"
          />
        </label>
        <label className="block text-xs font-semibold text-[#64748B]">
          {t("farmer.stage8.settlements.periodLabel")}
          <input
            type="text"
            value={periodLabel}
            onChange={(e) => setPeriodLabel(e.target.value)}
            className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm text-[#1E2933]"
          />
        </label>
        <button
          type="submit"
          disabled={submitting}
          className="rounded-xl bg-[#174B35] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#168653] disabled:opacity-60"
        >
          {submitting ? t("farmer.stage8.common.saving") : t("farmer.stage8.settlements.requestBtn")}
        </button>
      </form>

      {!data || data.settlements.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <Wallet className="mx-auto h-10 w-10 text-[#168653]/60" />
          <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage8.settlements.empty")}</p>
        </div>
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white p-4">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E5EAE5] text-xs text-[#64748B]">
              <tr>
                <th className="py-2 pr-3">{t("farmer.stage8.common.reference")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.settlements.gross")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.settlements.fees")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.settlements.deductions")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.settlements.netPayable")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.common.status")}</th>
                <th className="py-2">{t("farmer.stage8.common.date")}</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#F0F4F0]">
              {data.settlements.map((s) => (
                <tr key={s.id}>
                  <td className="py-3 pr-3 font-mono text-xs">{s.settlementReference}</td>
                  <td className="py-3 pr-3">{formatInr(s.grossAmount, s.currency)}</td>
                  <td className="py-3 pr-3 text-xs">{formatInr(s.platformFeeAmount, s.currency)}</td>
                  <td className="py-3 pr-3 text-xs">{formatInr(s.deductionAmount, s.currency)}</td>
                  <td className="py-3 pr-3 font-bold text-[#174B35]">{formatInr(s.netPayableAmount, s.currency)}</td>
                  <td className="py-3 pr-3"><FinanceStatusBadge status={s.status} /></td>
                  <td className="py-3 text-xs text-[#64748B]">{formatDateTime(s.completedAt ?? s.initiatedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
