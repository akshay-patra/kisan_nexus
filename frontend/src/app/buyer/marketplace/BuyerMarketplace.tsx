"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import type { FormEvent } from "react";
import {
  Bookmark,
  Check,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  MapPin,
  Package,
  Search,
  ShoppingCart,
  SlidersHorizontal,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { formatInr } from "@/components/farmer/FinanceUi";
import {
  fetchMarketplaceCategories,
  fetchMarketplaceSupplies,
  saveMarketplaceSupply,
  type MarketplaceFilters,
  type MarketplaceSupplyDto,
} from "@/lib/buyerPortalApi";
import {
  BuyerButton,
  BuyerEmptyState,
  BuyerErrorState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";
import { BuyerSupplyThumbnail } from "@/components/buyer/BuyerCharts";

interface BuyerMarketplaceProps {
  verifiedOnly?: boolean;
  initialSearchParams?: BuyerMarketplaceSearchParams;
}

export interface BuyerMarketplaceSearchParams {
  [key: string]: string | string[] | undefined;
}

function firstSearchParam(value: string | string[] | undefined): string {
  return Array.isArray(value) ? value[0] ?? "" : value ?? "";
}

export default function BuyerMarketplace({
  verifiedOnly = false,
  initialSearchParams = {},
}: BuyerMarketplaceProps) {
  const { formatDate, translateCategory, translateProduce, translateQuality } = useI18n();
  const t = useTranslations("buyer.marketplace");
  const tCommon = useTranslations("common");
  const initialQuery = firstSearchParam(initialSearchParams.q);
  const initialCategory = firstSearchParam(initialSearchParams.category);
  const initialSupplierId = Number(firstSearchParam(initialSearchParams.supplierId));
  const initialEvidenceAccepted = firstSearchParam(initialSearchParams.evidenceAccepted) === "true";
  const initialListingId = Number(firstSearchParam(initialSearchParams.listingId));
  const initialFilters = useMemo<MarketplaceFilters>(() => ({
    q: initialQuery || undefined,
    category: initialCategory || undefined,
    supplierId: Number.isFinite(initialSupplierId) && initialSupplierId > 0 ? initialSupplierId : undefined,
    evidenceAccepted: verifiedOnly || initialEvidenceAccepted ? true : undefined,
  }), [initialCategory, initialEvidenceAccepted, initialQuery, initialSupplierId, verifiedOnly]);

  const [items, setItems] = useState<MarketplaceSupplyDto[]>([]);
  const [categories, setCategories] = useState<string[]>([]);
  const [total, setTotal] = useState(0);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);
  const [savedIds, setSavedIds] = useState<Set<number>>(new Set());
  const [savingId, setSavingId] = useState<number | null>(null);
  const [comparisonIds, setComparisonIds] = useState<Set<number>>(new Set());
  const [filters, setFilters] = useState<MarketplaceFilters>(initialFilters);
  const [form, setForm] = useState(() => ({
    q: initialQuery,
    category: initialCategory,
    variety: "",
    minPrice: "",
    maxPrice: "",
    minQuantity: "",
    maxQuantity: "",
    district: "",
    state: "",
    harvestFrom: "",
    harvestTo: "",
    availableFrom: "",
    availableTo: "",
    sort: "recent" as NonNullable<MarketplaceFilters["sort"]>,
    cameraEvidence: false,
    locationEvidence: false,
    physicallyInspected: false,
    farmerVerified: false,
  }));
  const [highlightId] = useState<number | null>(
    Number.isFinite(initialListingId) && initialListingId > 0 ? initialListingId : null
  );

  const fetchPage = useCallback((nextPage: number, nextFilters: MarketplaceFilters) =>
    Promise.all([
      fetchMarketplaceSupplies({ ...nextFilters, page: nextPage, size: 12 }),
      fetchMarketplaceCategories(),
    ]), []);

  const applyPage = useCallback((result: Awaited<ReturnType<typeof fetchMarketplaceSupplies>>, categoryList: string[]) => {
    setItems(result.content);
    setPage(result.page);
    setTotalPages(result.totalPages);
    setTotal(result.totalElements);
    setCategories(categoryList);
  }, []);

  const load = useCallback(async (nextPage: number, nextFilters: MarketplaceFilters) => {
    setLoading(true);
    setError(null);
    setComparisonIds(new Set());
    try {
      const [result, categoryList] = await fetchPage(nextPage, nextFilters);
      applyPage(result, categoryList);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load marketplace listings");
    } finally {
      setLoading(false);
    }
  }, [applyPage, fetchPage]);

  // Commented by agent, reason: Defer URL query param hydration inside async microtask to satisfy react-hooks/set-state-in-effect without hydration mismatch
  // useEffect(() => {
  //   const params = new URLSearchParams(window.location.search);
  //   const q = params.get("q");
  //   if (q) setSearch(q);
  //   const listingId = params.get("listingId");
  //   if (listingId) {
  //     const parsed = Number(listingId);
  //     if (!Number.isNaN(parsed)) setHighlightId(parsed);
  //   }
  //   void load();
  // }, [load]);
  // End commented by agent
  useEffect(() => {
    let active = true;
    fetchPage(0, filters)
      .then(([result, categoryList]) => {
        if (active) applyPage(result, categoryList);
      })
      .catch((err: unknown) => {
        if (active) setError(err instanceof Error ? err.message : "Unable to load marketplace listings");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [applyPage, fetchPage, filters]);

  useEffect(() => {
    if (loading || highlightId == null) return;
    document.getElementById(`marketplace-listing-${highlightId}`)?.scrollIntoView({
      behavior: "smooth",
      block: "center",
    });
  }, [loading, highlightId, items]);

  const compared = useMemo(
    () => items.filter((item) => comparisonIds.has(item.id)),
    [comparisonIds, items]
  );

  const submitFilters = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const next: MarketplaceFilters = {
      q: form.q.trim() || undefined,
      category: form.category || undefined,
      variety: form.variety.trim() || undefined,
      minPrice: form.minPrice || undefined,
      maxPrice: form.maxPrice || undefined,
      minQuantity: form.minQuantity || undefined,
      maxQuantity: form.maxQuantity || undefined,
      district: form.district.trim() || undefined,
      state: form.state.trim() || undefined,
      harvestFrom: form.harvestFrom || undefined,
      harvestTo: form.harvestTo || undefined,
      availableFrom: form.availableFrom || undefined,
      availableTo: form.availableTo || undefined,
      sort: form.sort,
      cameraEvidence: form.cameraEvidence ? true : undefined,
      locationEvidence: form.locationEvidence ? true : undefined,
      physicallyInspected: form.physicallyInspected ? true : undefined,
      farmerVerified: form.farmerVerified ? true : undefined,
      evidenceAccepted: verifiedOnly ? true : undefined,
      supplierId: filters.supplierId,
    };
    setLoading(true);
    setError(null);
    setComparisonIds(new Set());
    setFilters(next);
    setFeedback(null);
  };

  const updateCategory = (category: string) => {
    const nextForm = { ...form, category: category === "All" ? "" : category };
    setForm(nextForm);
    const next = {
      ...filters,
      category: nextForm.category || undefined,
    };
    setLoading(true);
    setError(null);
    setComparisonIds(new Set());
    setFilters(next);
  };

  const reload = (nextPage: number, nextFilters: MarketplaceFilters) => {
    void load(nextPage, nextFilters);
  };

  const toggleComparison = (id: number) => {
    if (!comparisonIds.has(id) && comparisonIds.size >= 3) {
      setFeedback("Compare up to three listings at a time.");
      return;
    }
    const candidate = items.find((item) => item.id === id);
    if (!comparisonIds.has(id) && candidate
      && Array.from(comparisonIds).some((selectedId) =>
        items.find((item) => item.id === selectedId)?.productId !== candidate.productId
      )) {
      setFeedback("Compare suppliers offering the same crop.");
      return;
    }
    setComparisonIds((current) => {
      const next = new Set(current);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const handleSave = async (item: MarketplaceSupplyDto) => {
    setSavingId(item.id);
    setFeedback(null);
    try {
      await saveMarketplaceSupply(item.id);
      setSavedIds((current) => new Set(current).add(item.id));
      setFeedback(`${translateProduce(item.productName)} saved.`);
    } catch (err) {
      setFeedback(err instanceof Error ? err.message : "Unable to save product.");
    } finally {
      setSavingId(null);
    }
  };

  // Commented by agent, reason: Use canonical Tailwind v4 spacing class max-w-360 instead of max-w-[1440px]
  // <div className="mx-auto max-w-[1440px] space-y-6 p-4 sm:p-6 lg:p-8">
  // End commented by agent
  return (
    <div className="mx-auto max-w-360 space-y-6 p-4 sm:p-6 lg:p-8">
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <div className="flex flex-col gap-4 lg:flex-row lg:items-center lg:justify-between">
          <div>
            <p className="text-[11px] font-bold uppercase tracking-[0.08em] text-[#168653]">
              {t("eyebrow")}
            </p>
            <h1 className="mt-1 text-xl font-bold tracking-tight text-[#174B35] sm:text-2xl">
              {verifiedOnly ? "Harvest evidence listings" : t("heading")}
            </h1>
            <p className="mt-1 max-w-2xl text-sm text-[#64748B]">
              {verifiedOnly
                ? "Browse active supplies with accepted listing evidence. Capture or location evidence does not independently prove crop authenticity."
                : "Discover active farmer supply listings using current availability, price, quality and evidence records."}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <BuyerButton href="/buyer/marketplace/suppliers" variant="secondary" size="sm">
              Browse Farmers
            </BuyerButton>
            <BuyerButton href="/buyer/marketplace/saved" variant="secondary" size="sm">
              <Bookmark className="h-4 w-4" />
              Saved Products
            </BuyerButton>
            <BuyerButton href="/buyer/requirements/create" variant="primary" size="md">
              <ShoppingCart className="h-4 w-4" />
              {t("createRequirement")}
            </BuyerButton>
          </div>
        </div>
      </section>

      {error && (
        <BuyerErrorState
          message={error}
          retryLabel={tCommon("actions.loading")}
          onRetry={() => reload(page, filters)}
        />
      )}
      {feedback && (
        <p role="status" className="rounded-xl border border-[#168653]/20 bg-[#EAF7EF] px-4 py-3 text-sm text-[#174B35]">
          {feedback}
        </p>
      )}

      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <form className="space-y-4" onSubmit={submitFilters}>
          <div className="flex flex-col gap-3 lg:flex-row">
            <label className="relative flex-1">
              <span className="sr-only">{t("searchPlaceholder")}</span>
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
              <input
                type="search"
                value={form.q}
                onChange={(event) => setForm({ ...form, q: event.target.value })}
                placeholder={t("searchPlaceholder")}
                className="h-11 w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] pl-9 pr-3 text-sm text-[#1E2933] placeholder:text-[#64748B] focus:border-[#168653] focus:bg-white focus:outline-none"
              />
            </label>
            <div className="relative min-w-48">
              <select
                value={form.sort}
                onChange={(event) => setForm({ ...form, sort: event.target.value as NonNullable<MarketplaceFilters["sort"]> })}
                aria-label="Sort marketplace results"
                className="h-11 w-full appearance-none rounded-xl border border-[#E5EAE5] bg-white pl-3 pr-9 text-sm font-semibold text-[#1E2933] outline-none focus:border-[#168653]"
              >
                <option value="recent">Recently added</option>
                <option value="priceAsc">Price: Low to High</option>
                <option value="priceDesc">Price: High to Low</option>
                <option value="quantityDesc">Quantity available</option>
                <option value="harvestAsc">Harvest date</option>
              </select>
              <ChevronDown className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
            </div>
            <BuyerButton type="submit" variant="primary" size="md">
              <SlidersHorizontal className="h-4 w-4" />
              Search
            </BuyerButton>
          </div>

          <div className="flex flex-wrap gap-2" aria-label="Browse crop categories">
            {["All", ...categories].map((category) => (
              <button
                key={category}
                type="button"
                onClick={() => updateCategory(category)}
                className={`rounded-lg px-3 py-2 text-xs font-semibold transition-colors ${
                  (form.category || "All") === category
                    ? "bg-[#174B35] text-white"
                    : "border border-[#E5EAE5] bg-[#F6F8F5] text-[#64748B] hover:text-[#174B35]"
                }`}
              >
                {translateCategory(category)}
              </button>
            ))}
          </div>

          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <input aria-label="Crop variety" placeholder="Crop variety" value={form.variety}
              onChange={(event) => setForm({ ...form, variety: event.target.value })} className="filter-field" />
            <input aria-label="Minimum price per unit" type="number" min="0" placeholder="Min price / unit" value={form.minPrice}
              onChange={(event) => setForm({ ...form, minPrice: event.target.value })} className="filter-field" />
            <input aria-label="Maximum price per unit" type="number" min="0" placeholder="Max price / unit" value={form.maxPrice}
              onChange={(event) => setForm({ ...form, maxPrice: event.target.value })} className="filter-field" />
            <input aria-label="Minimum available quantity" type="number" min="0" placeholder="Min available quantity" value={form.minQuantity}
              onChange={(event) => setForm({ ...form, minQuantity: event.target.value })} className="filter-field" />
            <input aria-label="Maximum available quantity" type="number" min="0" placeholder="Max available quantity" value={form.maxQuantity}
              onChange={(event) => setForm({ ...form, maxQuantity: event.target.value })} className="filter-field" />
            <input aria-label="District" placeholder="District" value={form.district}
              onChange={(event) => setForm({ ...form, district: event.target.value })} className="filter-field" />
            <input aria-label="State" placeholder="State" value={form.state}
              onChange={(event) => setForm({ ...form, state: event.target.value })} className="filter-field" />
            <label className="filter-date">
              <span>Harvest from</span>
              <input type="date" value={form.harvestFrom} onChange={(event) => setForm({ ...form, harvestFrom: event.target.value })} />
            </label>
            <label className="filter-date">
              <span>Harvest to</span>
              <input type="date" value={form.harvestTo} onChange={(event) => setForm({ ...form, harvestTo: event.target.value })} />
            </label>
            <label className="filter-date">
              <span>Available from</span>
              <input type="date" value={form.availableFrom} onChange={(event) => setForm({ ...form, availableFrom: event.target.value })} />
            </label>
            <label className="filter-date">
              <span>Available by</span>
              <input type="date" value={form.availableTo} onChange={(event) => setForm({ ...form, availableTo: event.target.value })} />
            </label>
          </div>
          <div className="flex flex-wrap gap-x-5 gap-y-2 text-xs text-[#475569]">
            {[
              ["cameraEvidence", "In-app capture evidence recorded"],
              ["locationEvidence", "Location evidence recorded"],
              ["physicallyInspected", "Quality inspection passed"],
              ["farmerVerified", "Farmer account verified"],
            ].map(([field, label]) => (
              <label key={field} className="inline-flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={form[field as keyof typeof form] as boolean}
                  onChange={(event) => setForm({ ...form, [field]: event.target.checked })}
                  className="h-4 w-4 accent-[#168653]"
                />
                {label}
              </label>
            ))}
          </div>
        </form>

        <div id="marketplace-results" className="mt-6 scroll-mt-24 space-y-4">
          <BuyerSectionHeader
            title={t("resultsTitle")}
            subtitle={`${total} active listings · Page ${totalPages === 0 ? 0 : page + 1} of ${totalPages}`}
          />
          {loading ? (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {[0, 1, 2].map((index) => <div key={index} className="h-72 animate-pulse rounded-2xl bg-[#F6F8F5]" />)}
            </div>
          ) : items.length === 0 ? (
            <BuyerEmptyState icon={Package} title={t("emptyTitle")} description={t("emptySubtitle")} />
          ) : (
            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {items.map((item) => {
                const highlighted = item.id === highlightId;
                const isSaved = savedIds.has(item.id);
                const isCompared = comparisonIds.has(item.id);
                return (
                  <article
                    key={item.id}
                    id={`marketplace-listing-${item.id}`}
                    className={`flex scroll-mt-32 flex-col justify-between gap-3 rounded-2xl border bg-[#F6F8F5]/45 p-4 transition-colors hover:border-[#168653]/40 hover:bg-white ${
                      highlighted ? "border-[#168653] ring-2 ring-[#168653]/30" : "border-[#E5EAE5]"
                    }`}
                  >
                    <div className="space-y-3">
                      <BuyerSupplyThumbnail
                        imageUrl={item.hasImage ? `/api/marketplace/supply/${item.id}/image` : null}
                        alt={item.productName}
                      />
                      <div className="flex items-start justify-between gap-2">
                        <div className="min-w-0">
                          <h3 className="truncate text-sm font-bold text-[#174B35]">
                            {translateProduce(item.productName)}{item.variety ? ` · ${item.variety}` : ""}
                          </h3>
                          <p className="truncate text-xs text-[#64748B]">{translateCategory(item.category ?? "Other")}</p>
                        </div>
                        <BuyerStatusBadge status={item.status} label="Available" />
                      </div>
                      <div className="grid grid-cols-2 gap-2 rounded-xl border border-[#E5EAE5] bg-white p-2.5 text-xs">
                        <div>
                          <p className="text-[#64748B]">Available</p>
                          <p className="font-bold text-[#1E2933]">{item.availableQuantity} {item.unit}</p>
                        </div>
                        <div>
                          <p className="text-[#64748B]">Asking price</p>
                          <p className="font-bold text-[#168653]">{formatInr(item.askingPricePerUnit)}/{item.unit}</p>
                        </div>
                      </div>
                      <div className="space-y-1 text-xs text-[#64748B]">
                        <p className="truncate font-medium text-[#1E2933]">{item.supplierName} · Farmer</p>
                        {item.approximateLocation && (
                          <p className="flex items-center gap-1 truncate">
                            <MapPin className="h-3.5 w-3.5 shrink-0 text-[#168653]" />
                            <span className="truncate">{item.approximateLocation}</span>
                          </p>
                        )}
                        <p>Quality: {translateQuality(item.quality)}</p>
                        <p>Harvest: {item.harvestDate ? formatDate(item.harvestDate) : "Not recorded"}</p>
                      </div>
                      <div className="flex flex-wrap gap-1.5">
                        {item.farmerAccountVerified && <BuyerStatusBadge status="VERIFIED" label="Farmer verified" />}
                        {item.evidenceStatus === "EVIDENCE_ACCEPTED" && <BuyerStatusBadge status="ACCEPTED" label="Listing evidence accepted" />}
                        {item.captureEvidenceRecorded && <BuyerStatusBadge status="RECORDED" label="Capture recorded" />}
                        {item.locationEvidenceRecorded && <BuyerStatusBadge status="RECORDED" label="Location recorded" />}
                        {item.physicallyInspected && <BuyerStatusBadge status="PASSED" label="Inspection passed" />}
                      </div>
                    </div>
                    <div className="flex items-center gap-2">
                      <BuyerButton href={`/buyer/marketplace/${item.id}`} variant="secondary" size="sm" className="flex-1">
                        {tCommon("actions.details")}
                      </BuyerButton>
                      <button
                        type="button"
                        aria-label={isSaved ? "Product saved" : "Save product"}
                        title={isSaved ? "Product saved" : "Save product"}
                        disabled={savingId === item.id || isSaved}
                        onClick={() => void handleSave(item)}
                        className="inline-flex h-9 w-10 items-center justify-center rounded-xl border border-[#E5EAE5] bg-white text-[#174B35] disabled:opacity-50"
                      >
                        {isSaved ? <Check className="h-4 w-4" /> : <Bookmark className="h-4 w-4" />}
                      </button>
                      <label className="flex h-9 items-center gap-1 rounded-xl border border-[#E5EAE5] bg-white px-2 text-[11px] text-[#475569]">
                        <input type="checkbox" checked={isCompared} onChange={() => toggleComparison(item.id)} className="accent-[#168653]" />
                        Compare
                      </label>
                    </div>
                  </article>
                );
              })}
            </div>
          )}
          {totalPages > 1 && (
            <div className="flex items-center justify-between border-t border-[#E5EAE5] pt-4">
              <BuyerButton variant="secondary" size="sm" disabled={page === 0 || loading} onClick={() => reload(page - 1, filters)}>
                <ChevronLeft className="h-4 w-4" /> Previous
              </BuyerButton>
              <span className="text-xs text-[#64748B]">Page {page + 1} of {totalPages}</span>
              <BuyerButton variant="secondary" size="sm" disabled={page + 1 >= totalPages || loading} onClick={() => reload(page + 1, filters)}>
                Next <ChevronRight className="h-4 w-4" />
              </BuyerButton>
            </div>
          )}
        </div>
      </section>

      {compared.length > 1 && (
        <section className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white p-5">
          <BuyerSectionHeader title="Supplier comparison" subtitle="Asking prices are not negotiated or market reference prices." />
          <table className="mt-4 min-w-[720px] w-full text-left text-xs">
            <thead className="text-[#64748B]"><tr>
              <th className="p-2">Crop / variety</th><th className="p-2">Supplier</th><th className="p-2">Asking price</th>
              <th className="p-2">Available</th><th className="p-2">Location</th><th className="p-2">Harvest</th><th className="p-2">Evidence</th>
            </tr></thead>
            <tbody>{compared.map((item) => (
              <tr key={item.id} className="border-t border-[#E5EAE5]">
                <td className="p-2 font-semibold">{item.productName}{item.variety ? ` · ${item.variety}` : ""}</td>
                <td className="p-2">{item.supplierName}</td>
                <td className="p-2">{formatInr(item.askingPricePerUnit)}/{item.unit}</td>
                <td className="p-2">{item.availableQuantity} {item.unit}</td>
                <td className="p-2">{item.approximateLocation ?? "Not recorded"}</td>
                <td className="p-2">{item.harvestDate ? formatDate(item.harvestDate) : "Not recorded"}</td>
                <td className="p-2">{item.evidenceStatus.replaceAll("_", " ")}</td>
              </tr>
            ))}</tbody>
          </table>
        </section>
      )}
      <style jsx>{`
        .filter-field {
          min-height: 2.75rem;
          width: 100%;
          border: 1px solid #e5eae5;
          border-radius: 0.75rem;
          background: white;
          padding: 0.65rem 0.75rem;
          font-size: 0.875rem;
          outline: none;
        }
        .filter-field:focus { border-color: #168653; }
        .filter-date {
          display: flex;
          min-height: 2.75rem;
          flex-direction: column;
          justify-content: center;
          gap: 0.125rem;
          border: 1px solid #e5eae5;
          border-radius: 0.75rem;
          padding: 0.25rem 0.75rem;
          color: #64748b;
          font-size: 0.6875rem;
        }
        .filter-date input { color: #1e2933; font-size: 0.8125rem; outline: none; }
      `}</style>
    </div>
  );
}
