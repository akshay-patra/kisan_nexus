"use client";

import { useCallback, useEffect, useState } from "react";
import type { FormEvent } from "react";
import {
  BarChart3,
  ClipboardList,
  Inbox,
  Plus,
  RefreshCw,
  Search,
  Sprout,
} from "lucide-react";
import type { LucideIcon } from "lucide-react";
import {
  BuyerButton,
  BuyerEmptyState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";
import RequirementResponseList from "@/components/buyer/RequirementResponseList";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  fetchBuyerRequirementInquiries,
  fetchBuyerRequirementPerformance,
  searchBuyerRequirements,
  type BuyerRequirementInquiryDto,
  type BuyerRequirementItemDto,
  type BuyerRequirementPageDto,
  type BuyerRequirementPerformanceDto,
} from "@/lib/buyerPortalApi";

const FILTERS = [
  ["ALL", "tabAll"],
  ["ACTIVE", "tabActive"],
  ["DRAFT", "tabDrafts"],
  ["RESPONSES", "tabResponses"],
  ["EXPIRED", "tabExpired"],
  ["CLOSED", "tabClosed"],
] as const;

export default function BuyerRequirements() {
  const t = useTranslations("buyer.requirements");
  const [filter, setFilter] = useState<string>("ALL");
  const [searchInput, setSearchInput] = useState("");
  const [query, setQuery] = useState("");
  const [sort, setSort] = useState("NEWEST");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState<BuyerRequirementPageDto | null>(null);
  const [performance, setPerformance] = useState<BuyerRequirementPerformanceDto | null>(null);
  const [responses, setResponses] = useState<BuyerRequirementInquiryDto[]>([]);
  const [listLoading, setListLoading] = useState(true);
  const [auxLoading, setAuxLoading] = useState(true);
  const [listError, setListError] = useState<string | null>(null);
  const [auxError, setAuxError] = useState<string | null>(null);

  const loadList = useCallback(async () => {
    setListLoading(true);
    setListError(null);
    try {
      setResult(await searchBuyerRequirements({ q: query, status: filter, sort, page, size: 10 }));
    } catch (error) {
      setListError(error instanceof Error ? error.message : t("retry"));
    } finally {
      setListLoading(false);
    }
  }, [filter, page, query, sort, t]);

  const loadSummary = useCallback(async () => {
    setAuxLoading(true);
    setAuxError(null);
    try {
      const [stats, inquiries] = await Promise.all([
        fetchBuyerRequirementPerformance(),
        fetchBuyerRequirementInquiries(),
      ]);
      setPerformance(stats);
      setResponses(inquiries.filter((item) => item.requirementId !== null));
    } catch (error) {
      setAuxError(error instanceof Error ? error.message : t("retry"));
    } finally {
      setAuxLoading(false);
    }
  }, [t]);

  useEffect(() => {
    void Promise.resolve().then(() => loadList());
  }, [loadList]);

  useEffect(() => {
    void Promise.resolve().then(() => loadSummary());
  }, [loadSummary]);

  const submitSearch = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setPage(0);
    setQuery(searchInput.trim());
  };

  const updateResponse = (updated: BuyerRequirementInquiryDto) => {
    setResponses((current) =>
      current.map((response) =>
        response.inquiryId === updated.inquiryId ? updated : response
      )
    );
  };

  const requirements = result?.items ?? [];
  const filteredResponses = responses.filter((response) =>
    filter === "RESPONSES" || filter === "ALL" ? true : response.requirementId !== null
  );

  return (
    <main className="mx-auto max-w-[1440px] space-y-8 p-4 sm:p-6 lg:p-8">
      <section id="all" className="scroll-mt-24 space-y-5">
        <BuyerSectionHeader
          eyebrow={t("eyebrow")}
          title={t("heading")}
          subtitle={t("subtitle")}
          action={
            <BuyerButton href="/buyer/requirements/create" size="sm">
              <Plus className="h-4 w-4" />
              {t("newRequirement")}
            </BuyerButton>
          }
        />

        <div className="flex flex-wrap gap-2" role="tablist" aria-label={t("heading")}>
          {FILTERS.map(([value, key]) => (
            <button
              key={value}
              type="button"
              role="tab"
              aria-selected={filter === value}
              onClick={() => {
                setFilter(value);
                setPage(0);
              }}
              className={`min-h-9 rounded-full border px-3.5 text-xs font-semibold transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${
                filter === value
                  ? "border-[#174B35] bg-[#174B35] text-white"
                  : "border-[#E5EAE5] bg-white text-[#475569] hover:border-[#168653]/50"
              }`}
            >
              {t(key)}
            </button>
          ))}
        </div>

        <form
          onSubmit={submitSearch}
          className="grid gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:grid-cols-[1fr_auto]"
        >
          <label className="relative">
            <span className="sr-only">{t("searchPlaceholder")}</span>
            <Search className="absolute left-3 top-3 h-4 w-4 text-[#64748B]" aria-hidden="true" />
            <input
              value={searchInput}
              onChange={(event) => setSearchInput(event.target.value)}
              placeholder={t("searchPlaceholder")}
              className="h-10 w-full rounded-xl border border-[#E5EAE5] bg-white pl-9 pr-3 text-sm text-[#1E2933] outline-none focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF]"
            />
          </label>
          <div className="flex gap-2">
            <label className="sr-only" htmlFor="requirement-sort">{t("sortNewest")}</label>
            <select
              id="requirement-sort"
              value={sort}
              onChange={(event) => {
                setSort(event.target.value);
                setPage(0);
              }}
              className="h-10 min-w-36 rounded-xl border border-[#E5EAE5] bg-white px-3 text-xs text-[#475569]"
            >
              <option value="NEWEST">{t("sortNewest")}</option>
              <option value="OLDEST">{t("sortOldest")}</option>
              <option value="DELIVERY_SOON">{t("sortDeliverySoon")}</option>
              <option value="QUANTITY_HIGH">{t("sortQuantityHigh")}</option>
            </select>
            <BuyerButton type="submit" size="sm" className="shrink-0">
              <Search className="h-4 w-4" />
              {t("searchAction")}
            </BuyerButton>
          </div>
        </form>

        {listError ? (
          <ErrorPanel message={listError} retryLabel={t("retry")} onRetry={() => void loadList()} />
        ) : listLoading ? (
          <div className="space-y-3" aria-label={t("loading")}>
            {[0, 1, 2].map((item) => (
              <div key={item} className="h-24 animate-pulse rounded-2xl bg-[#E5EAE5]" />
            ))}
          </div>
        ) : requirements.length === 0 ? (
          <BuyerEmptyState
            icon={ClipboardList}
            title={t("noRequirementsTitle")}
            description={t("noRequirementsDescription")}
            action={
              <BuyerButton href="/buyer/requirements/create" size="sm">
                <Plus className="h-4 w-4" />
                {t("newRequirement")}
              </BuyerButton>
            }
          />
        ) : (
          <>
            <div className="hidden overflow-hidden rounded-2xl border border-[#E5EAE5] bg-white md:block">
              <div className="overflow-x-auto">
                <table className="w-full min-w-[980px] text-left text-xs">
                  <thead className="bg-[#F6F8F5] text-[10px] uppercase tracking-wide text-[#64748B]">
                    <tr>
                      <th className="px-4 py-3">{t("crop")}</th>
                      <th className="px-4 py-3">{t("quantity")}</th>
                      <th className="px-4 py-3">{t("quality")}</th>
                      <th className="px-4 py-3">{t("price")}</th>
                      <th className="px-4 py-3">{t("location")}</th>
                      <th className="px-4 py-3">{t("deliveryDate")}</th>
                      <th className="px-4 py-3">{t("responseCount")}</th>
                      <th className="px-4 py-3">{t("status")}</th>
                      <th className="px-4 py-3">{t("actions")}</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#E5EAE5]">
                    {requirements.map((item) => (
                      <RequirementRow key={item.id} item={item} t={t} />
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
            <div className="grid gap-3 md:hidden">
              {requirements.map((item) => (
                <RequirementCard key={item.id} item={item} t={t} />
              ))}
            </div>
            <div className="flex items-center justify-between gap-3">
              <p className="text-xs text-[#64748B]">
                {result?.totalElements ?? 0} · {result?.totalPages ? `${page + 1} / ${result.totalPages}` : "0"}
              </p>
              <div className="flex gap-2">
                <BuyerButton
                  variant="secondary"
                  size="sm"
                  disabled={page === 0 || listLoading}
                  onClick={() => setPage((current) => Math.max(0, current - 1))}
                >
                  {t("previous")}
                </BuyerButton>
                <BuyerButton
                  variant="secondary"
                  size="sm"
                  disabled={!result || page + 1 >= result.totalPages || listLoading}
                  onClick={() => setPage((current) => current + 1)}
                >
                  {t("next")}
                </BuyerButton>
              </div>
            </div>
          </>
        )}
      </section>

      <section id="responses" className="scroll-mt-24 space-y-4">
        <BuyerSectionHeader
          eyebrow={t("eyebrow")}
          title={t("responsesHeading")}
          subtitle={t("responsesSubtitle")}
          badge={<BuyerStatusBadge status="ACTIVE" label={t("tabResponses")} />}
        />
        {auxError ? (
          <ErrorPanel message={auxError} retryLabel={t("retry")} onRetry={() => void loadSummary()} />
        ) : auxLoading ? (
          <div className="h-36 animate-pulse rounded-2xl bg-[#E5EAE5]" />
        ) : filteredResponses.length === 0 ? (
          <BuyerEmptyState
            icon={Inbox}
            title={t("noResponsesTitle")}
            description={t("noResponsesDescription")}
          />
        ) : (
          <RequirementResponseList responses={filteredResponses} onUpdated={updateResponse} />
        )}
      </section>

      <section id="performance" className="scroll-mt-24 space-y-4">
        <BuyerSectionHeader
          eyebrow={t("eyebrow")}
          title={t("performanceHeading")}
          subtitle={t("performanceSubtitle")}
          badge={<BarChart3 className="h-5 w-5 text-[#168653]" />}
        />
        {auxError ? (
          <ErrorPanel message={auxError} retryLabel={t("retry")} onRetry={() => void loadSummary()} />
        ) : auxLoading || !performance ? (
          <div className="h-32 animate-pulse rounded-2xl bg-[#E5EAE5]" />
        ) : (
          <>
            <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
              <PerformanceCard icon={ClipboardList} label={t("total")} value={performance.totalRequirements} />
              <PerformanceCard icon={Sprout} label={t("active")} value={performance.activeRequirements} />
              <PerformanceCard icon={Inbox} label={t("totalResponses")} value={performance.responsesReceived} />
              <PerformanceCard icon={BarChart3} label={t("suitable")} value={performance.requirementsWithSuitableMatches} />
              <PerformanceCard icon={Search} label={t("unmatched")} value={performance.unmatchedRequirements} />
              <PerformanceCard icon={RefreshCw} label={t("closedExpired")} value={performance.closedOrExpiredRequirements} />
            </div>
            <div className="rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:p-5">
              <h3 className="text-sm font-bold text-[#174B35]">{t("performanceRows")}</h3>
              {performance.requirements.length === 0 ? (
                <p className="mt-3 text-xs text-[#64748B]">{t("noRequirementsDescription")}</p>
              ) : (
                <div className="mt-3 divide-y divide-[#E5EAE5]">
                  {performance.requirements.map((row) => (
                    <a
                      key={row.requirementId}
                      href={`/buyer/requirements/${row.requirementId}`}
                      className="flex flex-wrap items-center justify-between gap-2 py-3 text-xs hover:text-[#168653]"
                    >
                      <span className="font-semibold text-[#174B35]">
                        #{row.requirementId} · {row.cropName ?? t("notAvailable")}
                      </span>
                      <span className="flex flex-wrap items-center gap-3 text-[#64748B]">
                        <BuyerStatusBadge status={row.status} />
                        <span>{row.responsesReceived} {t("responseCount").toLowerCase()}</span>
                        <span>{row.suitableMatches} {t("matchReasons").toLowerCase()}</span>
                      </span>
                    </a>
                  ))}
                </div>
              )}
            </div>
          </>
        )}
        <p className="rounded-xl bg-[#F6F8F5] p-3 text-xs leading-5 text-[#475569]">{t("ruleBasedNote")}</p>
        <p className="text-xs text-[#64748B]">{t("fpoNote")}</p>
      </section>
    </main>
  );
}

function RequirementRow({
  item,
  t,
}: {
  item: BuyerRequirementItemDto;
  t: (key: string, values?: Record<string, string | number>) => string;
}) {
  return (
    <tr>
      <td className="px-4 py-3">
        <a href={`/buyer/requirements/${item.id}`} className="font-semibold text-[#174B35] hover:underline">
          {item.cropName ?? t("notAvailable")}
        </a>
        <p className="mt-1 text-[10px] text-[#64748B]">#{item.id}{item.variety ? ` · ${item.variety}` : ""}</p>
      </td>
      <td className="px-4 py-3">{item.requestedQuantity ?? "—"} {item.unit ?? ""}</td>
      <td className="px-4 py-3">{item.minQuality ?? "—"}{item.maxQuality ? ` – ${item.maxQuality}` : ""}</td>
      <td className="px-4 py-3">{priceLabel(item)}</td>
      <td className="px-4 py-3">{item.deliveryLocation ?? "—"}</td>
      <td className="px-4 py-3">{item.requiredBy ?? "—"}</td>
      <td className="px-4 py-3">{item.responsesReceived}</td>
      <td className="px-4 py-3"><BuyerStatusBadge status={item.status} /></td>
      <td className="px-4 py-3">
        <BuyerButton href={`/buyer/requirements/${item.id}`} variant="secondary" size="sm">
          {t("viewDetails")}
        </BuyerButton>
      </td>
    </tr>
  );
}

function RequirementCard({
  item,
  t,
}: {
  item: BuyerRequirementItemDto;
  t: (key: string, values?: Record<string, string | number>) => string;
}) {
  return (
    <article className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
      <div className="flex items-start justify-between gap-2">
        <div>
          <p className="text-[10px] font-semibold uppercase tracking-wide text-[#64748B]">#{item.id}</p>
          <h3 className="mt-1 font-bold text-[#174B35]">
            {item.cropName ?? t("notAvailable")}{item.variety ? ` · ${item.variety}` : ""}
          </h3>
        </div>
        <BuyerStatusBadge status={item.status} />
      </div>
      <dl className="grid grid-cols-2 gap-3 text-xs">
        <Metric label={t("quantity")} value={`${item.requestedQuantity ?? "—"} ${item.unit ?? ""}`} />
        <Metric label={t("quality")} value={`${item.minQuality ?? "—"}${item.maxQuality ? ` – ${item.maxQuality}` : ""}`} />
        <Metric label={t("price")} value={priceLabel(item)} />
        <Metric label={t("deliveryDate")} value={item.requiredBy ?? "—"} />
      </dl>
      <p className="text-xs text-[#64748B]">{item.deliveryLocation ?? t("notAvailable")} · {item.responsesReceived} {t("responseCount").toLowerCase()}</p>
      <BuyerButton href={`/buyer/requirements/${item.id}`} variant="secondary" size="sm" className="w-full">
        {t("viewDetails")}
      </BuyerButton>
    </article>
  );
}

function PerformanceCard({
  icon: Icon,
  label,
  value,
}: {
  icon: LucideIcon;
  label: string;
  value: number;
}) {
  return (
    <div className="flex items-center gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
      <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#168653]">
        <Icon className="h-5 w-5" />
      </span>
      <div>
        <p className="text-xl font-bold text-[#174B35]">{value}</p>
        <p className="text-[11px] text-[#64748B]">{label}</p>
      </div>
    </div>
  );
}

function Metric({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-xl bg-[#F6F8F5] p-2.5">
      <p className="text-[10px] font-semibold uppercase tracking-wide text-[#64748B]">{label}</p>
      <p className="mt-1 font-semibold text-[#174B35]">{value}</p>
    </div>
  );
}

function ErrorPanel({
  message,
  retryLabel,
  onRetry,
}: {
  message: string;
  retryLabel: string;
  onRetry: () => void;
}) {
  return (
    <div role="alert" className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-rose-200 bg-rose-50 p-4 text-sm text-rose-800">
      <span>{message}</span>
      <BuyerButton variant="secondary" size="sm" onClick={onRetry}>{retryLabel}</BuyerButton>
    </div>
  );
}

function priceLabel(item: BuyerRequirementItemDto): string {
  const minimum = item.targetPriceMinPerUnit;
  const maximum = item.targetPriceMaxPerUnit;
  if (minimum !== null && maximum !== null) return `₹${minimum}–₹${maximum} / ${item.unit ?? ""}`;
  if (minimum !== null) return `₹${minimum}+ / ${item.unit ?? ""}`;
  if (maximum !== null) return `up to ₹${maximum} / ${item.unit ?? ""}`;
  if (item.targetPricePerUnit !== null) return `₹${item.targetPricePerUnit} / ${item.unit ?? ""}`;
  return "—";
}
