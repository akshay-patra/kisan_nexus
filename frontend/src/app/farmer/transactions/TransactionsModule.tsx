"use client";

import React, { useCallback, useEffect, useState } from "react";
import { Download, ReceiptText, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { listFarmerTransactions, type TransactionPageDto } from "@/lib/farmerStage8Api";
import {
  FinanceStatusBadge,
  formatDateTime,
  formatInr,
} from "@/components/farmer/FinanceUi";
import { tokenStore } from "@/lib/auth/tokenStore";

export default function TransactionsModule() {
  const t = useTranslations();
  const [data, setData] = useState<TransactionPageDto | null>(null);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async (pg: number) => {
    setLoading(true);
    setError(null);
    try {
      setData(await listFarmerTransactions(pg, 20));
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await load(page);
    });
    return () => {
      cancelled = true;
    };
  }, [load, page]);

  async function handleDownloadCsv() {
    try {
      const token = tokenStore.getAccessToken();
      const res = await fetch("/api/farmer/finance/transactions/export", {
        headers: token ? { Authorization: `Bearer ${token}` } : {},
        credentials: "include",
      });
      if (!res.ok) throw new Error("Export failed");
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = "kisan-nexus-statement.csv";
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage8.transactions.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage8.transactions.subtitle")}</p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => void handleDownloadCsv()}
            className="inline-flex items-center gap-2 rounded-xl border border-[#D4E6DA] bg-white px-4 py-2 text-sm font-semibold text-[#174B35] hover:bg-[#EAF7EF]"
          >
            <Download className="h-4 w-4" />
            {t("farmer.stage8.common.downloadCsv")}
          </button>
          <button
            type="button"
            onClick={() => void load(page)}
            disabled={loading}
            className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            {t("farmer.stage8.common.refresh")}
          </button>
        </div>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      {!data || data.items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <ReceiptText className="mx-auto h-10 w-10 text-[#168653]/60" />
          <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage8.transactions.empty")}</p>
        </div>
      ) : (
        <>
          <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white p-4">
            <table className="w-full text-left text-sm">
              <thead className="border-b border-[#E5EAE5] text-xs text-[#64748B]">
                <tr>
                  <th className="py-2 pr-3">{t("farmer.stage8.common.reference")}</th>
                  <th className="py-2 pr-3">{t("farmer.stage8.transactions.category")}</th>
                  <th className="py-2 pr-3">{t("farmer.stage8.transactions.direction")}</th>
                  <th className="py-2 pr-3">{t("farmer.stage8.common.amount")}</th>
                  <th className="py-2 pr-3">{t("farmer.stage8.transactions.description")}</th>
                  <th className="py-2 pr-3">{t("farmer.stage8.common.status")}</th>
                  <th className="py-2">{t("farmer.stage8.common.date")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#F0F4F0]">
                {data.items.map((tx) => (
                  <tr key={tx.id}>
                    <td className="py-3 pr-3 font-mono text-xs">{tx.transactionReference}</td>
                    <td className="py-3 pr-3 text-xs">{tx.category}</td>
                    <td className="py-3 pr-3 text-xs font-semibold">{tx.direction}</td>
                    <td className="py-3 pr-3 font-semibold">
                      {tx.direction === "DEBIT" ? "-" : "+"}
                      {formatInr(tx.amount, tx.currency)}
                    </td>
                    <td className="py-3 pr-3 text-xs text-[#64748B]">{tx.description}</td>
                    <td className="py-3 pr-3"><FinanceStatusBadge status={tx.status} /></td>
                    <td className="py-3 text-xs text-[#64748B]">{formatDateTime(tx.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {data.totalPages > 1 && (
            <div className="flex items-center justify-between rounded-2xl border border-[#E5EAE5] bg-white px-4 py-3 text-sm">
              <button
                type="button"
                disabled={page <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="rounded-xl border border-[#D4E6DA] px-3 py-1.5 font-medium text-[#174B35] disabled:opacity-40"
              >
                {t("farmer.stage8.common.previous")}
              </button>
              <span className="text-[#64748B]">
                {t("farmer.stage8.common.pageOf", { page: page + 1, total: data.totalPages })}
              </span>
              <button
                type="button"
                disabled={page + 1 >= data.totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="rounded-xl border border-[#D4E6DA] px-3 py-1.5 font-medium text-[#174B35] disabled:opacity-40"
              >
                {t("farmer.stage8.common.next")}
              </button>
            </div>
          )}
        </>
      )}
    </div>
  );
}
