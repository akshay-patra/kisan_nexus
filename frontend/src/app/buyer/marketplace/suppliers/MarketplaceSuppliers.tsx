"use client";

import { useCallback, useEffect, useState } from "react";
import type { FormEvent } from "react";
import { BadgeCheck, MapPin, Search, Sprout, Star } from "lucide-react";
import { BuyerButton, BuyerEmptyState, BuyerErrorState, BuyerSectionHeader, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import { fetchMarketplaceSuppliers, type MarketplaceSupplierDto } from "@/lib/buyerPortalApi";
import { addBuyerPreferredSupplier, listBuyerPreferredSuppliers } from "@/lib/buyerStage9Api";
import { isBuyerRouteVisible } from "@/lib/mvpVisibility";

export default function MarketplaceSuppliers() {
  const [items, setItems] = useState<MarketplaceSupplierDto[]>([]);
  const [q, setQ] = useState("");
  const [crop, setCrop] = useState("");
  const [district, setDistrict] = useState("");
  const [state, setState] = useState("");
  const [verifiedOnly, setVerifiedOnly] = useState(false);
  const [page, setPage] = useState(0);
  const [total, setTotal] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [preferredIds, setPreferredIds] = useState<Set<number>>(new Set());
  const [savingId, setSavingId] = useState<number | null>(null);

  const load = useCallback(async (nextPage: number, filters: { q?: string; crop?: string; district?: string; state?: string; verifiedOnly?: boolean }) => {
    setLoading(true);
    setError(null);
    try {
      const result = await fetchMarketplaceSuppliers({ ...filters, page: nextPage, size: 12 });
      setItems(result.content);
      setPage(result.page);
      setTotal(result.totalElements);
      setTotalPages(result.totalPages);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load suppliers.");
    } finally {
      setLoading(false);
    }
  }, []);

  const reload = (nextPage: number, filters: { q?: string; crop?: string; district?: string; state?: string; verifiedOnly?: boolean }) => {
    void load(nextPage, filters);
  };

  useEffect(() => {
    let active = true;
    fetchMarketplaceSuppliers({ page: 0, size: 12 })
      .then((result) => {
        if (!active) return;
        setItems(result.content);
        setPage(result.page);
        setTotal(result.totalElements);
        setTotalPages(result.totalPages);
      })
      .catch((err: unknown) => {
        if (active) setError(err instanceof Error ? err.message : "Unable to load suppliers.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    void listBuyerPreferredSuppliers()
      .then((saved) => {
        if (active) setPreferredIds(new Set(saved.map((item) => item.supplierId)));
      })
      .catch((err: unknown) => {
        if (active) setError(err instanceof Error ? err.message : "Unable to load preferred suppliers.");
      });
    return () => {
      active = false;
    };
  }, []);

  async function saveSupplier(supplierId: number) {
    setSavingId(supplierId);
    setError(null);
    try {
      await addBuyerPreferredSupplier(supplierId);
      setPreferredIds((current) => new Set(current).add(supplierId));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to save supplier.");
    } finally {
      setSavingId(null);
    }
  }

  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    reload(0, { q: q.trim() || undefined, crop: crop.trim() || undefined, district: district.trim() || undefined, state: state.trim() || undefined, verifiedOnly });
  };

  const canMessageSupplier = isBuyerRouteVisible("/buyer/messages");

  // Commented by agent, reason: Hide contextual Message supplier CTA when /buyer/messages is disabled under DEMO_MVP_MODE
  // <BuyerButton href={`/buyer/messages?farmerId=${supplier.id}`} variant="secondary" size="sm">Message supplier</BuyerButton>
  // End commented by agent
  return (
    <div className="mx-auto max-w-360 space-y-5 p-4 sm:p-6 lg:p-8">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <BuyerSectionHeader eyebrow="Buyer marketplace" title="Browse farmers" subtitle="Supplier cards and listing counts use currently available farmer supplies only." />
        <BuyerButton href="/buyer/marketplace" variant="secondary" size="sm">Browse products</BuyerButton>
      </div>
      <form onSubmit={submit} className="grid gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:grid-cols-2 lg:grid-cols-5">
        <label className="relative lg:col-span-2"><span className="sr-only">Supplier name</span><Search className="absolute left-3 top-3 h-4 w-4 text-[#64748B]" /><input value={q} onChange={(event) => setQ(event.target.value)} placeholder="Supplier name" className="h-10 w-full rounded-xl border border-[#E5EAE5] pl-9 pr-3 text-sm" /></label>
        <input value={crop} onChange={(event) => setCrop(event.target.value)} placeholder="Available crop" aria-label="Available crop" className="h-10 rounded-xl border border-[#E5EAE5] px-3 text-sm" />
        <input value={district} onChange={(event) => setDistrict(event.target.value)} placeholder="District" aria-label="District" className="h-10 rounded-xl border border-[#E5EAE5] px-3 text-sm" />
        <input value={state} onChange={(event) => setState(event.target.value)} placeholder="State" aria-label="State" className="h-10 rounded-xl border border-[#E5EAE5] px-3 text-sm" />
        <label className="flex items-center gap-2 text-xs text-[#475569]"><input type="checkbox" checked={verifiedOnly} onChange={(event) => setVerifiedOnly(event.target.checked)} className="accent-[#168653]" />Verified farmer accounts only</label>
        <BuyerButton type="submit" variant="primary" size="sm"><Search className="h-4 w-4" />Search suppliers</BuyerButton>
      </form>
      {error && <BuyerErrorState message={error} retryLabel="Retry" onRetry={() => reload(page, { q, crop, district, state, verifiedOnly })} />}
      {loading ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{[0, 1, 2].map((item) => <div key={item} className="h-48 animate-pulse rounded-2xl bg-[#E5EAE5]" />)}</div>
      ) : items.length === 0 ? (
        <BuyerEmptyState icon={Sprout} title="No suppliers found" description="Try another name, crop or location." />
      ) : (
        <>
          <p className="text-xs text-[#64748B]">{total} suppliers with available listings</p>
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {items.map((supplier) => (
              <article key={supplier.id} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-5">
                <div className="flex items-start justify-between gap-2"><div><p className="text-[11px] font-bold uppercase tracking-wide text-[#168653]">Farmer supplier</p><h2 className="mt-1 text-lg font-bold text-[#174B35]">{supplier.name}</h2></div><BuyerStatusBadge status={supplier.verificationStatus} label={supplier.verificationStatus === "VERIFIED" ? "Verified account" : "Not verified"} /></div>
                {supplier.approximateLocation && <p className="flex items-center gap-1 text-sm text-[#64748B]"><MapPin className="h-4 w-4 text-[#168653]" />{supplier.approximateLocation}</p>}
                <p className="flex items-center gap-2 text-xs text-[#475569]"><BadgeCheck className="h-4 w-4 text-[#168653]" />{supplier.availableListingCount} active available listings</p>
                <div className="flex flex-wrap gap-1.5">{supplier.availableCrops.map((name) => <span key={name} className="rounded-full bg-[#EAF7EF] px-2.5 py-1 text-[11px] font-medium text-[#174B35]">{name}</span>)}</div>
                <div className="grid gap-2 sm:grid-cols-2">
                  <BuyerButton href={`/buyer/marketplace?supplierId=${supplier.id}`} variant="secondary" size="sm">View listings</BuyerButton>
                  {canMessageSupplier && (
                    <BuyerButton href={`/buyer/messages?farmerId=${supplier.id}`} variant="secondary" size="sm">Message supplier</BuyerButton>
                  )}
                  <BuyerButton type="button" variant="primary" size="sm" disabled={preferredIds.has(supplier.id) || savingId === supplier.id} onClick={() => void saveSupplier(supplier.id)} className="sm:col-span-2">
                    <Star className="h-4 w-4" />{preferredIds.has(supplier.id) ? "Preferred supplier" : "Save supplier"}
                  </BuyerButton>
                </div>
              </article>
            ))}
          </div>
          {totalPages > 1 && <div className="flex items-center justify-between"><BuyerButton variant="secondary" size="sm" disabled={page === 0 || loading} onClick={() => reload(page - 1, { q, crop, district, state, verifiedOnly })}>Previous</BuyerButton><span className="text-xs text-[#64748B]">Page {page + 1} of {totalPages}</span><BuyerButton variant="secondary" size="sm" disabled={page + 1 >= totalPages || loading} onClick={() => reload(page + 1, { q, crop, district, state, verifiedOnly })}>Next</BuyerButton></div>}
        </>
      )}
      <p className="text-xs text-[#64748B]">Only farmer supply listings are currently connected to the marketplace. FPO supply discovery and route-distance estimates are not available in this data model.</p>
    </div>
  );
}
