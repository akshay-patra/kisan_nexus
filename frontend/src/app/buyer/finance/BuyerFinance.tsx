"use client";

import { useCallback, useEffect, useState, type FormEvent } from "react";
import Link from "next/link";
import {
  AlertCircle,
  ArrowDownLeft,
  ArrowUpRight,
  FileText,
  RefreshCw,
  Wallet,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  createBuyerDispute,
  generateBuyerOrderInvoice,
  listBuyerDisputes,
  listBuyerInvoices,
  listBuyerPayments,
  listBuyerTransactions,
  listBuyerRefunds,
  requestBuyerRefund,
} from "@/lib/buyerFinanceApi";
import { fetchBuyerDashboardOverview } from "@/lib/buyerPortalApi";
import type {
  FinancialDisputeDto,
  InvoiceDto,
  PaymentDto,
  RefundDto,
  TransactionPageDto,
} from "@/lib/farmerStage8Api";
import {
  FinanceKpiCard,
  FinanceStatusBadge,
  formatDateTime,
  formatInr,
  GatewayStatusBanner,
} from "@/components/farmer/FinanceUi";

const PAGE_SIZE = 20;

export default function BuyerFinance() {
  const t = useTranslations();
  const [payments, setPayments] = useState<PaymentDto[]>([]);
  const [transactions, setTransactions] = useState<TransactionPageDto | null>(null);
  const [invoices, setInvoices] = useState<InvoiceDto[]>([]);
  const [refunds, setRefunds] = useState<RefundDto[]>([]);
  const [disputes, setDisputes] = useState<FinancialDisputeDto[]>([]);
  const [summary, setSummary] = useState<Awaited<ReturnType<typeof fetchBuyerDashboardOverview>>["financialSummary"] | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [activeRefund, setActiveRefund] = useState<PaymentDto | null>(null);
  const [refundIdempotencyKey, setRefundIdempotencyKey] = useState<string | null>(null);
  const [activeDispute, setActiveDispute] = useState<PaymentDto | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async (page = 0) => {
    setLoading(true);
    setError(null);
    try {
      const [nextPayments, nextTransactions, nextInvoices, nextRefunds, nextDisputes, dashboard] =
        await Promise.all([
          listBuyerPayments(),
          listBuyerTransactions(page, PAGE_SIZE),
          listBuyerInvoices(),
          listBuyerRefunds(),
          listBuyerDisputes(),
          fetchBuyerDashboardOverview("ALL"),
        ]);
      setPayments(nextPayments);
      setTransactions(nextTransactions);
      setInvoices(nextInvoices);
      setRefunds(nextRefunds);
      setDisputes(nextDisputes);
      setSummary(dashboard.financialSummary);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("buyer.portal.finance.loadError"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(() => {
      if (!cancelled) return load(0);
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  const onGenerateInvoice = async (orderId: number) => {
    setBusy(true);
    setActionError(null);
    try {
      await generateBuyerOrderInvoice(orderId);
      await load(transactions?.page ?? 0);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : t("buyer.portal.finance.actionError"));
    } finally {
      setBusy(false);
    }
  };

  const onRefundSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!activeRefund) return;
    const form = new FormData(event.currentTarget);
    const amount = Number(form.get("refundAmount"));
    const reason = String(form.get("reason") ?? "").trim();
    setBusy(true);
    setActionError(null);
    try {
      await requestBuyerRefund({
        paymentId: activeRefund.id,
        refundAmount: amount,
        reason,
        idempotencyKey: refundIdempotencyKey ?? crypto.randomUUID(),
      });
      setActiveRefund(null);
      setRefundIdempotencyKey(null);
      await load(transactions?.page ?? 0);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : t("buyer.portal.finance.actionError"));
    } finally {
      setBusy(false);
    }
  };

  const onDisputeSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!activeDispute) return;
    const form = new FormData(event.currentTarget);
    const subject = String(form.get("subject") ?? "").trim();
    const description = String(form.get("description") ?? "").trim();
    const rawAmount = String(form.get("disputedAmount") ?? "").trim();
    setBusy(true);
    setActionError(null);
    try {
      await createBuyerDispute({
        orderId: activeDispute.orderId,
        paymentId: activeDispute.id,
        subject,
        description,
        ...(rawAmount ? { disputedAmount: Number(rawAmount) } : {}),
      });
      setActiveDispute(null);
      await load(transactions?.page ?? 0);
    } catch (err) {
      setActionError(err instanceof Error ? err.message : t("buyer.portal.finance.actionError"));
    } finally {
      setBusy(false);
    }
  };

  const pendingPayments = payments.filter((payment) =>
    ["CREATED", "INITIATED", "PROCESSING"].includes(payment.status)
  );
  const grossPaid = summary?.amountPaid ?? 0;
  const refunded = summary?.amountRefunded ?? 0;
  const transactionCount = transactions?.totalElements ?? 0;

  return (
    <div className="space-y-7">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="text-xs font-bold uppercase tracking-[0.18em] text-[#168653]">
            {t("buyer.portal.finance.eyebrow")}
          </p>
          <h1 className="mt-1 text-2xl font-bold text-[#174B35]">
            {t("buyer.portal.finance.title")}
          </h1>
          <p className="mt-1 max-w-3xl text-sm text-[#64748B]">
            {t("buyer.portal.finance.subtitle")}
          </p>
        </div>
        <button
          type="button"
          onClick={() => void load(transactions?.page ?? 0)}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35] disabled:opacity-60"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          {t("buyer.portal.finance.refresh")}
        </button>
      </header>

      {error && (
        <div role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
          <button
            type="button"
            onClick={() => void load(transactions?.page ?? 0)}
            className="ml-3 font-semibold underline"
          >
            {t("buyer.portal.finance.retry")}
          </button>
        </div>
      )}
      {actionError && (
        <div role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {actionError}
        </div>
      )}
      {loading && !summary && !error && (
        <div className="rounded-2xl border border-[#E5EAE5] bg-white p-8 text-center text-sm text-[#64748B]">
          {t("common.actions.loading")}
        </div>
      )}

      <section id="payment-overview" className="scroll-mt-6 space-y-4">
        <h2 className="text-lg font-bold text-[#174B35]">{t("buyer.portal.finance.overview")}</h2>
        {summary && (
          <GatewayStatusBanner
            status={{
              configured: summary.paymentGatewayConfigured,
              provider: t("buyer.portal.finance.gatewayProvider"),
              message: summary.paymentGatewayMessage,
            }}
            title={t("buyer.portal.finance.gatewayStatus")}
          />
        )}
        <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <FinanceKpiCard label={t("buyer.portal.finance.orderValue")} value={formatInr(summary?.totalProcurementValue)} icon={<Wallet className="h-4 w-4" />} />
          <FinanceKpiCard label={t("buyer.portal.finance.grossPaid")} value={formatInr(grossPaid)} tone="green" icon={<ArrowUpRight className="h-4 w-4" />} />
          <FinanceKpiCard label={t("buyer.portal.finance.refunded")} value={formatInr(refunded)} tone="amber" icon={<ArrowDownLeft className="h-4 w-4" />} />
          <FinanceKpiCard label={t("buyer.portal.finance.recordedBalance")} value={formatInr(summary?.pendingPaymentAmount)} icon={<AlertCircle className="h-4 w-4" />} />
        </div>
        <p className="rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900">
          {t("buyer.portal.finance.balanceNote")}
        </p>
      </section>

      <section id="pending-payments" className="scroll-mt-6 space-y-3">
        <h2 className="text-lg font-bold text-[#174B35]">{t("buyer.portal.finance.pendingTitle")}</h2>
        {pendingPayments.length === 0 ? (
          <p className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-6 text-sm text-[#64748B]">
            {t("buyer.portal.finance.pendingEmpty")}
          </p>
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white">
            <table className="w-full min-w-[640px] text-left text-sm">
              <thead className="border-b border-[#E5EAE5] text-xs text-[#64748B]">
                <tr>
                  <th className="p-3">{t("buyer.portal.finance.order")}</th>
                  <th className="p-3">{t("buyer.portal.finance.supplier")}</th>
                  <th className="p-3">{t("buyer.portal.finance.amount")}</th>
                  <th className="p-3">{t("buyer.portal.finance.status")}</th>
                  <th className="p-3">{t("buyer.portal.finance.updated")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#F0F4F0]">
                {pendingPayments.map((payment) => (
                  <tr key={payment.id}>
                    <td className="p-3">
                      <Link href={`/buyer/orders/${payment.orderId}`} className="font-semibold text-[#168653] hover:underline">
                        {payment.orderNumber}
                      </Link>
                    </td>
                    <td className="p-3">{payment.farmerName}</td>
                    <td className="p-3 font-semibold">{formatInr(payment.paymentAmount, payment.currency)}</td>
                    <td className="p-3"><FinanceStatusBadge status={payment.status} /></td>
                    <td className="p-3 text-xs text-[#64748B]">{formatDateTime(payment.initiatedAt ?? payment.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        <p className="text-xs text-[#64748B]">{t("buyer.portal.finance.noCheckout")}</p>
      </section>

      <section id="transactions" className="scroll-mt-6 space-y-3">
        <div className="flex flex-wrap items-end justify-between gap-2">
          <div>
            <h2 className="text-lg font-bold text-[#174B35]">{t("buyer.portal.finance.transactionsTitle")}</h2>
            <p className="text-xs text-[#64748B]">{t("buyer.portal.finance.transactionCount", { count: transactionCount })}</p>
          </div>
        </div>
        {!transactions?.items.length ? (
          <p className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-6 text-sm text-[#64748B]">
            {t("buyer.portal.finance.transactionsEmpty")}
          </p>
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white">
            <table className="w-full min-w-[760px] text-left text-sm">
              <thead className="border-b border-[#E5EAE5] text-xs text-[#64748B]">
                <tr>
                  <th className="p-3">{t("buyer.portal.finance.reference")}</th>
                  <th className="p-3">{t("buyer.portal.finance.order")}</th>
                  <th className="p-3">{t("buyer.portal.finance.supplier")}</th>
                  <th className="p-3">{t("buyer.portal.finance.category")}</th>
                  <th className="p-3">{t("buyer.portal.finance.amount")}</th>
                  <th className="p-3">{t("buyer.portal.finance.status")}</th>
                  <th className="p-3">{t("buyer.portal.finance.date")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#F0F4F0]">
                {transactions.items.map((tx) => (
                  <tr key={tx.id}>
                    <td className="p-3 font-mono text-xs">{tx.transactionReference}</td>
                    <td className="p-3">{tx.orderNumber ?? "—"}</td>
                    <td className="p-3">{tx.counterpartyName}</td>
                    <td className="p-3">{tx.category.replaceAll("_", " ")}</td>
                    <td className="p-3 font-semibold">{formatInr(tx.amount, tx.currency)}</td>
                    <td className="p-3"><FinanceStatusBadge status={tx.status} /></td>
                    <td className="p-3 text-xs text-[#64748B]">{formatDateTime(tx.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
            <div className="flex items-center justify-between border-t border-[#E5EAE5] p-3 text-sm">
              <span className="text-[#64748B]">
                {t("buyer.portal.finance.pageOf", {
                  page: (transactions.page ?? 0) + 1,
                  total: Math.max(1, transactions.totalPages),
                })}
              </span>
              <div className="flex gap-2">
                <button
                  type="button"
                  disabled={loading || transactions.page <= 0}
                  onClick={() => void load(transactions.page - 1)}
                  className="rounded-lg border border-[#DCE5DD] px-3 py-1.5 disabled:opacity-50"
                >
                  {t("buyer.portal.finance.previous")}
                </button>
                <button
                  type="button"
                  disabled={loading || transactions.page + 1 >= transactions.totalPages}
                  onClick={() => void load(transactions.page + 1)}
                  className="rounded-lg border border-[#DCE5DD] px-3 py-1.5 disabled:opacity-50"
                >
                  {t("buyer.portal.finance.next")}
                </button>
              </div>
            </div>
          </div>
        )}
      </section>

      <section id="invoices-receipts" className="scroll-mt-6 space-y-3">
        <h2 className="text-lg font-bold text-[#174B35]">{t("buyer.portal.finance.documentsTitle")}</h2>
        <p className="text-sm text-[#64748B]">{t("buyer.portal.finance.documentsNote")}</p>
        {payments.length > 0 && (
          <div className="flex flex-wrap gap-2">
            {Array.from(new Map(payments.map((payment) => [payment.orderId, payment] as const)).values()).map((payment) => (
              <button
                key={payment.id}
                type="button"
                disabled={busy}
                onClick={() => void onGenerateInvoice(payment.orderId)}
                className="inline-flex items-center gap-2 rounded-xl border border-[#CBE0D2] bg-white px-3 py-2 text-sm font-semibold text-[#174B35] hover:bg-[#F4FAF6] disabled:opacity-50"
              >
                <FileText className="h-4 w-4" />
                {t("buyer.portal.finance.createDocument", { order: payment.orderNumber })}
              </button>
            ))}
          </div>
        )}
        {invoices.length === 0 ? (
          <p className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-6 text-sm text-[#64748B]">
            {t("buyer.portal.finance.documentsEmpty")}
          </p>
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white">
            <table className="w-full min-w-[720px] text-left text-sm">
              <thead className="border-b border-[#E5EAE5] text-xs text-[#64748B]">
                <tr>
                  <th className="p-3">{t("buyer.portal.finance.documentNumber")}</th>
                  <th className="p-3">{t("buyer.portal.finance.order")}</th>
                  <th className="p-3">{t("buyer.portal.finance.supplier")}</th>
                  <th className="p-3">{t("buyer.portal.finance.documentType")}</th>
                  <th className="p-3">{t("buyer.portal.finance.amount")}</th>
                  <th className="p-3">{t("buyer.portal.finance.date")}</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[#F0F4F0]">
                {invoices.map((invoice) => (
                  <tr key={invoice.id}>
                    <td className="p-3 font-mono text-xs">{invoice.invoiceNumber}</td>
                    <td className="p-3">{invoice.orderNumber}</td>
                    <td className="p-3">{invoice.sellerName}</td>
                    <td className="p-3">{invoice.documentType.replaceAll("_", " ")}</td>
                    <td className="p-3 font-semibold">{formatInr(invoice.totalAmount, invoice.currency)}</td>
                    <td className="p-3 text-xs text-[#64748B]">{formatDateTime(invoice.issuedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section id="refunds-disputes" className="scroll-mt-6 space-y-4">
        <h2 className="text-lg font-bold text-[#174B35]">{t("buyer.portal.finance.refundsTitle")}</h2>
        <div className="flex flex-wrap gap-2">
          {payments.map((payment) => (
            <div key={payment.id} className="flex flex-wrap items-center gap-2 rounded-xl border border-[#E5EAE5] bg-white p-3">
              <span className="text-sm font-semibold">{payment.orderNumber}</span>
              {(payment.status === "SUCCESSFUL" || payment.status === "PARTIALLY_REFUNDED")
                && payment.paymentAmount > payment.refundedAmount && (
                  <button
                    type="button"
                    onClick={() => {
                      setActiveRefund(payment);
                      setRefundIdempotencyKey(crypto.randomUUID());
                      setActiveDispute(null);
                      setActionError(null);
                    }}
                    className="rounded-lg border border-[#CBE0D2] px-3 py-1.5 text-xs font-semibold text-[#174B35]"
                  >
                    {t("buyer.portal.finance.requestRefund")}
                  </button>
                )}
              <button
                type="button"
                onClick={() => { setActiveDispute(payment); setActiveRefund(null); setActionError(null); }}
                className="rounded-lg border border-[#CBE0D2] px-3 py-1.5 text-xs font-semibold text-[#174B35]"
              >
                {t("buyer.portal.finance.openDispute")}
              </button>
            </div>
          ))}
        </div>
        {activeRefund && (
          <form onSubmit={onRefundSubmit} className="grid gap-3 rounded-2xl border border-[#DCE5DD] bg-white p-4 sm:grid-cols-2">
            <h3 className="font-semibold text-[#174B35] sm:col-span-2">{t("buyer.portal.finance.refundFormTitle", { order: activeRefund.orderNumber })}</h3>
            <label className="grid gap-1 text-sm">
              {t("buyer.portal.finance.refundAmount")}
              <input name="refundAmount" type="number" min="0.01" max={activeRefund.paymentAmount - activeRefund.refundedAmount} step="0.01" required className="rounded-lg border border-[#DCE5DD] px-3 py-2" />
            </label>
            <label className="grid gap-1 text-sm sm:col-span-2">
              {t("buyer.portal.finance.reason")}
              <textarea name="reason" maxLength={500} required rows={3} className="rounded-lg border border-[#DCE5DD] px-3 py-2" />
            </label>
            <div className="flex gap-2 sm:col-span-2">
              <button type="submit" disabled={busy} className="rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{t("buyer.portal.finance.submitRequest")}</button>
              <button type="button" onClick={() => { setActiveRefund(null); setRefundIdempotencyKey(null); }} className="rounded-xl border border-[#DCE5DD] px-4 py-2 text-sm">{t("buyer.portal.finance.cancel")}</button>
            </div>
          </form>
        )}
        {activeDispute && (
          <form onSubmit={onDisputeSubmit} className="grid gap-3 rounded-2xl border border-[#DCE5DD] bg-white p-4 sm:grid-cols-2">
            <h3 className="font-semibold text-[#174B35] sm:col-span-2">{t("buyer.portal.finance.disputeFormTitle", { order: activeDispute.orderNumber })}</h3>
            <label className="grid gap-1 text-sm sm:col-span-2">
              {t("buyer.portal.finance.subject")}
              <input name="subject" maxLength={200} required className="rounded-lg border border-[#DCE5DD] px-3 py-2" />
            </label>
            <label className="grid gap-1 text-sm sm:col-span-2">
              {t("buyer.portal.finance.description")}
              <textarea name="description" maxLength={1500} required rows={3} className="rounded-lg border border-[#DCE5DD] px-3 py-2" />
            </label>
            <label className="grid gap-1 text-sm">
              {t("buyer.portal.finance.disputedAmount")}
              <input name="disputedAmount" type="number" min="0.01" step="0.01" className="rounded-lg border border-[#DCE5DD] px-3 py-2" />
            </label>
            <div className="flex items-end gap-2">
              <button type="submit" disabled={busy} className="rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white disabled:opacity-50">{t("buyer.portal.finance.submitDispute")}</button>
              <button type="button" onClick={() => setActiveDispute(null)} className="rounded-xl border border-[#DCE5DD] px-4 py-2 text-sm">{t("buyer.portal.finance.cancel")}</button>
            </div>
          </form>
        )}
        {refunds.length === 0 && disputes.length === 0 ? (
          <p className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-6 text-sm text-[#64748B]">
            {t("buyer.portal.finance.refundsEmpty")}
          </p>
        ) : (
          <div className="grid gap-4 xl:grid-cols-2">
            <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white">
              <h3 className="p-4 font-semibold text-[#174B35]">{t("buyer.portal.finance.refundRequests")}</h3>
              {refunds.length === 0 ? <p className="px-4 pb-4 text-sm text-[#64748B]">{t("buyer.portal.finance.noRefunds")}</p> : (
                <table className="w-full min-w-[560px] text-left text-sm">
                  <thead className="border-y border-[#E5EAE5] text-xs text-[#64748B]">
                    <tr><th className="p-3">{t("buyer.portal.finance.reference")}</th><th className="p-3">{t("buyer.portal.finance.order")}</th><th className="p-3">{t("buyer.portal.finance.amount")}</th><th className="p-3">{t("buyer.portal.finance.status")}</th></tr>
                  </thead>
                  <tbody className="divide-y divide-[#F0F4F0]">
                    {refunds.map((refund) => <tr key={refund.id}><td className="p-3 font-mono text-xs">{refund.refundReference}</td><td className="p-3">{refund.orderNumber}</td><td className="p-3">{formatInr(refund.refundAmount, refund.currency)}</td><td className="p-3"><FinanceStatusBadge status={refund.status} /></td></tr>)}
                  </tbody>
                </table>
              )}
            </div>
            <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white">
              <h3 className="p-4 font-semibold text-[#174B35]">{t("buyer.portal.finance.disputes")}</h3>
              {disputes.length === 0 ? <p className="px-4 pb-4 text-sm text-[#64748B]">{t("buyer.portal.finance.noDisputes")}</p> : (
                <table className="w-full min-w-[600px] text-left text-sm">
                  <thead className="border-y border-[#E5EAE5] text-xs text-[#64748B]">
                    <tr><th className="p-3">{t("buyer.portal.finance.reference")}</th><th className="p-3">{t("buyer.portal.finance.order")}</th><th className="p-3">{t("buyer.portal.finance.subject")}</th><th className="p-3">{t("buyer.portal.finance.status")}</th></tr>
                  </thead>
                  <tbody className="divide-y divide-[#F0F4F0]">
                    {disputes.map((dispute) => <tr key={dispute.id}><td className="p-3 font-mono text-xs">{dispute.disputeReference}</td><td className="p-3">{dispute.orderNumber}</td><td className="p-3">{dispute.subject}</td><td className="p-3"><FinanceStatusBadge status={dispute.status} /></td></tr>)}
                  </tbody>
                </table>
              )}
            </div>
          </div>
        )}
      </section>

      <section id="financial-reports" className="scroll-mt-6 space-y-3">
        <h2 className="text-lg font-bold text-[#174B35]">{t("buyer.portal.finance.reportsTitle")}</h2>
        {!summary?.monthlySpendSeries.length ? (
          <p className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-6 text-sm text-[#64748B]">{t("buyer.portal.finance.reportsEmpty")}</p>
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white">
            <table className="w-full min-w-[480px] text-left text-sm">
              <thead className="border-b border-[#E5EAE5] text-xs text-[#64748B]">
                <tr><th className="p-3">{t("buyer.portal.finance.period")}</th><th className="p-3">{t("buyer.portal.finance.orders")}</th><th className="p-3">{t("buyer.portal.finance.orderValue")}</th><th className="p-3">{t("buyer.portal.finance.grossPaid")}</th></tr>
              </thead>
              <tbody className="divide-y divide-[#F0F4F0]">
                {summary.monthlySpendSeries.map((point) => <tr key={point.periodKey}><td className="p-3">{point.periodLabel}</td><td className="p-3">{point.ordersCount}</td><td className="p-3">{formatInr(point.confirmedOrderValue, summary.currency)}</td><td className="p-3">{formatInr(point.paidAmount, summary.currency)}</td></tr>)}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  );
}
