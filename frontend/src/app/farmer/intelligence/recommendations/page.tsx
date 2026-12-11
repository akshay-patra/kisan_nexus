"use client";

import { useMemo, useState } from "react";
import { ArrowRight, CheckCircle2, Info, Lightbulb } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerEmptyState,
  FarmerInfoCard,
  FarmerPageHeader,
  FarmerSelect,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  FarmerPortalGate,
  useFarmerIntelligenceData,
} from "@/components/farmer/FarmerPortalGate";
import { Stage3FilterBar, Stage3StatusBadge } from "@/components/farmer/Stage3Helpers";

export default function IntelligenceRecommendationsPage() {
  const t = useTranslations("farmer.stage3");
  const tPortal = useTranslations("farmer.portal");
  const { data, loading, error, reload } = useFarmerIntelligenceData();

  const [search, setSearch] = useState("");
  const [priorityFilter, setPriorityFilter] = useState("ALL");

  const recommendations = useMemo(
    () => data?.recommendations ?? [],
    [data]
  );

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return recommendations.filter((rec) => {
      if (priorityFilter !== "ALL" && rec.priority !== priorityFilter) return false;
      if (!q) return true;
      return (
        rec.title.toLowerCase().includes(q) ||
        rec.explanation.toLowerCase().includes(q) ||
        rec.relatedLabel.toLowerCase().includes(q)
      );
    });
  }, [recommendations, search, priorityFilter]);

  const resetFilters = () => {
    setSearch("");
    setPriorityFilter("ALL");
  };

  return (
    <FarmerPortalGate loading={loading} error={error} onRetry={reload}>
      {data && (
        <div className="mx-auto w-full max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
          <FarmerPageHeader
            title={t("intelRecs.title")}
            description={t("intelRecs.subtitle")}
            breadcrumbs={[
              { label: tPortal("breadcrumbHome"), href: "/farmer/dashboard" },
              { label: t("intel.title"), href: "/farmer/intelligence" },
              { label: t("intelRecs.title") },
            ]}
          />

          <div className="mb-6 flex items-start gap-3 rounded-2xl border border-[#168653]/20 bg-[#EAF7EF]/55 px-4 py-3 text-xs text-[#174B35]">
            <Info className="mt-0.5 h-4 w-4 shrink-0 text-[#168653]" />
            <p className="leading-relaxed">{t("intelRecs.ruleBasisNotice")}</p>
          </div>

          <Stage3FilterBar
            searchValue={search}
            onSearchChange={setSearch}
            shownCount={filtered.length}
            totalCount={recommendations.length}
            onReset={resetFilters}
            extraControls={
              <div className="md:col-span-4">
                <FarmerSelect
                  label={t("intelRecs.priorityFilterLabel")}
                  value={priorityFilter}
                  onChange={(e) => setPriorityFilter(e.target.value)}
                >
                  <option value="ALL">{t("intelRecs.allPriorities")}</option>
                  <option value="HIGH">{t("statuses.HIGH")}</option>
                  <option value="MEDIUM">{t("statuses.MEDIUM")}</option>
                  <option value="LOW">{t("statuses.LOW")}</option>
                </FarmerSelect>
              </div>
            }
          />

          <FarmerInfoCard title={t("intelRecs.title")}>
            {filtered.length === 0 ? (
              <FarmerEmptyState
                icon={CheckCircle2}
                title={t("intelRecs.emptyTitle")}
                subtitle={t("intelRecs.emptySubtitle")}
              />
            ) : (
              <div className="space-y-4">
                {filtered.map((rec) => (
                  <div
                    key={rec.id}
                    className="flex flex-col justify-between gap-4 rounded-2xl border border-[#E5EAE5] bg-white p-4 transition-colors hover:border-[#168653]/35 sm:flex-row sm:items-center"
                  >
                    <div className="flex items-start gap-3.5">
                      <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#168653]">
                        <Lightbulb className="h-5 w-5" />
                      </div>
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <h2 className="text-sm font-semibold text-[#1E2933] sm:text-base">
                            {rec.title}
                          </h2>
                          <Stage3StatusBadge status={rec.priority} />
                          <FarmerStatusBadge tone="neutral">
                            {rec.relatedLabel}
                          </FarmerStatusBadge>
                        </div>
                        <p className="mt-1.5 text-xs leading-relaxed text-[#64748B] sm:text-sm">
                          {rec.explanation}
                        </p>
                      </div>
                    </div>

                    <div className="shrink-0">
                      <FarmerButton href={rec.actionHref || "/farmer/dashboard"} variant="secondary" size="sm">
                        {rec.actionLabel}
                        <ArrowRight className="h-3.5 w-3.5" />
                      </FarmerButton>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </FarmerInfoCard>
        </div>
      )}
    </FarmerPortalGate>
  );
}
