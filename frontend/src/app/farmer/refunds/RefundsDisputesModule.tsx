"use client";

import React, { useCallback, useEffect, useRef, useState } from "react";
import { RefreshCw, ShieldCheck } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import { createIdempotencyKey } from "@/lib/api/apiClient";
import {
  createFarmerDispute,
  listFarmerDisputes,
  listFarmerRefunds,
  requestFarmerRefund,
  type FinancialDisputeDto,
  type RefundDto,
} from "@/lib/farmerStage8Api";
import {
  FinanceStatusBadge,
  formatDateTime,
  formatInr,
} from "@/components/farmer/FinanceUi";

export default function RefundsDisputesModule() {
  const t = useTranslations();
  const [refunds, setRefunds] = useState<RefundDto[]>([]);
  const [disputes, setDisputes] = useState<FinancialDisputeDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [paymentId, setPaymentId] = useState("");
  const [refundAmount, setRefundAmount] = useState("");
  const [refundReason, setRefundReason] = useState("");
  const pendingRefundKeyRef = useRef<string | null>(null);

  const [orderId, setOrderId] = useState("");
  const [subject, setSubject] = useState("");
  const [description, setDescription] = useState("");
  const [disputedAmount, setDisputedAmount] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [r, d] = await Promise.all([listFarmerRefunds(), listFarmerDisputes()]);
      setRefunds(r);
      setDisputes(d);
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

  async function handleRefund(e: React.FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    if (!pendingRefundKeyRef.current) {
      pendingRefundKeyRef.current = createIdempotencyKey("ref");
    }
    try {
      await requestFarmerRefund({
        paymentId: Number(paymentId),
        refundAmount: Number(refundAmount),
        reason: refundReason.trim(),
        idempotencyKey: pendingRefundKeyRef.current,
      });
      pendingRefundKeyRef.current = null;
      setPaymentId("");
      setRefundAmount("");
      setRefundReason("");
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleDispute(e: React.FormEvent) {
    e.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await createFarmerDispute({
        orderId: Number(orderId),
        subject: subject.trim(),
        description: description.trim(),
        disputedAmount: disputedAmount ? Number(disputedAmount) : undefined,
      });
      setOrderId("");
      setSubject("");
      setDescription("");
      setDisputedAmount("");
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
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage8.refunds.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage8.refunds.subtitle")}</p>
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

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <form onSubmit={(e) => void handleRefund(e)} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
          <h2 className="text-base font-bold text-[#174B35]">{t("farmer.stage8.refunds.requestRefundTitle")}</h2>
          <input
            type="number"
            required
            placeholder={t("farmer.stage8.refunds.paymentIdLabel")}
            value={paymentId}
            onChange={(e) => setPaymentId(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="number"
            step="0.01"
            min="0.01"
            required
            placeholder={t("farmer.stage8.refunds.refundAmountLabel")}
            value={refundAmount}
            onChange={(e) => setRefundAmount(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="text"
            required
            placeholder={t("farmer.stage8.refunds.reasonLabel")}
            value={refundReason}
            onChange={(e) => setRefundReason(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-xl bg-[#174B35] px-4 py-2 text-sm font-semibold text-white hover:bg-[#168653] disabled:opacity-60"
          >
            {t("farmer.stage8.common.submit")}
          </button>
        </form>

        <form onSubmit={(e) => void handleDispute(e)} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
          <h2 className="text-base font-bold text-[#174B35]">{t("farmer.stage8.refunds.openDisputeTitle")}</h2>
          <input
            type="number"
            required
            placeholder={`${t("farmer.stage8.common.order")} ID`}
            value={orderId}
            onChange={(e) => setOrderId(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="text"
            required
            placeholder={t("farmer.stage8.refunds.subjectLabel")}
            value={subject}
            onChange={(e) => setSubject(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <textarea
            rows={2}
            required
            placeholder={t("farmer.stage8.refunds.descriptionLabel")}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="number"
            step="0.01"
            placeholder={t("farmer.stage8.refunds.disputedAmountLabel")}
            value={disputedAmount}
            onChange={(e) => setDisputedAmount(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <button
            type="submit"
            disabled={submitting}
            className="w-full rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35] disabled:opacity-60"
          >
            {t("farmer.stage8.common.submit")}
          </button>
        </form>
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
          <h2 className="text-base font-bold text-[#174B35]">{t("farmer.stage8.refunds.refundsHeading")}</h2>
          {refunds.length === 0 ? (
            <p className="text-sm text-[#64748B]">{t("farmer.stage8.refunds.emptyRefunds")}</p>
          ) : (
            <div className="space-y-2.5">
              {refunds.map((r) => (
                <div key={r.id} className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3 text-sm">
                  <div className="flex items-center justify-between">
                    <span className="font-mono text-xs font-bold">{r.refundReference}</span>
                    <FinanceStatusBadge status={r.status} />
                  </div>
                  <p className="mt-1 font-semibold">{formatInr(r.refundAmount, r.currency)} — {r.orderNumber}</p>
                  <p className="text-xs text-[#64748B]">{r.reason} • {formatDateTime(r.createdAt)}</p>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
          <h2 className="flex items-center gap-2 text-base font-bold text-[#174B35]">
            <ShieldCheck className="h-4 w-4 text-[#168653]" />
            {t("farmer.stage8.refunds.disputesHeading")}
          </h2>
          {disputes.length === 0 ? (
            <p className="text-sm text-[#64748B]">{t("farmer.stage8.refunds.emptyDisputes")}</p>
          ) : (
            <div className="space-y-2.5">
              {disputes.map((d) => (
                <div key={d.id} className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3 text-sm">
                  <div className="flex items-center justify-between">
                    <span className="font-mono text-xs font-bold">{d.disputeReference}</span>
                    <FinanceStatusBadge status={d.status} />
                  </div>
                  <p className="mt-1 font-semibold">{d.subject} — {d.orderNumber}</p>
                  <p className="text-xs text-[#64748B]">{d.description}</p>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
