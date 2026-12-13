"use client";

import React, { useCallback, useEffect, useState } from "react";
import { FileText, Printer, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  generateFarmerOrderInvoice,
  listFarmerInvoices,
  type InvoiceDto,
} from "@/lib/farmerStage8Api";
import {
  FinanceStatusBadge,
  formatDateTime,
  formatInr,
} from "@/components/farmer/FinanceUi";

export default function InvoicesModule() {
  const t = useTranslations();
  const [items, setItems] = useState<InvoiceDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [orderId, setOrderId] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setItems(await listFarmerInvoices());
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

  async function handleGenerate(e: React.FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await generateFarmerOrderInvoice(Number(orderId));
      setOrderId("");
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  // Commented by agent, reason: Use canonical Tailwind v4 spacing class min-w-55 instead of min-w-[220px]
  // <label className="min-w-[220px] flex-1 block text-xs font-semibold text-[#64748B]">
  // End commented by agent
  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage8.invoices.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage8.invoices.subtitle")}</p>
        </div>
        <div className="flex items-center gap-2 print:hidden">
          <button
            type="button"
            onClick={() => window.print()}
            className="inline-flex items-center gap-2 rounded-xl border border-[#D4E6DA] bg-white px-4 py-2 text-sm font-semibold text-[#174B35] hover:bg-[#EAF7EF]"
          >
            <Printer className="h-4 w-4" />
            {t("farmer.stage8.common.printInvoice")}
          </button>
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
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      <form onSubmit={(e) => void handleGenerate(e)} className="flex flex-wrap items-end gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-5 print:hidden">
        <label className="min-w-55 flex-1 block text-xs font-semibold text-[#64748B]">
          {t("farmer.stage8.invoices.generateTitle")} ({t("farmer.stage8.common.order")} ID)
          <input
            type="number"
            required
            value={orderId}
            onChange={(e) => setOrderId(e.target.value)}
            className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm text-[#1E2933]"
          />
        </label>
        <button
          type="submit"
          disabled={submitting}
          className="rounded-xl bg-[#174B35] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#168653] disabled:opacity-60"
        >
          {submitting ? t("farmer.stage8.common.saving") : t("farmer.stage8.invoices.generateBtn")}
        </button>
      </form>

      {items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <FileText className="mx-auto h-10 w-10 text-[#168653]/60" />
          <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage8.invoices.empty")}</p>
        </div>
      ) : (
        <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {items.map((inv) => (
            <div key={inv.id} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-2">
              <div className="flex items-center justify-between">
                <span className="font-mono text-sm font-bold text-[#174B35]">{inv.invoiceNumber}</span>
                <FinanceStatusBadge status={inv.paymentStatus} />
              </div>
              <p className="text-xs text-[#64748B]">{inv.documentType} • {inv.orderNumber}</p>
              <div className="grid grid-cols-2 gap-2 pt-2 text-xs">
                <p><span className="text-[#64748B]">{t("farmer.stage8.invoices.seller")}:</span> {inv.sellerName}</p>
                <p><span className="text-[#64748B]">{t("farmer.stage8.invoices.buyer")}:</span> {inv.buyerName}</p>
              </div>
              <div className="flex items-center justify-between border-t border-[#F0F4F0] pt-3">
                <span className="text-xs text-[#64748B]">{formatDateTime(inv.issuedAt)}</span>
                <span className="text-base font-bold text-[#174B35]">{formatInr(inv.totalAmount, inv.currency)}</span>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
