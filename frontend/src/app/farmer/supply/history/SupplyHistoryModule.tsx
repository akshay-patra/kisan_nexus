"use client";

import Link from "next/link";
import { useCallback, useEffect, useMemo, useState } from "react";
import { History, Plus } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerEmptyState,
  FarmerErrorState,
  FarmerInfoCard,
  FarmerLoadingState,
  FarmerPageHeader,
  FarmerSearchField,
  FarmerSelect,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import { supplyStatusTone } from "@/components/farmer/SupplyTrustSignals";
import {
  fetchSupplyPortalOverview,
  Stage5ApiError,
  type SupplyDetailDto,
} from "@/lib/farmerStage5Api";

interface TimelineRow {
  key: string;
  listingId: number;
  listingName: string;
  kind: "status" | "audit";
  badge: string;
  tone: "success" | "warning" | "info" | "danger" | "neutral";
  detail: string;
  timestamp: string;
}

export default function SupplyHistoryModule() {
  const t = useTranslations("farmer.stage5.history");
  const tCommon = useTranslations("farmer.stage5.common");
  const tStatus = useTranslations("farmer.stage5.statuses");
  const tMy = useTranslations("farmer.stage5.mySupplies");
  const tNav = useTranslations("farmer.portal");

  const [supplies, setSupplies] = useState<SupplyDetailDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [listingFilter, setListingFilter] = useState("ALL");
  const [searchQuery, setSearchQuery] = useState("");

  const loadSupplies = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const overview = await fetchSupplyPortalOverview();
      setSupplies(overview.supplies ?? []);
    } catch (err) {
      setError(err instanceof Stage5ApiError ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [tCommon]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await loadSupplies();
    });
    return () => {
      cancelled = true;
    };
  }, [loadSupplies]);

  const statusLabel = useCallback(
    (code: string) => {
      switch (code) {
        case "DRAFT":
          return tStatus("DRAFT");
        case "PENDING_VERIFICATION":
          return tStatus("PENDING_VERIFICATION");
        case "AVAILABLE":
          return tStatus("AVAILABLE");
        case "PAUSED":
          return tStatus("PAUSED");
        case "RESERVED":
          return tStatus("RESERVED");
        case "PARTIALLY_ALLOCATED":
          return tStatus("PARTIALLY_ALLOCATED");
        case "SOLD":
          return tStatus("SOLD");
        case "REJECTED":
          return tStatus("REJECTED");
        case "EXPIRED":
          return tStatus("EXPIRED");
        case "CANCELLED":
          return tStatus("CANCELLED");
        default:
          return code;
      }
    },
    [tStatus]
  );

  const timeline = useMemo(() => {
    const rows: TimelineRow[] = [];
    for (const s of supplies) {
      const listingName = `#${s.id} ${s.cropName || s.productName}`;
      for (const h of s.statusHistory ?? []) {
        rows.push({
          key: `status-${s.id}-${h.id}`,
          listingId: s.id,
          listingName,
          kind: "status",
          badge: statusLabel(h.toStatus),
          tone: supplyStatusTone(h.toStatus),
          detail: h.reason || `${h.fromStatus ?? "—"} → ${h.toStatus}`,
          timestamp: h.changedAt,
        });
      }
      for (const a of s.auditHistory ?? []) {
        rows.push({
          key: `audit-${s.id}-${a.id}`,
          listingId: s.id,
          listingName,
          kind: "audit",
          badge: a.action,
          tone: "neutral",
          detail: a.metadataJson || a.action,
          timestamp: a.occurredAt,
        });
      }
    }

    return rows
      .filter((row) => {
        if (listingFilter !== "ALL" && String(row.listingId) !== listingFilter) return false;
        if (searchQuery.trim()) {
          const q = searchQuery.trim().toLowerCase();
          return (
            row.listingName.toLowerCase().includes(q) ||
            row.badge.toLowerCase().includes(q) ||
            row.detail.toLowerCase().includes(q)
          );
        }
        return true;
      })
      .sort((a, b) => new Date(b.timestamp).getTime() - new Date(a.timestamp).getTime());
  }, [supplies, listingFilter, searchQuery, statusLabel]);

  // Commented by agent, reason: Fix 404 RSC prefetch by pointing Dashboard breadcrumb to /farmer/dashboard instead of non-existent /farmer
  // { label: tNav("items.dashboard"), href: "/farmer" },
  // End commented by agent
  return (
    <div className="mx-auto max-w-6xl space-y-6">
      <FarmerPageHeader
        title={t("title")}
        description={t("subtitle")}
        breadcrumbs={[
          { label: tNav("items.dashboard"), href: "/farmer/dashboard" },
          { label: tNav("items.mySupplies"), href: "/farmer/supply" },
          { label: t("title") },
        ]}
        actions={
          <FarmerButton href="/farmer/supply/add">
            <Plus className="h-4 w-4" />
            {tMy("addSupply")}
          </FarmerButton>
        }
      />

      {loading ? (
        <FarmerLoadingState rows={4} />
      ) : error ? (
        <FarmerErrorState
          title={t("title")}
          subtitle={error}
          retryLabel={tCommon("retry")}
          onRetry={() => void loadSupplies()}
        />
      ) : supplies.length === 0 || timeline.length === 0 ? (
        <FarmerEmptyState
          icon={History}
          title={t("emptyTitle")}
          subtitle={t("emptySubtitle")}
          action={
            <FarmerButton href="/farmer/supply/add">
              <Plus className="h-4 w-4" />
              {tMy("addSupply")}
            </FarmerButton>
          }
        />
      ) : (
        <>
          <FarmerInfoCard className="p-4 sm:p-5">
            <div className="grid gap-3 md:grid-cols-2">
              <FarmerSearchField
                value={searchQuery}
                onChange={setSearchQuery}
                placeholder={tCommon("searchPlaceholder")}
                ariaLabel={tCommon("searchPlaceholder")}
              />
              <FarmerSelect
                label={tMy("columns.produce")}
                value={listingFilter}
                onChange={(e) => setListingFilter(e.target.value)}
              >
                <option value="ALL">{tCommon("all")}</option>
                {supplies.map((s) => (
                  <option key={s.id} value={s.id}>
                    #{s.id} — {s.cropName || s.productName}
                  </option>
                ))}
              </FarmerSelect>
            </div>
          </FarmerInfoCard>

          <FarmerInfoCard title={t("title")}>
            <ul className="divide-y divide-[#E5EAE5]">
              {timeline.map((row) => (
                <li
                  key={row.key}
                  className="flex flex-col justify-between gap-2 py-3 text-xs sm:flex-row sm:items-center"
                >
                  <div className="min-w-0 space-y-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <Link
                        href={`/farmer/supply/${row.listingId}`}
                        className="font-semibold text-[#174B35] hover:underline"
                      >
                        {row.listingName}
                      </Link>
                      <FarmerStatusBadge tone={row.tone}>{row.badge}</FarmerStatusBadge>
                    </div>
                    <p className="break-all text-[#64748B]">{row.detail}</p>
                  </div>
                  <span className="shrink-0 text-[#64748B]">
                    {new Date(row.timestamp).toLocaleString("en-IN", {
                      day: "2-digit",
                      month: "short",
                      year: "numeric",
                      hour: "2-digit",
                      minute: "2-digit",
                    })}
                  </span>
                </li>
              ))}
            </ul>
          </FarmerInfoCard>
        </>
      )}
    </div>
  );
}
