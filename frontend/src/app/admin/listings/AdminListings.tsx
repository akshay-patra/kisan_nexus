"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import {
  Camera,
  CheckCircle2,
  Eye,
  MapPin,
  RefreshCw,
  ShieldCheck,
  X,
  XCircle,
} from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import type { SupplyDetailDto } from "@/lib/farmerStage5Api";
import {
  fetchAdminSupplyImageObjectUrl,
  listAdminSupplies,
  verifyAdminSupply,
} from "@/lib/adminSupplyApi";

// Commented by agent, reason: Replaced placeholder AdminListings stub with full Supply Verification Queue UI in MVP-2
// export default function AdminListingsPlaceholder() {
//   const t = useTranslations("admin.listings");
//   return (
//     <div className="p-8">
//       <h1 className="text-2xl font-bold mb-4">{t("heading")}</h1>
//       <p className="text-gray-600">{t("subtitle")}</p>
//     </div>
//   );
// }
// End commented by agent

type FilterTab = "PENDING" | "UNDER_REVIEW" | "ACCEPTED" | "REJECTED" | "ALL";

export default function AdminListings() {
  const t = useTranslations("admin.listings");
  const [supplies, setSupplies] = useState<SupplyDetailDto[]>([]);
  const [activeTab, setActiveTab] = useState<FilterTab>("PENDING");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [selected, setSelected] = useState<SupplyDetailDto | null>(null);
  const [imageUrls, setImageUrls] = useState<Record<number, string>>({});
  const [imagesLoading, setImagesLoading] = useState(false);

  const [inspectionStatus, setInspectionStatus] = useState<"PASSED" | "FAILED" | "PENDING_INSPECTION">("PASSED");
  const [gradeObserved, setGradeObserved] = useState<"A" | "B" | "C">("A");
  const [remarks, setRemarks] = useState("");
  const [submitting, setSubmitting] = useState(false);

  const loadSupplies = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const items = await listAdminSupplies();
      setSupplies(items);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load supply verification queue");
    } finally {
      setLoading(false);
    }
  }, []);

  // Commented by agent, reason: Defer effect state updates via async Promise callback to satisfy React 19 react-hooks/set-state-in-effect
  // useEffect(() => {
  //   void loadSupplies();
  // }, [loadSupplies]);
  // End commented by agent
  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await loadSupplies();
    });
    return () => {
      cancelled = true;
    };
  }, [loadSupplies]);

  useEffect(() => {
    let active = true;
    const createdUrls: string[] = [];

    if (!selected || selected.images.length === 0) {
      void Promise.resolve().then(() => {
        if (active) {
          setImageUrls({});
          setImagesLoading(false);
        }
      });
      return;
    }

    void Promise.resolve().then(async () => {
      if (!active) return;
      setImagesLoading(true);
      const entries = await Promise.all(
        selected.images.map(async (img) => {
          try {
            const url = await fetchAdminSupplyImageObjectUrl(selected.id, img.id);
            createdUrls.push(url);
            return [img.id, url] as const;
          } catch {
            return null;
          }
        })
      );
      if (active) {
        const map: Record<number, string> = {};
        for (const entry of entries) {
          if (entry) map[entry[0]] = entry[1];
        }
        setImageUrls(map);
        setImagesLoading(false);
      }
    });

    return () => {
      active = false;
      for (const u of createdUrls) {
        URL.revokeObjectURL(u);
      }
    };
  }, [selected]);

  const filtered = useMemo(() => {
    return supplies.filter((item) => {
      switch (activeTab) {
        case "PENDING":
          return (
            item.status === "PENDING_VERIFICATION" &&
            (item.verificationStatus === "EVIDENCE_SUBMITTED" ||
              item.verificationStatus === "NOT_SUBMITTED" ||
              item.verificationStatus === "CAPTURE_IN_PROGRESS" ||
              item.verificationStatus === "UNDER_REVIEW")
          );
        case "UNDER_REVIEW":
          return (
            item.verificationStatus === "UNDER_REVIEW" ||
            item.verificationStatus === "EVIDENCE_FLAGGED"
          );
        case "ACCEPTED":
          return item.verificationStatus === "EVIDENCE_ACCEPTED";
        case "REJECTED":
          return (
            item.verificationStatus === "EVIDENCE_REJECTED" ||
            item.status === "REJECTED"
          );
        default:
          return true;
      }
    });
  }, [supplies, activeTab]);

  const openInspect = (item: SupplyDetailDto) => {
    setSelected(item);
    setFeedback(null);
    setError(null);
    setGradeObserved((item.quality as "A" | "B" | "C") || "A");
    setInspectionStatus(
      item.inspectionStatus === "FAILED" ? "FAILED" : "PASSED"
    );
    setRemarks(item.evidenceRemarks ?? "");
  };

  const submitDecision = async (decision: "EVIDENCE_ACCEPTED" | "EVIDENCE_REJECTED") => {
    if (!selected) return;
    setSubmitting(true);
    setError(null);
    setFeedback(null);
    try {
      const effectiveInspection =
        decision === "EVIDENCE_REJECTED" && inspectionStatus === "PASSED"
          ? "FAILED"
          : inspectionStatus;
      const updated = await verifyAdminSupply(selected.id, {
        verificationStatus: decision,
        inspectionStatus: effectiveInspection,
        gradeObserved,
        remarks: remarks.trim() || undefined,
      });
      setSupplies((prev) => prev.map((s) => (s.id === updated.id ? updated : s)));
      setSelected(updated);
      setFeedback(
        decision === "EVIDENCE_ACCEPTED"
          ? `Listing #${updated.id} verified and published to Buyer Marketplace.`
          : `Listing #${updated.id} rejected and removed from Marketplace eligibility.`
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to submit verification decision");
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="p-6 lg:p-8 space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("heading")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("subtitle")}</p>
        </div>
        <button
          type="button"
          onClick={() => void loadSupplies()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35] disabled:opacity-60"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          Refresh Queue
        </button>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
          {error}
        </div>
      )}
      {feedback && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          {feedback}
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        {(
          [
            ["PENDING", "Pending Review"],
            ["UNDER_REVIEW", "Flagged / Re-Review"],
            ["ACCEPTED", "Verified"],
            ["REJECTED", "Rejected"],
            ["ALL", "All Listings"],
          ] as [FilterTab, string][]
        ).map(([tab, label]) => (
          <button
            key={tab}
            type="button"
            onClick={() => setActiveTab(tab)}
            className={`rounded-xl px-4 py-2 text-xs font-semibold transition-colors ${
              activeTab === tab
                ? "bg-[#174B35] text-white"
                : "border border-[#D5E4DA] bg-white text-[#475569] hover:bg-[#F4F8F5]"
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {loading ? (
        <div className="grid gap-4 md:grid-cols-2">
          <div className="h-44 animate-pulse rounded-2xl bg-[#E8EFE9]" />
          <div className="h-44 animate-pulse rounded-2xl bg-[#E8EFE9]" />
        </div>
      ) : filtered.length === 0 ? (
        <div className="rounded-2xl border border-[#E2EBE4] bg-white p-8 text-center text-sm text-[#64748B]">
          No supply listings found in this verification filter.
        </div>
      ) : (
        <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
          {filtered.map((item) => (
            <article
              key={item.id}
              className="flex flex-col justify-between gap-4 rounded-2xl border border-[#DCE7DF] bg-white p-5 shadow-xs"
            >
              <div className="space-y-2.5">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h2 className="text-base font-bold text-[#174B35]">
                      {item.productName}
                      {item.cropVariety ? ` · ${item.cropVariety}` : ""}
                    </h2>
                    <p className="text-xs text-[#64748B]">
                      Listing #{item.id} · Farmer #{item.farmerId}
                    </p>
                  </div>
                  <span className="rounded-full bg-[#EFF5F0] px-2.5 py-1 text-[11px] font-semibold text-[#174B35]">
                    {item.status.replaceAll("_", " ")}
                  </span>
                </div>

                <div className="grid grid-cols-2 gap-2 rounded-xl bg-[#F7FAF7] p-3 text-xs">
                  <div>
                    <span className="text-[#64748B]">Quantity:</span>{" "}
                    <strong className="text-[#1E2933]">
                      {item.quantityAvailable} {item.unit}
                    </strong>
                  </div>
                  <div>
                    <span className="text-[#64748B]">Ask Price:</span>{" "}
                    <strong className="text-[#168653]">
                      ₹{item.expectedPricePerUnit}/{item.unit}
                    </strong>
                  </div>
                  <div>
                    <span className="text-[#64748B]">Verification:</span>{" "}
                    <span className="font-semibold text-[#1E2933]">
                      {item.verificationStatus.replaceAll("_", " ")}
                    </span>
                  </div>
                  <div>
                    <span className="text-[#64748B]">Inspection:</span>{" "}
                    <span className="font-semibold text-[#1E2933]">
                      {item.inspectionStatus.replaceAll("_", " ")}
                    </span>
                  </div>
                </div>

                <div className="flex flex-wrap gap-2 text-[11px] text-[#475569]">
                  <span className="inline-flex items-center gap-1 rounded-full border border-[#DCE7DF] px-2.5 py-0.5">
                    <Camera className="h-3 w-3 text-[#168653]" />
                    {item.images.length} photo(s)
                  </span>
                  {item.trustSignals?.locationEvidenceRecorded && (
                    <span className="inline-flex items-center gap-1 rounded-full border border-[#DCE7DF] px-2.5 py-0.5">
                      <MapPin className="h-3 w-3 text-[#168653]" />
                      GPS Recorded
                    </span>
                  )}
                  {item.trustSignals?.farmerAccountVerified && (
                    <span className="inline-flex items-center gap-1 rounded-full border border-[#DCE7DF] px-2.5 py-0.5">
                      <ShieldCheck className="h-3 w-3 text-[#168653]" />
                      Verified Farmer
                    </span>
                  )}
                </div>
              </div>

              <button
                type="button"
                onClick={() => openInspect(item)}
                className="inline-flex w-full items-center justify-center gap-2 rounded-xl bg-[#174B35] px-4 py-2 text-xs font-semibold text-white hover:bg-[#113827]"
              >
                <Eye className="h-3.5 w-3.5" />
                Inspect & Verify
              </button>
            </article>
          ))}
        </div>
      )}

      {selected && (
        <div className="fixed inset-0 z-50 flex items-center justify-end bg-black/40 p-0 sm:p-4">
          <div className="h-full w-full max-w-2xl overflow-y-auto rounded-none bg-white p-6 shadow-2xl sm:rounded-2xl space-y-5">
            <div className="flex items-start justify-between gap-4 border-b border-[#E5EAE5] pb-4">
              <div>
                <h2 className="text-lg font-bold text-[#174B35]">
                  Verify {selected.productName} (#{selected.id})
                </h2>
                <p className="text-xs text-[#64748B]">
                  Status: {selected.status.replaceAll("_", " ")} · Evidence:{" "}
                  {selected.verificationStatus.replaceAll("_", " ")}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setSelected(null)}
                className="rounded-lg p-1.5 text-[#64748B] hover:bg-[#F1F5F9]"
                aria-label="Close inspection panel"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="grid grid-cols-2 gap-3 rounded-xl bg-[#F6F8F5] p-4 text-xs">
              <div>
                <p className="text-[#64748B]">Farmer ID</p>
                <p className="font-semibold text-[#1E2933]">#{selected.farmerId}</p>
              </div>
              <div>
                <p className="text-[#64748B]">Quality Declared</p>
                <p className="font-semibold text-[#1E2933]">Grade {selected.quality}</p>
              </div>
              <div>
                <p className="text-[#64748B]">Quantity & Unit</p>
                <p className="font-semibold text-[#1E2933]">
                  {selected.quantityAvailable} {selected.unit} (Reserved: {selected.quantityReserved})
                </p>
              </div>
              <div>
                <p className="text-[#64748B]">Asking Price</p>
                <p className="font-semibold text-[#168653]">
                  ₹{selected.expectedPricePerUnit}/{selected.unit}
                </p>
              </div>
              <div>
                <p className="text-[#64748B]">Availability Window</p>
                <p className="font-semibold text-[#1E2933]">
                  {selected.availableFrom} to {selected.availableUntil || "Open"}
                </p>
              </div>
              <div>
                <p className="text-[#64748B]">Location</p>
                <p className="font-semibold text-[#1E2933]">{selected.location || "—"}</p>
              </div>
            </div>

            <div className="space-y-2">
              <h3 className="text-sm font-bold text-[#174B35]">
                Submitted Evidence ({selected.images.length})
              </h3>
              {imagesLoading ? (
                <div className="h-32 animate-pulse rounded-xl bg-[#F1F5F9]" />
              ) : selected.images.length === 0 ? (
                <p className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-800">
                  No capture/uploaded photos attached. Physical inspection status PASSED is required to approve without image evidence.
                </p>
              ) : (
                <div className="grid grid-cols-2 gap-3">
                  {selected.images.map((img) => (
                    <div
                      key={img.id}
                      className="overflow-hidden rounded-xl border border-[#DCE7DF] bg-[#F9FCFA]"
                    >
                      {imageUrls[img.id] ? (
                        // eslint-disable-next-line @next/next/no-img-element
                        <img
                          src={imageUrls[img.id]}
                          alt={img.originalFileName || `Evidence ${img.id}`}
                          className="h-40 w-full object-cover"
                        />
                      ) : (
                        <div className="flex h-40 items-center justify-center text-xs text-[#64748B]">
                          Preview unavailable
                        </div>
                      )}
                      <div className="p-2 text-[11px] text-[#475569]">
                        <p className="font-semibold truncate">{img.evidenceSource}</p>
                        <p className="truncate">{img.originalFileName || `Image #${img.id}`}</p>
                      </div>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {selected.locationEvidence.length > 0 && (
              <div className="space-y-1 rounded-xl border border-[#E2EBE4] p-3 text-xs text-[#475569]">
                <p className="font-semibold text-[#174B35]">Location Evidence</p>
                {selected.locationEvidence.map((loc) => (
                  <p key={loc.id}>
                    {loc.evidenceSource}: {loc.latitude ?? "—"}, {loc.longitude ?? "—"} (
                    {loc.accuracyMeters != null ? `±${loc.accuracyMeters}m` : "no accuracy"})
                  </p>
                ))}
              </div>
            )}

            <div className="space-y-3 border-t border-[#E5EAE5] pt-4">
              <div className="grid gap-3 sm:grid-cols-2">
                <label className="block text-xs font-semibold text-[#475569]">
                  Quality Inspection Result
                  <select
                    value={inspectionStatus}
                    onChange={(e) =>
                      setInspectionStatus(
                        e.target.value as "PASSED" | "FAILED" | "PENDING_INSPECTION"
                      )
                    }
                    className="mt-1 w-full rounded-xl border border-[#DCE7DF] px-3 py-2 text-sm text-[#1E2933]"
                  >
                    <option value="PASSED">PASSED</option>
                    <option value="FAILED">FAILED</option>
                    <option value="PENDING_INSPECTION">PENDING INSPECTION</option>
                  </select>
                </label>

                <label className="block text-xs font-semibold text-[#475569]">
                  Observed Quality Grade
                  <select
                    value={gradeObserved}
                    onChange={(e) => setGradeObserved(e.target.value as "A" | "B" | "C")}
                    className="mt-1 w-full rounded-xl border border-[#DCE7DF] px-3 py-2 text-sm text-[#1E2933]"
                  >
                    <option value="A">Grade A</option>
                    <option value="B">Grade B</option>
                    <option value="C">Grade C</option>
                  </select>
                </label>
              </div>

              <label className="block text-xs font-semibold text-[#475569]">
                Verification Remarks
                <textarea
                  rows={3}
                  value={remarks}
                  onChange={(e) => setRemarks(e.target.value)}
                  maxLength={500}
                  placeholder="Enter quality check notes or rejection reason..."
                  className="mt-1 w-full rounded-xl border border-[#DCE7DF] px-3 py-2 text-sm text-[#1E2933]"
                />
              </label>

              <div className="flex flex-wrap gap-3">
                <button
                  type="button"
                  disabled={submitting || selected.status === "DRAFT"}
                  onClick={() => void submitDecision("EVIDENCE_ACCEPTED")}
                  className="inline-flex flex-1 items-center justify-center gap-2 rounded-xl bg-[#168653] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#174B35] disabled:opacity-50"
                >
                  <CheckCircle2 className="h-4 w-4" />
                  Approve & Publish
                </button>
                <button
                  type="button"
                  disabled={submitting}
                  onClick={() => void submitDecision("EVIDENCE_REJECTED")}
                  className="inline-flex flex-1 items-center justify-center gap-2 rounded-xl border border-rose-200 bg-rose-50 px-4 py-2.5 text-sm font-semibold text-rose-700 hover:bg-rose-100 disabled:opacity-50"
                >
                  <XCircle className="h-4 w-4" />
                  Reject Verification
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
