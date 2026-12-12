"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { CreditCard, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { listFarmerPayments, type PaymentDto } from "@/lib/farmerStage8Api";
import {
  FinanceStatusBadge,
  formatDateTime,
  formatInr,
} from "@/components/farmer/FinanceUi";

export default function PaymentsModule() {
  const t = useTranslations();
  const [items, setItems] = useState<PaymentDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setItems(await listFarmerPayments());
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

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage8.payments.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage8.payments.subtitle")}</p>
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

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      {loading && items.length === 0 ? (
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-8 text-center text-sm text-[#64748B]">
          {t("farmer.stage8.common.loading")}
        </div>
      ) : items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <CreditCard className="mx-auto h-10 w-10 text-[#168653]/60" />
          <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage8.payments.empty")}</p>
        </div>
      ) : (
        <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white p-4">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-[#E5EAE5] text-xs text-[#64748B]">
              <tr>
                <th className="py-2 pr-3">{t("farmer.stage8.common.reference")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.common.order")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.common.amount")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.payments.provider")}</th>
                <th className="py-2 pr-3">{t("farmer.stage8.common.status")}</th>
                <th className="py-2">{t("farmer.stage8.payments.verifiedAt")}</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-[#F0F4F0]">
              {items.map((p) => (
                <tr key={p.id}>
                  <td className="py-3 pr-3 font-mono text-xs">{p.paymentReference}</td>
                  <td className="py-3 pr-3">
                    <Link href={`/farmer/orders/${p.orderId}`} className="font-mono text-xs font-semibold text-[#168653] hover:underline">
                      {p.orderNumber}
                    </Link>
                  </td>
                  <td className="py-3 pr-3 font-semibold">{formatInr(p.paymentAmount, p.currency)}</td>
                  <td className="py-3 pr-3 text-xs">{p.gatewayProvider}</td>
                  <td className="py-3 pr-3"><FinanceStatusBadge status={p.status} /></td>
                  <td className="py-3 text-xs text-[#64748B]">{formatDateTime(p.verifiedAt ?? p.initiatedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
