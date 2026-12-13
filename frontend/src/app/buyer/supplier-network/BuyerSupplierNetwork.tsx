"use client";

import { useCallback, useEffect, useState } from "react";
import { Award, MapPin, Star, Trash2 } from "lucide-react";
import {
  BuyerButton,
  BuyerEmptyState,
  BuyerErrorState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";
import {
  getBuyerSupplierPerformance,
  listBuyerPreferredSuppliers,
  removeBuyerPreferredSupplier,
  type BuyerPreferredSupplierDto,
  type BuyerSupplierPerformanceDto,
} from "@/lib/buyerStage9Api";

export default function BuyerSupplierNetwork() {
  const [preferred, setPreferred] = useState<BuyerPreferredSupplierDto[]>([]);
  const [performance, setPerformance] = useState<BuyerSupplierPerformanceDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [removingId, setRemovingId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [saved, metrics] = await Promise.all([
        listBuyerPreferredSuppliers(),
        getBuyerSupplierPerformance(),
      ]);
      setPreferred(saved);
      setPerformance(metrics);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to load your supplier network.");
    } finally {
      setLoading(false);
    }
  }, []);

  const reload = useCallback(async () => {
    await load();
  }, [load]);

  useEffect(() => {
    let active = true;
    Promise.all([listBuyerPreferredSuppliers(), getBuyerSupplierPerformance()])
      .then(([saved, metrics]) => {
        if (!active) return;
        setPreferred(saved);
        setPerformance(metrics);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Unable to load your supplier network.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  async function remove(supplierId: number) {
    setRemovingId(supplierId);
    setError(null);
    try {
      await removeBuyerPreferredSupplier(supplierId);
      setPreferred((items) => items.filter((item) => item.supplierId !== supplierId));
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Unable to remove the preferred supplier.");
    } finally {
      setRemovingId(null);
    }
  }

  return (
    <main className="mx-auto max-w-[1440px] space-y-6 p-4 sm:p-6 lg:p-8">
      <BuyerSectionHeader
        eyebrow="Supplier network"
        title="Your supplier network"
        subtitle="Manage suppliers you have saved and review order history based on recorded transactions."
        action={<BuyerButton href="/buyer/marketplace/suppliers" variant="secondary" size="sm">Browse farmers</BuyerButton>}
      />
      {error && <BuyerErrorState message={error} retryLabel="Retry" onRetry={() => void reload()} />}

      <section className="space-y-4">
        <div className="flex items-center gap-2">
          <Star className="h-5 w-5 text-[#168653]" />
          <h2 className="text-lg font-bold text-[#174B35]">Preferred suppliers</h2>
        </div>
        {loading ? (
          <div className="h-32 animate-pulse rounded-2xl bg-[#E5EAE5]" />
        ) : preferred.length === 0 ? (
          <BuyerEmptyState icon={Star} title="No preferred suppliers yet" description="Save a farmer from Browse Farmers to keep them in this list." />
        ) : (
          <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
            {preferred.map((supplier) => (
              <article key={supplier.supplierId} className="space-y-3 rounded-2xl border border-[#E5EAE5] bg-white p-5">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h3 className="font-bold text-[#174B35]">{supplier.name}</h3>
                    {supplier.approximateLocation && (
                      <p className="mt-1 flex items-center gap-1 text-xs text-[#64748B]">
                        <MapPin className="h-3.5 w-3.5" />{supplier.approximateLocation}
                      </p>
                    )}
                  </div>
                  <BuyerStatusBadge status={supplier.verificationStatus} label={supplier.verificationStatus === "VERIFIED" ? "Verified account" : "Not verified"} />
                </div>
                <p className="text-xs text-[#64748B]">Saved {new Date(supplier.savedAt).toLocaleDateString()}</p>
                <div className="flex gap-2">
                  <BuyerButton href={`/buyer/marketplace?supplierId=${supplier.supplierId}`} variant="secondary" size="sm" className="flex-1">View listings</BuyerButton>
                  <button
                    type="button"
                    onClick={() => void remove(supplier.supplierId)}
                    disabled={removingId === supplier.supplierId}
                    aria-label={`Remove ${supplier.name} from preferred suppliers`}
                    className="rounded-lg border border-[#E5EAE5] p-2 text-[#64748B] hover:text-rose-700 disabled:opacity-50"
                  >
                    <Trash2 className="h-4 w-4" />
                  </button>
                </div>
              </article>
            ))}
          </div>
        )}
      </section>

      <section className="space-y-4">
        <div className="flex items-center gap-2">
          <Award className="h-5 w-5 text-[#168653]" />
          <h2 className="text-lg font-bold text-[#174B35]">Recorded supplier history</h2>
        </div>
        <p className="text-sm text-[#64748B]">
          Counts are derived from actual orders and saved records. They are not ratings or supplier rankings.
        </p>
        {loading ? (
          <div className="h-32 animate-pulse rounded-2xl bg-[#E5EAE5]" />
        ) : performance.length === 0 ? (
          <BuyerEmptyState icon={Award} title="No order history to compare" description="Supplier history appears after you have orders associated with farmer listings." />
        ) : (
          <div className="overflow-x-auto rounded-2xl border border-[#E5EAE5] bg-white">
            <table className="w-full min-w-[760px] text-left text-sm">
              <thead className="bg-[#F6F8F5] text-xs text-[#64748B]">
                <tr>
                  <th className="p-3">Supplier</th><th className="p-3">Orders</th><th className="p-3">Completed</th>
                  <th className="p-3">Cancelled</th><th className="p-3">On-time / late records</th>
                  <th className="p-3">Quality observations (no issue / issue found)</th><th className="p-3">Quantity discrepancies</th>
                </tr>
              </thead>
              <tbody>
                {performance.map((row) => (
                  <tr key={row.supplierId} className="border-t border-[#E5EAE5]">
                    <td className="p-3 font-semibold text-[#174B35]">{row.name}</td>
                    <td className="p-3">{row.totalOrders}</td>
                    <td className="p-3">{row.completedOrders}</td>
                    <td className="p-3">{row.cancelledOrders}</td>
                    <td className="p-3">{row.deliveryDataAvailable ? `${row.onTimeDeliveries} / ${row.lateDeliveries}` : "No delivery data"}</td>
                    <td className="p-3">{row.qualityObservationsWithoutIssue} / {row.qualityObservationsWithIssue}</td>
                    <td className="p-3">{row.quantityDiscrepancies}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </main>
  );
}
