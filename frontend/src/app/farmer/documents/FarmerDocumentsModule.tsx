"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import {
  CheckCircle2,
  Eye,
  FileText,
  Info,
  RefreshCw,
  ShieldCheck,
  Trash2,
  Upload,
  X,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerConfirmDialog,
  FarmerEmptyState,
  FarmerErrorState,
  FarmerFeedbackBanner,
  FarmerInfoCard,
  FarmerInput,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerSearchField,
  FarmerSelect,
  FarmerStatusBadge,
  FarmerTabs,
} from "@/components/farmer/FarmerUi";
import { formatShortDate } from "@/lib/farmerPortalApi";
import {
  deleteFarmerDocument,
  fetchFarmerDocumentBlob,
  fetchFarmerDocuments,
  fetchFarmerFarms,
  replaceFarmerDocument,
  Stage4ApiError,
  uploadFarmerDocument,
  type FarmerDocumentItem,
  type FarmerDocumentListResponse,
  type FarmerFarmItem,
} from "@/lib/farmerStage4Api";

type DocumentTab = "myDocuments" | "upload" | "verification";

function docTone(status: string): "success" | "warning" | "info" | "danger" | "neutral" {
  switch (status) {
    case "VERIFIED":
      return "success";
    case "UNDER_REVIEW":
    case "SUBMITTED":
      return "info";
    case "PENDING":
      return "warning";
    case "REJECTED":
    case "RESUBMISSION_REQUIRED":
    case "EXPIRED":
      return "danger";
    default:
      return "neutral";
  }
}

