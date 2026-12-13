"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { AlertTriangle, Download, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  downloadFarmerOrderIssueEvidence,
  getFarmerOrdersDashboard,
  listFarmerOrderIssues,
  reportOrderIssue,
  updateOrderIssue,
  type OrderDetailDto,
  type OrderIssueCategory,
  type OrderIssueDto,
} from "@/lib/farmerStage7Api";
import {
  IssueStatusBadge,
  formatDateTime,
  getIssueCategoryLabel,
} from "@/components/farmer/OrdersFulfilmentUi";

export default function DeliveryIssuesModule() {
  const t = useTranslations();
  const [issues, setIssues] = useState<OrderIssueDto[]>([]);
  const [orders, setOrders] = useState<OrderDetailDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [orderId, setOrderId] = useState<number | "">("");
  const [category, setCategory] = useState<OrderIssueCategory>("PICKUP_DELAY");
  const [description, setDescription] = useState("");
  const [evidenceFile, setEvidenceFile] = useState<File | null>(null);

  const [resolvingId, setResolvingId] = useState<number | null>(null);
  const [resolutionText, setResolutionText] = useState("");

  const issueCategoryOptions: OrderIssueCategory[] = [
    "PICKUP_DELAY",
    "DELIVERY_DELAY",
    "MISSING_QUANTITY",
    "QUALITY_MISMATCH",
    "DAMAGED_PRODUCE",
    "INCORRECT_PRODUCT",
    "CANCELLATION_REQUEST",
    "OTHER",
  ];

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [issueList, orderResp] = await Promise.all([
        listFarmerOrderIssues(),
        getFarmerOrdersDashboard(),
      ]);
      setIssues(issueList);
      setOrders(orderResp.orders ?? []);
      if (orderResp.orders.length > 0) {
        setOrderId((prev) => (prev === "" ? orderResp.orders[0].orderId : prev));
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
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

  async function handleReport(e: React.FormEvent) {
    e.preventDefault();
    if (!orderId) return;
    setSubmitting(true);
    setError(null);
    try {
      const created = await reportOrderIssue(
        Number(orderId),
        { category, description: description.trim() },
        evidenceFile
      );
      setIssues((prev) => [created, ...prev]);
      setDescription("");
      setEvidenceFile(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleProposeResolution(issueId: number) {
    if (!resolutionText.trim()) return;
    setSubmitting(true);
    setError(null);
    try {
      const updated = await updateOrderIssue(issueId, {
        status: "RESOLUTION_PROPOSED",
        resolutionRemarks: resolutionText.trim(),
      });
      setIssues((prev) => prev.map((i) => (i.id === updated.id ? updated : i)));
      setResolvingId(null);
      setResolutionText("");
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    } finally {
      setSubmitting(false);
    }
  }

  async function handleDownloadEvidence(issueId: number) {
    setError(null);
    try {
      await downloadFarmerOrderIssueEvidence(issueId);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage7.common.errorFallback"));
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#103D30]">
            {t("farmer.stage7.logistics.issuesTitle")}
          </h1>
          <p className="mt-1 text-sm text-[#5D7067]">
            {t("farmer.stage7.logistics.issuesSubtitle")}
          </p>
        </div>
        <button
          type="button"
          onClick={() => void load()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#087C53] px-4 py-2 text-sm font-semibold text-white hover:bg-[#103D30] disabled:opacity-60"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          {t("farmer.stage7.common.refresh")}
        </button>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <form
          onSubmit={(e) => void handleReport(e)}
          className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-4 lg:col-span-1 h-fit"
        >
          <h2 className="flex items-center gap-2 text-base font-bold text-[#103D30]">
            <AlertTriangle className="h-4 w-4 text-amber-600" />
            {t("farmer.stage7.logistics.reportIssueTitle")}
          </h2>

          <label className="block text-xs font-semibold text-[#5D7067]">
            {t("farmer.stage7.logistics.selectOrder")}
            <select
              required
              value={orderId}
              onChange={(e) => setOrderId(Number(e.target.value))}
              className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
            >
              {orders.map((o) => (
                <option key={o.orderId} value={o.orderId}>
                  {o.orderNumber} — {o.buyerDisplayName}
                </option>
              ))}
            </select>
          </label>

          <label className="block text-xs font-semibold text-[#5D7067]">
            {t("farmer.stage7.logistics.issueCategoryLabel")}
            <select
              value={category}
              onChange={(e) => setCategory(e.target.value as OrderIssueCategory)}
              className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
            >
              {issueCategoryOptions.map((cat) => (
                <option key={cat} value={cat}>
                  {t(`farmer.stage7.issueCategory.${cat}`)}
                </option>
              ))}
            </select>
          </label>

          <label className="block text-xs font-semibold text-[#5D7067]">
            {t("farmer.stage7.logistics.issueDescLabel")}
            <textarea
              rows={3}
              required
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-2 text-sm text-[#17251F] focus:border-[#087C53] focus:outline-none"
            />
          </label>

          <label className="block text-xs font-semibold text-[#5D7067]">
            {t("farmer.stage7.logistics.evidenceUpload")}
            <input
              type="file"
              accept="image/*,.pdf"
              onChange={(e) => setEvidenceFile(e.target.files?.[0] ?? null)}
              className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-1.5 text-xs text-[#17251F]"
            />
          </label>

          <button
            type="submit"
            disabled={submitting || !orderId}
            className="w-full rounded-xl bg-[#103D30] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#087C53] disabled:opacity-60"
          >
            {submitting
              ? t("farmer.stage7.common.submitting")
              : t("farmer.stage7.logistics.submitIssue")}
          </button>
        </form>

        <div className="space-y-4 lg:col-span-2">
          {loading && issues.length === 0 ? (
            <div className="rounded-2xl border border-[#E3EFE7] bg-white p-8 text-center text-sm text-[#5D7067]">
              {t("farmer.stage7.common.loading")}
            </div>
          ) : issues.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
              <AlertTriangle className="mx-auto h-10 w-10 text-[#087C53]/60" />
              <p className="mt-3 text-sm font-medium text-[#17251F]">
                {t("farmer.stage7.logistics.emptyIssues")}
              </p>
            </div>
          ) : (
            issues.map((issue) => (
              <div
                key={issue.id}
                className="rounded-2xl border border-[#E3EFE7] bg-white p-5 space-y-3"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Link
                      href={`/farmer/orders/${issue.orderId}`}
                      className="font-mono text-xs font-bold text-[#087C53] hover:underline"
                    >
                      {issue.orderNumber}
                    </Link>
                    <IssueStatusBadge status={issue.status} t={t} />
                  </div>
                  <span className="text-xs text-[#5D7067]">
                    {formatDateTime(issue.createdAt)}
                  </span>
                </div>

                <h3 className="text-base font-bold text-[#17251F]">
                  {getIssueCategoryLabel(t, issue.category)}
                </h3>
                <p className="text-sm text-[#17251F]">{issue.description}</p>
                {issue.hasEvidence && (
                  <div>
                    <button
                      type="button"
                      onClick={() => void handleDownloadEvidence(issue.id)}
                      className="inline-flex items-center gap-1.5 rounded-xl border border-[#D4E6DA] bg-[#F4FBF7] px-3 py-1.5 text-xs font-semibold text-[#087C53] hover:bg-[#DFF8EA]"
                    >
                      <Download className="h-3.5 w-3.5" />
                      {t("farmer.stage7.logistics.evidenceUpload")}
                    </button>
                  </div>
                )}
                {issue.resolutionRemarks && (
                  <p className="rounded-xl bg-[#F4FBF7] p-3 text-xs text-[#103D30]">
                    {issue.resolutionRemarks}
                  </p>
                )}

                {issue.status !== "RESOLVED" && issue.status !== "CLOSED" && (
                  <div className="pt-2">
                    {resolvingId === issue.id ? (
                      <div className="flex flex-wrap gap-2">
                        <input
                          type="text"
                          value={resolutionText}
                          onChange={(e) => setResolutionText(e.target.value)}
                          placeholder={t("farmer.stage7.logistics.resolutionRemarks")}
                          className="min-w-50 flex-1 rounded-xl border border-[#D4E6DA] bg-[#F9FCFA] px-3 py-1.5 text-sm text-[#17251F]"
                        />
                        <button
                          type="button"
                          disabled={submitting}
                          onClick={() => void handleProposeResolution(issue.id)}
                          className="rounded-xl bg-[#087C53] px-3.5 py-1.5 text-xs font-semibold text-white"
                        >
                          {t("farmer.stage7.common.submit")}
                        </button>
                      </div>
                    ) : (
                      <button
                        type="button"
                        onClick={() => {
                          setResolvingId(issue.id);
                          setResolutionText("");
                        }}
                        className="rounded-xl border border-[#D4E6DA] px-3 py-1.5 text-xs font-semibold text-[#103D30] hover:bg-[#F4F8F5]"
                      >
                        {t("farmer.stage7.logistics.proposeResolution")}
                      </button>
                    )}
                  </div>
                )}
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
