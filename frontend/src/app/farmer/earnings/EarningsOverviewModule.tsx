"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import {
  AlertTriangle,
  CheckCircle2,
  Clock,
  CreditCard,
  IndianRupee,
  RefreshCw,
  TrendingUp,
  Wallet,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  getFarmerEarningsOverview,
  type EarningsOverviewDto,
} from "@/lib/farmerStage8Api";
import {
  FinanceKpiCard,
  FinanceStatusBadge,
  GatewayStatusBanner,
  formatDateTime,
  formatInr,
} from "@/components/farmer/FinanceUi";

export default function EarningsOverviewModule() {
  const t = useTranslations();
  const [data, setData] = useState<EarningsOverviewDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await getFarmerEarningsOverview();
      setData(res);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) {
        await load();
      }
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  const maxCrop = Math.max(1, ...(data?.cropBreakdown.map((c) => Number(c.amount)) ?? [1]));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">
            {t("farmer.stage8.earnings.title")}
          </h1>
          <p className="mt-1 text-sm text-[#64748B]">
            {t("farmer.stage8.earnings.subtitle")}
          </p>
        </div>
        <button
          type="button"
          onClick={() => void load()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35] disabled:opacity-60"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          {t("farmer.stage8.common.refresh")}
        </button>
      </div>

      {data && (
        <GatewayStatusBanner
          status={data.gatewayStatus}
          title={t("farmer.stage8.common.gatewayNoticeTitle")}
        />
      )}

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      {loading && !data ? (
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-8 text-center text-sm text-[#64748B]">
          {t("farmer.stage8.common.loading")}
        </div>
      ) : data ? (
        <>
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <FinanceKpiCard
              label={t("farmer.stage8.earnings.totalOrderValue")}
              value={formatInr(data.totalOrderValue, data.currency)}
              icon={<IndianRupee className="h-4 w-4" />}
            />
            <FinanceKpiCard
              label={t("farmer.stage8.earnings.grossEarnings")}
              value={formatInr(data.grossFarmerEarnings, data.currency)}
              tone="green"
              icon={<TrendingUp className="h-4 w-4" />}
            />
            <FinanceKpiCard
              label={t("farmer.stage8.earnings.paymentsReceived")}
              value={formatInr(data.paymentsReceived, data.currency)}
              tone="green"
              icon={<CheckCircle2 className="h-4 w-4" />}
            />
            <FinanceKpiCard
              label={t("farmer.stage8.earnings.pendingPayments")}
              value={formatInr(data.pendingPayments, data.currency)}
              tone="amber"
              icon={<Clock className="h-4 w-4" />}
            />
            <FinanceKpiCard
              label={t("farmer.stage8.earnings.availableForSettlement")}
              value={formatInr(data.availableForSettlement, data.currency)}
              tone="green"
              icon={<Wallet className="h-4 w-4" />}
            />
            <FinanceKpiCard
              label={t("farmer.stage8.earnings.settlementInProgress")}
              value={formatInr(data.settlementInProgress, data.currency)}
              tone="amber"
              icon={<CreditCard className="h-4 w-4" />}
            />
            <FinanceKpiCard
              label={t("farmer.stage8.earnings.successfullySettled")}
              value={formatInr(data.successfullySettled, data.currency)}
              tone="green"
              icon={<CheckCircle2 className="h-4 w-4" />}
            />
            <FinanceKpiCard
              label={t("farmer.stage8.earnings.refundsAndDeductions")}
              value={formatInr(data.refundsAndDeductions, data.currency)}
              icon={<AlertTriangle className="h-4 w-4" />}
            />
          </div>

          <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
            <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
              <h2 className="text-base font-bold text-[#174B35]">
                {t("farmer.stage8.earnings.monthlyTrend")}
              </h2>
              {data.monthlyTrend.length === 0 ? (
                <p className="text-sm text-[#64748B]">{t("farmer.stage8.earnings.noTrendData")}</p>
              ) : (
                <div className="space-y-2.5">
                  {data.monthlyTrend.map((pt) => (
                    <div key={pt.label} className="flex items-center justify-between text-sm">
                      <span className="font-medium text-[#1E2933]">{pt.label}</span>
                      <span className="font-semibold text-[#168653]">
                        {formatInr(pt.amount, data.currency)} ({pt.count})
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
              <h2 className="text-base font-bold text-[#174B35]">
                {t("farmer.stage8.earnings.cropBreakdown")}
              </h2>
              {data.cropBreakdown.length === 0 ? (
                <p className="text-sm text-[#64748B]">{t("farmer.stage8.common.noRecords")}</p>
              ) : (
                <div className="space-y-3">
                  {data.cropBreakdown.map((c) => (
                    <div key={c.label} className="space-y-1">
                      <div className="flex items-center justify-between text-xs font-medium text-[#1E2933]">
                        <span>{c.label}</span>
                        <span>{formatInr(c.amount, data.currency)}</span>
                      </div>
                      <div className="h-2 w-full overflow-hidden rounded-full bg-[#F6F8F5]">
                        <div
                          className="h-full rounded-full bg-[#168653]"
                          style={{ width: `${Math.min(100, (Number(c.amount) / maxCrop) * 100)}%` }}
                        />
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>

          <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-[#174B35]">
                {t("farmer.stage8.earnings.recentActivity")}
              </h2>
              <Link href="/farmer/transactions" className="text-xs font-semibold text-[#168653] hover:underline">
                {t("farmer.portal.items.transactionHistory")}
              </Link>
            </div>
            {data.recentActivity.length === 0 ? (
              <p className="text-sm text-[#64748B]">{t("farmer.stage8.transactions.empty")}</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="border-b border-[#E5EAE5] text-xs text-[#64748B]">
                    <tr>
                      <th className="py-2 pr-3">{t("farmer.stage8.common.reference")}</th>
                      <th className="py-2 pr-3">{t("farmer.stage8.transactions.category")}</th>
                      <th className="py-2 pr-3">{t("farmer.stage8.common.amount")}</th>
                      <th className="py-2 pr-3">{t("farmer.stage8.common.status")}</th>
                      <th className="py-2">{t("farmer.stage8.common.date")}</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#F0F4F0]">
                    {data.recentActivity.map((tx) => (
                      <tr key={tx.id}>
                        <td className="py-2.5 pr-3 font-mono text-xs">{tx.transactionReference}</td>
                        <td className="py-2.5 pr-3 text-xs">{tx.category}</td>
                        <td className="py-2.5 pr-3 font-semibold text-[#1E2933]">
                          {tx.direction === "DEBIT" ? "-" : "+"}
                          {formatInr(tx.amount, tx.currency)}
                        </td>
                        <td className="py-2.5 pr-3"><FinanceStatusBadge status={tx.status} /></td>
                        <td className="py-2.5 text-xs text-[#64748B]">{formatDateTime(tx.createdAt)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      ) : null}
    </div>
  );
}