export default function FarmerDocumentsModule() {
  const { locale } = useI18n();
  const t = useTranslations("farmer.stage4.documents");
  const tCommon = useTranslations("farmer.stage4.common");
  const tNav = useTranslations("farmer.portal");

  const [tab, setTab] = useState<DocumentTab>("myDocuments");
  const [data, setData] = useState<FarmerDocumentListResponse | null>(null);
  const [farms, setFarms] = useState<FarmerFarmItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [categoryFilter, setCategoryFilter] = useState("ALL");
  const [replaceTarget, setReplaceTarget] = useState<FarmerDocumentItem | null>(null);
  const [deleteTarget, setDeleteTarget] = useState<FarmerDocumentItem | null>(null);
  const [uploading, setUploading] = useState(false);
  const [previewDoc, setPreviewDoc] = useState<{
    name: string;
    url: string;
    contentType: string;
  } | null>(null);
  const [feedback, setFeedback] = useState<{ tone: "success" | "error"; message: string } | null>(null);

  const [form, setForm] = useState({
    documentCategory: "IDENTITY",
    documentType: "AADHAAR",
    documentName: "",
    farmId: "",
    expiryDate: "",
    file: null as File | null,
  });

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [docRes, farmRes] = await Promise.all([fetchFarmerDocuments(), fetchFarmerFarms()]);
      setData(docRes);
      setFarms(farmRes.farms);
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("loading"));
    } finally {
      setLoading(false);
    }
  }, [tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadAll();
    });
    return () => {
      cancelled = true;
      if (previewDoc) {
        URL.revokeObjectURL(previewDoc.url);
      }
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loadAll]);

  const docs = useMemo(() => data?.documents ?? [], [data]);

  const filteredDocs = useMemo(() => {
    const q = search.trim().toLowerCase();
    return docs.filter((d) => {
      if (categoryFilter !== "ALL" && d.documentCategory !== categoryFilter) return false;
      if (!q) return true;
      return (
        d.documentName.toLowerCase().includes(q) ||
        (d.originalFileName ?? "").toLowerCase().includes(q) ||
        d.documentType.toLowerCase().includes(q)
      );
    });
  }, [docs, search, categoryFilter]);

  const handleUploadSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (uploading) return;
    if (!form.file) {
      setFeedback({ tone: "error", message: t("fields.file") });
      return;
    }
    if (form.file.size > 5 * 1024 * 1024) {
      setFeedback({ tone: "error", message: t("fields.file") });
      return;
    }

    setUploading(true);
    setFeedback(null);
    try {
      if (replaceTarget) {
        await replaceFarmerDocument(replaceTarget.id, {
          documentName: form.documentName.trim() || undefined,
          expiryDate: form.expiryDate || undefined,
          file: form.file,
        });
        setFeedback({ tone: "success", message: t("replaceSuccess") });
      } else {
        await uploadFarmerDocument({
          documentType: form.documentType,
          documentCategory: form.documentCategory,
          documentName: form.documentName.trim() || undefined,
          expiryDate: form.expiryDate || undefined,
          farmId: form.farmId ? Number(form.farmId) : null,
          file: form.file,
        });
        setFeedback({ tone: "success", message: t("uploadSuccess") });
      }
      setReplaceTarget(null);
      setForm({
        documentCategory: "IDENTITY",
        documentType: "AADHAAR",
        documentName: "",
        farmId: "",
        expiryDate: "",
        file: null,
      });
      await loadAll();
      setTab("myDocuments");
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    } finally {
      setUploading(false);
    }
  };

  const handlePreview = async (doc: FarmerDocumentItem) => {
    setFeedback(null);
    try {
      const { blob, contentType } = await fetchFarmerDocumentBlob(doc.id);
      if (previewDoc) {
        URL.revokeObjectURL(previewDoc.url);
      }
      const url = URL.createObjectURL(blob);
      setPreviewDoc({
        name: doc.originalFileName ?? doc.documentName,
        url,
        contentType,
      });
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Error ? err.message : tCommon("retry"),
      });
    }
  };

  const closePreview = () => {
    if (previewDoc) {
      URL.revokeObjectURL(previewDoc.url);
    }
    setPreviewDoc(null);
  };

  const handleDelete = async () => {
    if (!deleteTarget) return;
    const target = deleteTarget;
    setDeleteTarget(null);
    try {
      await deleteFarmerDocument(target.id);
      setFeedback({ tone: "success", message: t("deleteSuccess") });
      await loadAll();
    } catch (err) {
      setFeedback({
        tone: "error",
        message: err instanceof Stage4ApiError ? err.message : tCommon("retry"),
      });
    }
  };

  if (loading) {
    return (
      <div className="mx-auto w-full max-w-6xl px-4 py-6 sm:px-6 lg:px-8">
        <FarmerLoadingState rows={4} />
      </div>
    );
  }

  if (error || !data) {
    return (
      <div className="mx-auto w-full max-w-6xl px-4 py-6 sm:px-6 lg:px-8">
        <FarmerErrorState
          title={t("title")}
          subtitle={error ?? tCommon("loading")}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadAll()}
        />
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-6xl space-y-6 px-4 py-6 sm:px-6 lg:px-8">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: tNav("items.documents") },
        ]}
        actions={
          <FarmerButton
            onClick={() => {
              setReplaceTarget(null);
              setTab("upload");
            }}
          >
            <Upload className="h-4 w-4" />
            {t("uploadBtn")}
          </FarmerButton>
        }
      />

      <div className="flex items-start gap-2.5 rounded-xl border border-[#168653]/25 bg-[#EAF7EF]/60 px-4 py-3 text-xs text-[#174B35]">
        <Info className="mt-0.5 h-4 w-4 shrink-0" />
        <span>{t("securityNotice")}</span>
      </div>

      {feedback && (
        <FarmerFeedbackBanner
          tone={feedback.tone}
          message={feedback.message}
          onDismiss={() => setFeedback(null)}
        />
      )}

      <FarmerTabs
        activeKey={tab}
        onChange={(k) => setTab(k as DocumentTab)}
        tabs={[
          { key: "myDocuments", label: t("tabs.myDocuments") },
          { key: "upload", label: replaceTarget ? t("replaceBtn") : t("tabs.upload") },
          { key: "verification", label: t("tabs.verification") },
        ]}
      />

      {tab === "myDocuments" && (
        <FarmerInfoCard title={t("tabs.myDocuments")}>
          <div className="mb-4 grid gap-3 sm:grid-cols-2">
            <FarmerSearchField
              value={search}
              onChange={setSearch}
              placeholder={tCommon("search")}
            />
            <FarmerSelect
              label={t("fields.documentCategory")}
              value={categoryFilter}
              onChange={(e) => setCategoryFilter(e.target.value)}
            >
              <option value="ALL">{tCommon("all")}</option>
              <option value="IDENTITY">{t("categories.IDENTITY")}</option>
              <option value="FARM">{t("categories.FARM")}</option>
              <option value="LAND">{t("categories.LAND")}</option>
              <option value="BANK">{t("categories.BANK")}</option>
              <option value="CERTIFICATES">{t("categories.CERTIFICATES")}</option>
              <option value="OTHER">{t("categories.OTHER")}</option>
            </FarmerSelect>
          </div>

          {filteredDocs.length === 0 ? (
            <FarmerEmptyState
              icon={FileText}
              title={t("emptyTitle")}
              subtitle={t("emptySubtitle")}
              action={
                <FarmerButton onClick={() => setTab("upload")}>
                  <Upload className="h-4 w-4" />
                  {t("uploadBtn")}
                </FarmerButton>
              }
            />
          ) : (
            <div className="space-y-3">
              {filteredDocs.map((doc) => (
                <div
                  key={doc.id}
                  className="flex flex-col justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-white p-4 sm:flex-row sm:items-center"
                >
                  <div className="min-w-0">
                    <div className="flex flex-wrap items-center gap-2">
                      <p className="font-bold text-[#1E2933]">{doc.documentName}</p>
                      <FarmerStatusBadge tone={docTone(doc.effectiveStatus)}>
                        {t(`statuses.${doc.effectiveStatus}`)}
                      </FarmerStatusBadge>
                      <FarmerStatusBadge tone="neutral">
                        {t(`categories.${doc.documentCategory}`)}
                      </FarmerStatusBadge>
                    </div>
                    <p className="mt-1 text-xs text-[#64748B]">
                      {t(`types.${doc.documentType}`)}
                      {doc.originalFileName ? ` · ${doc.originalFileName}` : ""}
                      {doc.farmName ? ` · ${doc.farmName}` : ""}
                      {` · ${t("fields.uploadedAt")}: ${formatShortDate(doc.uploadedAt, locale)}`}
                      {doc.expiryDate
                        ? ` · ${t("fields.expiryDate")}: ${formatShortDate(doc.expiryDate, locale)}`
                        : ""}
                    </p>
                    {doc.rejectionReason && (
                      <p className="mt-1.5 text-xs font-medium text-rose-700">
                        {t("fields.rejectionReason")}: {doc.rejectionReason}
                      </p>
                    )}
                  </div>

                  <div className="flex shrink-0 flex-wrap gap-2">
                    <FarmerButton
                      size="sm"
                      variant="secondary"
                      onClick={() => void handlePreview(doc)}
                    >
                      <Eye className="h-3.5 w-3.5" />
                      {t("previewBtn")}
                    </FarmerButton>
                    <FarmerButton
                      size="sm"
                      variant="secondary"
                      onClick={() => {
                        setReplaceTarget(doc);
                        setForm((prev) => ({
                          ...prev,
                          documentCategory: doc.documentCategory,
                          documentType: doc.documentType,
                          documentName: doc.documentName,
                          expiryDate: doc.expiryDate ?? "",
                          file: null,
                        }));
                        setTab("upload");
                      }}
                    >
                      <RefreshCw className="h-3.5 w-3.5" />
                      {t("replaceBtn")}
                    </FarmerButton>
                    <FarmerButton
                      size="sm"
                      variant="ghost"
                      onClick={() => setDeleteTarget(doc)}
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </FarmerButton>
                  </div>
                </div>
              ))}
            </div>
          )}
        </FarmerInfoCard>
      )}

      {tab === "upload" && (
        <FarmerInfoCard
          title={
            replaceTarget
              ? `${t("replaceBtn")}: ${replaceTarget.documentName}`
              : t("tabs.upload")
          }
        >
          <form onSubmit={handleUploadSubmit} className="space-y-5">
            <div className="grid gap-4 md:grid-cols-2">
              {!replaceTarget && (
                <>
                  <FarmerSelect
                    label={t("fields.documentCategory")}
                    value={form.documentCategory}
                    onChange={(e) => setForm({ ...form, documentCategory: e.target.value })}
                  >
                    <option value="IDENTITY">{t("categories.IDENTITY")}</option>
                    <option value="FARM">{t("categories.FARM")}</option>
                    <option value="LAND">{t("categories.LAND")}</option>
                    <option value="BANK">{t("categories.BANK")}</option>
                    <option value="CERTIFICATES">{t("categories.CERTIFICATES")}</option>
                    <option value="OTHER">{t("categories.OTHER")}</option>
                  </FarmerSelect>
                  <FarmerSelect
                    label={t("fields.documentType")}
                    value={form.documentType}
                    onChange={(e) => setForm({ ...form, documentType: e.target.value })}
                  >
                    <option value="AADHAAR">{t("types.AADHAAR")}</option>
                    <option value="PAN">{t("types.PAN")}</option>
                    <option value="LAND_RECORD">{t("types.LAND_RECORD")}</option>
                    <option value="FARM_DOCUMENT">{t("types.FARM_DOCUMENT")}</option>
                    <option value="LEASE_AGREEMENT">{t("types.LEASE_AGREEMENT")}</option>
                    <option value="BANK_PROOF">{t("types.BANK_PROOF")}</option>
                    <option value="CERTIFICATE">{t("types.CERTIFICATE")}</option>
                    <option value="FSSAI_LICENSE">{t("types.FSSAI_LICENSE")}</option>
                    <option value="GST_CERT">{t("types.GST_CERT")}</option>
                    <option value="OTHER">{t("types.OTHER")}</option>
                  </FarmerSelect>
                </>
              )}
              <FarmerInput
                label={t("fields.documentName")}
                value={form.documentName}
                onChange={(e) => setForm({ ...form, documentName: e.target.value })}
              />
              {!replaceTarget && (
                <FarmerSelect
                  label={t("fields.linkedFarm")}
                  value={form.farmId}
                  onChange={(e) => setForm({ ...form, farmId: e.target.value })}
                >
                  <option value="">{tCommon("notProvided")}</option>
                  {farms.map((f) => (
                    <option key={f.id} value={f.id}>
                      {f.farmName}
                    </option>
                  ))}
                </FarmerSelect>
              )}
              <FarmerInput
                label={t("fields.expiryDate")}
                type="date"
                value={form.expiryDate}
                onChange={(e) => setForm({ ...form, expiryDate: e.target.value })}
              />
              <div>
                <label className="mb-1.5 block text-sm font-medium text-[#1E2933]">
                  {t("fields.file")}
                </label>
                <input
                  type="file"
                  accept="application/pdf,image/jpeg,image/png,image/webp"
                  onChange={(e) =>
                    setForm({ ...form, file: e.target.files?.[0] ?? null })
                  }
                  className="block w-full rounded-xl border border-[#E5EAE5] bg-white p-2.5 text-sm text-[#1E2933]"
                  required
                />
              </div>
            </div>

            <div className="flex flex-wrap justify-end gap-2.5 border-t border-[#E5EAE5] pt-4">
              <FarmerButton
                variant="secondary"
                onClick={() => {
                  setReplaceTarget(null);
                  setTab("myDocuments");
                }}
              >
                {tCommon("cancel")}
              </FarmerButton>
              <FarmerButton type="submit" disabled={uploading}>
                <Upload className="h-4 w-4" />
                {uploading ? tCommon("saving") : t("uploadBtn")}
              </FarmerButton>
            </div>
          </form>
        </FarmerInfoCard>
      )}

      {tab === "verification" && (
        <FarmerInfoCard title={t("tabs.verification")}>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {data.categorySummary.map((cat) => (
              <div
                key={cat.category}
                className="flex flex-col justify-between rounded-2xl border border-[#E5EAE5] bg-[#F6F8F5] p-4"
              >
                <div>
                  <div className="flex items-center justify-between gap-2">
                    <p className="font-bold text-[#1E2933]">
                      {t(`categories.${cat.category}`)}
                    </p>
                    {cat.summaryStatus === "VERIFIED" ? (
                      <CheckCircle2 className="h-4 w-4 text-[#168653]" />
                    ) : (
                      <ShieldCheck className="h-4 w-4 text-[#64748B]" />
                    )}
                  </div>
                  <p className="mt-1 text-xs text-[#64748B]">
                    {cat.totalDocuments} {t("tabs.myDocuments")}
                  </p>
                </div>
                <div className="mt-3 flex items-center justify-between gap-2">
                  <FarmerStatusBadge tone={docTone(cat.summaryStatus)}>
                    {t(`statuses.${cat.summaryStatus}`)}
                  </FarmerStatusBadge>
                  <FarmerButton
                    size="sm"
                    variant="ghost"
                    onClick={() => {
                      setReplaceTarget(null);
                      setForm((prev) => ({ ...prev, documentCategory: cat.category }));
                      setTab("upload");
                    }}
                  >
                    {t("uploadBtn")}
                  </FarmerButton>
                </div>
              </div>
            ))}
          </div>
        </FarmerInfoCard>
      )}

      {previewDoc && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-[#174B35]/45 p-4 backdrop-blur-[2px]"
        >
          <div className="flex max-h-[90vh] w-full max-w-3xl flex-col overflow-hidden rounded-2xl border border-[#E5EAE5] bg-white shadow-2xl">
            <div className="flex items-center justify-between border-b border-[#E5EAE5] px-5 py-3.5">
              <p className="truncate font-semibold text-[#1E2933]">{previewDoc.name}</p>
              <div className="flex items-center gap-2">
                <a
                  href={previewDoc.url}
                  download={previewDoc.name}
                  className="rounded-lg border border-[#E5EAE5] px-3 py-1.5 text-xs font-semibold text-[#174B35] hover:bg-[#EAF7EF]"
                >
                  {t("previewBtn")}
                </a>
                <button
                  type="button"
                  onClick={closePreview}
                  aria-label={tCommon("close")}
                  className="rounded-lg p-1.5 text-[#64748B] hover:bg-[#F6F8F5]"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            </div>
            <div className="flex-1 overflow-auto bg-[#F6F8F5] p-4">
              {previewDoc.contentType.startsWith("image/") ? (
                // eslint-disable-next-line @next/next/no-img-element
                <img
                  src={previewDoc.url}
                  alt={previewDoc.name}
                  className="mx-auto max-h-[70vh] rounded-xl object-contain"
                />
              ) : (
                <iframe
                  src={previewDoc.url}
                  title={previewDoc.name}
                  className="h-[70vh] w-full rounded-xl border border-[#E5EAE5] bg-white"
                />
              )}
            </div>
          </div>
        </div>
      )}

      <FarmerConfirmDialog
        open={Boolean(deleteTarget)}
        title={tCommon("confirmDelete")}
        description={
          deleteTarget ? t("deletePrompt", { name: deleteTarget.documentName }) : ""
        }
        confirmLabel={tCommon("delete")}
        cancelLabel={tCommon("cancel")}
        destructive
        onConfirm={() => void handleDelete()}
        onCancel={() => setDeleteTarget(null)}
      />
    </div>
  );
}
