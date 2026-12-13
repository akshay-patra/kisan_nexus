"use client";

import { useCallback, useEffect, useState } from "react";
import { Bookmark, MapPin, Package, Trash2 } from "lucide-react";
import { BuyerSupplyThumbnail } from "@/components/buyer/BuyerCharts";
import { BuyerButton, BuyerEmptyState, BuyerErrorState, BuyerSectionHeader, BuyerStatusBadge } from "@/components/buyer/BuyerUi";
import { formatInr } from "@/components/farmer/FinanceUi";
import { useI18n } from "@/i18n/I18nProvider";
import { fetchSavedMarketplaceSupplies, removeSavedMarketplaceSupply, type MarketplaceSupplyDto } from "@/lib/buyerPortalApi";

export default function SavedMarketplaceProducts() {
  const { formatDate, translateProduce } = useI18n();
  const [items, setItems] = useState<MarketplaceSupplyDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [removingId, setRemovingId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setItems(await fetchSavedMarketplaceSupplies());
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to load saved products.");
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let active = true;
    fetchSavedMarketplaceSupplies()
      .then((result) => {
        if (active) setItems(result);
      })
      .catch((err: unknown) => {
        if (active) setError(err instanceof Error ? err.message : "Unable to load saved products.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const remove = async (id: number) => {
    setRemovingId(id);
    setError(null);
    try {
      await removeSavedMarketplaceSupply(id);
      setItems((current) => current.filter((item) => item.id !== id));
    } catch (err) {
      setError(err instanceof Error ? err.message : "Unable to remove saved product.");
    } finally {
      setRemovingId(null);
    }
  };

  return (
    <div className="mx-auto max-w-[1440px] space-y-5 p-4 sm:p-6 lg:p-8">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <BuyerSectionHeader eyebrow="Buyer marketplace" title="Saved products" subtitle="Saved listings belong to your authenticated buyer account." />
        <BuyerButton href="/buyer/marketplace" variant="secondary" size="sm">Browse marketplace</BuyerButton>
      </div>
      {error && <BuyerErrorState message={error} retryLabel="Retry" onRetry={() => void load()} />}
      {loading ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{[0, 1, 2].map((item) => <div key={item} className="h-64 animate-pulse rounded-2xl bg-[#E5EAE5]" />)}</div>
      ) : items.length === 0 ? (
        <BuyerEmptyState icon={Bookmark} title="No saved products" description="Save active supply listings to keep them here." />
      ) : (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {items.map((item) => (
            <article key={item.id} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
              <BuyerSupplyThumbnail imageUrl={item.hasImage ? `/api/marketplace/supply/${item.id}/image` : null} alt={item.productName} />
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h2 className="font-bold text-[#174B35]">{translateProduce(item.productName)}{item.variety ? ` · ${item.variety}` : ""}</h2>
                  <p className="text-xs text-[#64748B]">{item.supplierName}</p>
                </div>
                <BuyerStatusBadge status={item.available ? item.status : "EXPIRED"} label={item.available ? "Available" : "Unavailable"} />
              </div>
              <p className="text-sm font-bold text-[#168653]">{formatInr(item.askingPricePerUnit)} / {item.unit}</p>
              <p className="text-xs text-[#64748B]">{item.availableQuantity} {item.unit} · Available from {formatDate(item.availableFrom)}</p>
              {item.approximateLocation && <p className="flex gap-1 text-xs text-[#64748B]"><MapPin className="h-4 w-4" />{item.approximateLocation}</p>}
              <div className="flex gap-2">
                {item.available
                  ? <BuyerButton href={`/buyer/marketplace/${item.id}`} variant="secondary" size="sm" className="flex-1">View details</BuyerButton>
                  : <span className="flex flex-1 items-center gap-1 text-xs text-[#64748B]"><Package className="h-4 w-4" /> No longer available</span>}
                <button type="button" aria-label="Remove saved product" disabled={removingId === item.id} onClick={() => void remove(item.id)} className="inline-flex h-9 w-10 items-center justify-center rounded-xl border border-[#E5EAE5] text-rose-700 disabled:opacity-50">
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            </article>
          ))}
        </div>
      )}
    </div>
  );
}
