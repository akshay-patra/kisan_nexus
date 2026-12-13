"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import Link from "next/link";
import {
  ChevronDown,
  MapPin,
  Package,
  Search,
  ShoppingCart,
  SlidersHorizontal,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { formatInr } from "@/components/farmer/FinanceUi";
import {
  fetchMarketplaceSupplies,
  type PublicSupplySummaryDto,
} from "@/lib/buyerPortalApi";
import {
  BuyerButton,
  BuyerEmptyState,
  BuyerErrorState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";
import { BuyerSupplyThumbnail } from "@/components/buyer/BuyerCharts";

export default function BuyerMarketplace() {
  const { formatDate, translateCategory, translateProduce, translateQuality } = useI18n();
  const t = useTranslations("buyer.marketplace");
  const tCommon = useTranslations("common");

  const [items, setItems] = useState<PublicSupplySummaryDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [category, setCategory] = useState("All");
  const [sortBy, setSortBy] = useState("price");
  const [highlightId, setHighlightId] = useState<number | null>(null);
  const [expandedId, setExpandedId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await fetchMarketplaceSupplies();
      setItems(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load marketplace listings");
    } finally {
      setLoading(false);
    }
  }, []);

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
    let cancelled = false;
    void Promise.resolve().then(() => {
      if (cancelled) return;
      const params = new URLSearchParams(window.location.search);
      const q = params.get("q");
      if (q) setSearch(q);
      const listingId = params.get("listingId");
      if (listingId) {
        const parsed = Number(listingId);
        if (!Number.isNaN(parsed)) setHighlightId(parsed);
      }
      void load();
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  useEffect(() => {
    if (loading || highlightId == null) return;
    const el = document.getElementById(`marketplace-listing-${highlightId}`);
    if (el) {
      el.scrollIntoView({ behavior: "smooth", block: "center" });
    }
  }, [loading, highlightId, items]);

  const categories = useMemo(() => {
    const unique = Array.from(new Set(items.map((i) => i.productCategory).filter(Boolean)));
    return ["All", ...unique];
  }, [items]);

  const filtered = useMemo(() => {
    const query = search.trim().toLowerCase();
    const list = items.filter((item) => {
      const matchesSearch =
        !query ||
        item.productName.toLowerCase().includes(query) ||
        translateProduce(item.productName).toLowerCase().includes(query) ||
        (item.location ?? "").toLowerCase().includes(query);
      const matchesCategory = category === "All" || item.productCategory === category;
      // A deep-linked listing stays visible even if filters would hide it.
      const isHighlighted = item.id === highlightId;
      return isHighlighted || (matchesSearch && matchesCategory);
    });
    return [...list].sort((a, b) => {
      if (sortBy === "quantity") return b.unreservedQuantity - a.unreservedQuantity;
      return a.expectedPricePerUnit - b.expectedPricePerUnit;
    });
  }, [items, search, category, sortBy, highlightId, translateProduce]);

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
              {t("heading")}
            </h1>
            <p className="mt-1 max-w-2xl text-sm text-[#64748B]">{t("subtitle")}</p>
          </div>
          <BuyerButton href="/buyer/requirements/create" variant="primary" size="md">
            <ShoppingCart className="h-4 w-4" />
            {t("createRequirement")}
          </BuyerButton>
        </div>
      </section>

      {error && (
        <BuyerErrorState
          message={error}
          retryLabel={tCommon("actions.loading")}
          onRetry={() => void load()}
        />
      )}

      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4">
        <div className="flex flex-col gap-3 lg:flex-row lg:items-center">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
            <input
              type="search"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder={t("searchPlaceholder")}
              className="h-10.5 w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] pl-9 pr-3 text-sm text-[#1E2933] placeholder:text-[#64748B] focus:border-[#168653] focus:bg-white focus:outline-none"
            />
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <SlidersHorizontal className="h-4 w-4 text-[#64748B]" />
            {categories.map((item) => (
              <button
                key={item}
                type="button"
                onClick={() => setCategory(item)}
                className={`rounded-lg px-3 py-2 text-xs font-semibold transition-colors ${
                  category === item
                    ? "bg-[#174B35] text-white"
                    : "border border-[#E5EAE5] bg-[#F6F8F5] text-[#64748B] hover:text-[#174B35]"
                }`}
              >
                {item === "All" ? translateCategory(item) : translateCategory(item)}
              </button>
            ))}
            <div className="relative">
              <select
                value={sortBy}
                onChange={(e) => setSortBy(e.target.value)}
                aria-label={t("resultsTitle")}
                className="h-10 appearance-none rounded-xl border border-[#E5EAE5] bg-white pl-3 pr-9 text-xs font-semibold text-[#1E2933] outline-none focus:border-[#168653]"
              >
                <option value="price">{t("sort.lowestPrice")}</option>
                <option value="quantity">{t("sort.highestQuantity")}</option>
              </select>
              <ChevronDown className="pointer-events-none absolute right-2.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
            </div>
          </div>
        </div>

        <BuyerSectionHeader
          title={t("resultsTitle")}
          subtitle={t("listingsAvailable", { count: String(filtered.length) })}
        />

        {loading ? (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {[0, 1, 2].map((i) => (
              <div key={i} className="h-72 animate-pulse rounded-2xl bg-[#F6F8F5]" />
            ))}
          </div>
        ) : filtered.length === 0 ? (
          <BuyerEmptyState
            icon={Package}
            title={t("emptyTitle")}
            description={t("emptySubtitle")}
          />
        ) : (
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {filtered.map((item) => {
              const highlighted = item.id === highlightId;
              const expanded = expandedId === item.id;
              return (
                <article
                  key={item.id}
                  id={`marketplace-listing-${item.id}`}
                  className={`flex scroll-mt-32 flex-col justify-between gap-3 rounded-2xl border bg-[#F6F8F5]/45 p-4 transition-colors hover:border-[#168653]/40 hover:bg-white ${
                    highlighted
                      ? "border-[#168653] ring-2 ring-[#168653]/30"
                      : "border-[#E5EAE5]"
                  }`}
                >
                  <div className="space-y-3">
                    <BuyerSupplyThumbnail
                      imageUrl={`/api/marketplace/supply/${item.id}/image`}
                      alt={item.productName}
                    />

                    <div className="flex items-start justify-between gap-2">
                      <div className="min-w-0">
                        <h3 className="truncate text-sm font-bold text-[#174B35]">
                          {translateProduce(item.productName)}
                        </h3>
                        <p className="truncate text-xs text-[#64748B]">
                          {translateCategory(item.productCategory)}
                        </p>
                      </div>
                      <BuyerStatusBadge status={item.status} />
                    </div>

                    <div className="grid grid-cols-2 gap-2 rounded-xl border border-[#E5EAE5] bg-white p-2.5 text-xs">
                      <div>
                        <p className="text-[#64748B]">{t("cardAvailable")}</p>
                        <p className="font-bold text-[#1E2933]">
                          {item.unreservedQuantity} {item.unit}
                        </p>
                      </div>
                      <div>
                        <p className="text-[#64748B]">{t("cardPrice")}</p>
                        <p className="font-bold text-[#168653]">
                          {formatInr(item.expectedPricePerUnit)}/{item.unit}
                        </p>
                      </div>
                    </div>

                    <div className="space-y-1 text-xs text-[#64748B]">
                      {item.location && (
                        <p className="flex items-center gap-1 truncate">
                          <MapPin className="h-3.5 w-3.5 shrink-0 text-[#168653]" />
                          <span className="truncate">
                            {t("cardLocation")}: {item.location}
                          </span>
                        </p>
                      )}
                      <p>
                        {t("cardQuality")}: {translateQuality(item.quality)}
                      </p>
                    </div>

                    {expanded && (
                      <div className="space-y-1 rounded-xl border border-[#E5EAE5] bg-white p-3 text-xs text-[#64748B]">
                        <p>
                          Listing #{item.id} · Product #{item.productId}
                        </p>
                        <p>
                          {translateCategory(item.productCategory)} ·{" "}
                          {translateQuality(item.quality)}
                        </p>
                        <p>
                          {tCommon("fields.status")}: {item.status.replaceAll("_", " ")}
                        </p>
                        <p>
                          {tCommon("fields.availability")}: {formatDate(item.availableFrom)}
                        </p>
                      </div>
                    )}
                  </div>

                  <BuyerButton
                    variant="secondary"
                    size="sm"
                    className="w-full"
                    aria-expanded={expanded}
                    onClick={() => setExpandedId(expanded ? null : item.id)}
                  >
                    {tCommon("actions.details")}
                    <ChevronDown
                      className={`h-4 w-4 transition-transform ${expanded ? "rotate-180" : ""}`}
                    />
                  </BuyerButton>
                </article>
              );
            })}
          </div>
        )}

        <p className="text-[11px] text-[#64748B]">
          <Link href="/buyer/dashboard" className="font-semibold text-[#168653] hover:underline">
            {tCommon("actions.viewAllArrow")}
          </Link>
        </p>
      </section>
    </div>
  );
}
