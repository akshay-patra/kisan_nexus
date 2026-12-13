"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import {
  AlertTriangle,
  CheckCircle2,
  Download,
  FileCheck2,
  History,
  RefreshCw,
  ShieldCheck,
  Trash2,
  Upload,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { formatShortDate } from "@/lib/farmerPortalApi";
import {
  deleteBuyerDocument,
  downloadBuyerProtectedFile,
  fetchBuyerVerification,
  replaceBuyerDocument,
  uploadBuyerDocument,
  type BuyerVerificationOverviewDto,
} from "@/lib/buyerStage4Api";
import {
  BuyerButton,
  BuyerDataTable,
  BuyerEmptyState,
  BuyerErrorState,
  BuyerKpiCard,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";

const DOC_TYPES = [
  "PAN",
  "GST_CERT",
  "INCORPORATION_CERT",
  "UDYAM_REGISTRATION",
  "FSSAI_LICENSE",
  "FPO_REGISTRATION_CERT",
  "OTHER",
];

export default function BuyerVerificationPage() {
  const { locale, formatDate } = useI18n();
  const tVer = useTranslations("buyer.profile.verification");
  const tDocs = useTranslations("buyer.profile.documents");
  const tCommon = useTranslations("common");

  const [overview, setOverview] = useState<BuyerVerificationOverviewDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [docType, setDocType] = useState("GST_CERT");
  const [docName, setDocName] = useState("");
  const [expiryDate, setExpiryDate] = useState("");
  const [file, setFile] = useState<File | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchBuyerVerification();
      setOverview(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load verification overview");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const data = await fetchBuyerVerification();
        if (!active) return;
        setOverview(data);
        setError(null);
      } catch (err) {
        if (!active) return;
        setError(err instanceof Error ? err.message : "Unable to load verification overview");
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, []);

  async function handleUpload(e: FormEvent) {
    e.preventDefault();
    if (!file) {
      setError("Please select a PDF, JPG, PNG, or WEBP document.");
      return;
    }
    if (file.size > 5 * 1024 * 1024) {
      setError("File exceeds 5MB storage policy limit.");
      return;
    }
    setUploading(true);
    setError(null);
    setNotice(null);
    try {
      await uploadBuyerDocument({
        documentType: docType,
        documentName: docName.trim() || undefined,
        expiryDate: expiryDate || undefined,
        file,
      });
      setDocName("");
      setExpiryDate("");
      setFile(null);
      setNotice(tDocs("uploadSuccess"));
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : tDocs("uploadError"));
    } finally {
      setUploading(false);
    }
  }

  async function handleReplace(docId: number, replacementFile: File | null) {
    if (!replacementFile) return;
    if (replacementFile.size > 5 * 1024 * 1024) {
      setError("Replacement file exceeds 5MB limit.");
      return;
    }
    setUploading(true);
    setError(null);
    setNotice(null);
    try {
      await replaceBuyerDocument(docId, { file: replacementFile });
      setNotice(tDocs("replaceSuccess"));
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Replace failed");
    } finally {
      setUploading(false);
    }
  }

  async function handleDelete(docId: number) {
    setError(null);
    setNotice(null);
    try {
      await deleteBuyerDocument(docId);
      setNotice(tDocs("deleteSuccess"));
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : tDocs("deleteError"));
    }
  }

  return (
    <div className="mx-auto max-w-6xl space-y-6 p-4 sm:p-6 lg:p-8">
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold text-[#174B35]">{tVer("title")}</h1>
            <p className="mt-1 text-sm text-[#64748B]">{tVer("subtitle")}</p>
          </div>
          <button
            type="button"
            onClick={() => void load()}
            disabled={loading}
            className="inline-flex items-center gap-2 rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2 text-xs font-semibold text-[#174B35]"
          >
            <RefreshCw className={`h-3.5 w-3.5 ${loading ? "animate-spin" : ""}`} />
            {tCommon("actions.reload")}
          </button>
        </div>

        <div className="rounded-xl border border-[#E5EAE5] bg-[#EAF7EF]/60 px-4 py-3 text-xs text-[#174B35]">
          {tVer("adminNote")}
        </div>

        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <BuyerKpiCard
            label={tVer("overallStatus")}
            value={overview?.overallUiStatus.replaceAll("_", " ") ?? "—"}
            icon={ShieldCheck}
            loading={loading}
          />
          <BuyerKpiCard
            label={tVer("documentsTitle")}
            value={overview?.uploadedDocumentsCount ?? 0}
            icon={FileCheck2}
            loading={loading}
          />
          <BuyerKpiCard
            label={tVer("verified")}
            value={overview?.verifiedDocumentsCount ?? 0}
            icon={CheckCircle2}
            loading={loading}
          />
          <BuyerKpiCard
            label={tVer("rejected")}
            value={overview?.rejectedOrResubmitCount ?? 0}
            icon={AlertTriangle}
            loading={loading}
          />
        </div>
      </section>

      {error && <BuyerErrorState message={error} />}
      {notice && (
        <div className="rounded-2xl border border-[#168653]/30 bg-[#EAF7EF] px-4 py-3 text-sm font-semibold text-[#174B35]">
          {notice}
        </div>
      )}

      {/* Checklist + Upload Form */}
      <div className="grid grid-cols-1 gap-6 lg:grid-cols-12">
        <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4 lg:col-span-6">
          <BuyerSectionHeader title={tVer("checklistTitle")} />
          <div className="space-y-2.5">
            {(overview?.checklist ?? []).map((item) => (
              <div
                key={item.documentType}
                className="flex items-center justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-3"
              >
                <div className="min-w-0">
                  <p className="text-xs font-bold text-[#174B35]">
                    {item.documentType.replaceAll("_", " ")}
                  </p>
                  <p className="text-[11px] text-[#64748B]">
                    {item.recommended ? tVer("recommended") : tVer("optional")}
                  </p>
                  {item.rejectionReason && (
                    <p className="mt-1 text-[11px] font-medium text-rose-700">
                      {tVer("rejectionReason")}: {item.rejectionReason}
                    </p>
                  )}
                </div>
                <BuyerStatusBadge status={item.uiStatus} />
              </div>
            ))}
          </div>
        </section>

        <form
          onSubmit={handleUpload}
          className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4 lg:col-span-6"
        >
          <BuyerSectionHeader title={tVer("uploadDocument")} subtitle={tDocs("subtitle")} />
          <label className="block space-y-1 text-xs font-semibold text-[#1E2933]">
            <span>{tVer("documentType")}</span>
            <select
              value={docType}
              onChange={(e) => setDocType(e.target.value)}
              className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3 py-2 text-sm"
            >
              {DOC_TYPES.map((dt) => (
                <option key={dt} value={dt}>
                  {dt.replaceAll("_", " ")}
                </option>
              ))}
            </select>
          </label>
          <label className="block space-y-1 text-xs font-semibold text-[#1E2933]">
            <span>{tVer("documentName")}</span>
            <input
              value={docName}
              onChange={(e) => setDocName(e.target.value)}
              placeholder="e.g. Maharashtra GST Certificate"
              className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3 py-2 text-sm"
            />
          </label>
          <label className="block space-y-1 text-xs font-semibold text-[#1E2933]">
            <span>{tVer("expiryDate")}</span>
            <input
              type="date"
              value={expiryDate}
              onChange={(e) => setExpiryDate(e.target.value)}
              className="w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] px-3 py-2 text-sm"
            />
          </label>
          <label className="block space-y-1 text-xs font-semibold text-[#1E2933]">
            <span>{tDocs("dragDrop")} (PDF, JPG, PNG, WEBP · max 5MB)</span>
            <input
              type="file"
              required
              accept="application/pdf,image/jpeg,image/png,image/webp"
              onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              className="block w-full text-xs text-[#64748B]"
            />
          </label>
          <BuyerButton type="submit" variant="primary" disabled={uploading}>
            <Upload className="h-4 w-4" />
            {uploading ? tDocs("uploading") : tVer("uploadDocument")}
          </BuyerButton>
        </form>
      </div>

      {/* Uploaded Documents Table */}
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4">
        <BuyerSectionHeader title={tVer("documentsTitle")} />
        <BuyerDataTable
          loading={loading}
          rows={overview?.documents ?? []}
          rowKey={(d) => d.id}
          emptyState={
            <BuyerEmptyState
              icon={FileCheck2}
              title={tDocs("noDocuments")}
              description={tVer("checklistEmpty")}
            />
          }
          columns={[
            {
              key: "name",
              header: tVer("documentName"),
              render: (d) => (
                <div>
                  <p className="font-semibold text-[#174B35]">{d.documentName}</p>
                  <p className="text-[11px] text-[#64748B]">
                    {d.documentType} · {d.originalFileName || "file"}
                  </p>
                  {d.rejectionReason && (
                    <p className="mt-1 text-[11px] font-medium text-rose-700">
                      {d.rejectionReason}
                    </p>
                  )}
                </div>
              ),
            },
            {
              key: "dates",
              header: tVer("uploadDate"),
              render: (d) => (
                <div className="text-xs">
                  <p>{formatShortDate(d.uploadedAt, locale)}</p>
                  {d.expiryDate && (
                    <p className={d.expired ? "text-rose-600 font-semibold" : "text-[#64748B]"}>
                      Exp: {formatDate(d.expiryDate)}
                    </p>
                  )}
                </div>
              ),
            },
            {
              key: "status",
              header: tVer("status"),
              render: (d) => <BuyerStatusBadge status={d.reviewStatus} />,
            },
            {
              key: "actions",
              header: "",
              align: "right",
              render: (d) => (
                <div className="inline-flex items-center gap-2">
                  <button
                    type="button"
                    onClick={() =>
                      void downloadBuyerProtectedFile(
                        `/api/buyer/stage4/documents/${d.id}/file`,
                        d.originalFileName || `doc-${d.id}`
                      )
                    }
                    className="inline-flex items-center gap-1 rounded-lg border border-[#E5EAE5] px-2.5 py-1 text-xs font-semibold text-[#174B35]"
                  >
                    <Download className="h-3.5 w-3.5" />
                    {tVer("downloadDocument")}
                  </button>
                  <label className="inline-flex cursor-pointer items-center gap-1 rounded-lg border border-[#E5EAE5] px-2.5 py-1 text-xs font-semibold text-[#174B35]">
                    {tVer("replaceDocument")}
                    <input
                      type="file"
                      accept="application/pdf,image/jpeg,image/png,image/webp"
                      className="hidden"
                      onChange={(e) => void handleReplace(d.id, e.target.files?.[0] ?? null)}
                    />
                  </label>
                  {d.reviewStatus !== "VERIFIED" && (
                    <button
                      type="button"
                      onClick={() => void handleDelete(d.id)}
                      className="inline-flex items-center gap-1 rounded-lg border border-rose-200 px-2 py-1 text-xs font-semibold text-rose-700"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
              ),
            },
          ]}
        />
      </section>

      {/* Audit History */}
      {(overview?.history.length ?? 0) > 0 && (
        <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-3">
          <BuyerSectionHeader title={tVer("historyTitle")} />
          <div className="space-y-2">
            {overview?.history.map((h) => (
              <div
                key={h.auditId}
                className="flex items-center justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/75 p-3 text-xs"
              >
                <div className="flex items-center gap-2.5">
                  <History className="h-4 w-4 text-[#168653]" />
                  <div>
                    <p className="font-semibold text-[#174B35]">{h.action.replaceAll("_", " ")}</p>
                    <p className="text-[#64748B]">{h.actorName}</p>
                  </div>
                </div>
                <span className="text-[#64748B]">{formatShortDate(h.occurredAt, locale)}</span>
              </div>
            ))}
          </div>
        </section>
      )}
    </div>
  );
}
