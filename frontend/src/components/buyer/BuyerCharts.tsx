"use client";

import { useEffect, useState } from "react";
import { Package } from "lucide-react";
import { tokenStore } from "@/lib/auth/tokenStore";
import { formatInr } from "@/components/farmer/FinanceUi";
import type {
  CropMarketPriceDto,
  MonthlySpendPointDto,
} from "@/lib/buyerPortalApi";

/**
 * Loads active supply listing image with in-memory Bearer authorization so images
 * inside private backend storage render cleanly without unauthenticated 401 calls.
 */
export function BuyerSupplyThumbnail({
  imageUrl,
  alt,
}: {
  imageUrl: string | null;
  alt: string;
}) {
  const [blobState, setBlobState] = useState<{ url: string; src: string } | null>(null);

  useEffect(() => {
    if (!imageUrl) return;
    const token = tokenStore.getAccessToken();
    if (!token) return;

    let revoked = false;
    let objectUrl: string | null = null;
    const controller = new AbortController();

    fetch(imageUrl, {
      headers: { Authorization: `Bearer ${token}` },
      signal: controller.signal,
    })
      .then((res) => (res.ok ? res.blob() : null))
      .then((blob) => {
        if (!blob || revoked) return;
        objectUrl = URL.createObjectURL(blob);
        setBlobState({ url: imageUrl, src: objectUrl });
      })
      .catch(() => {
        // Fallback gracefully to crop placeholder icon
      });

    return () => {
      revoked = true;
      controller.abort();
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [imageUrl]);

  const blobSrc = imageUrl && blobState?.url === imageUrl ? blobState.src : null;

  if (blobSrc) {
    return (
      // eslint-disable-next-line @next/next/no-img-element
      <img
        src={blobSrc}
        alt={alt}
        className="h-32 w-full rounded-xl border border-[#E5EAE5] object-cover"
      />
    );
  }

  return (
    <div className="flex h-32 w-full items-center justify-center rounded-xl border border-[#E5EAE5] bg-[#EAF7EF]/60 text-[#174B35]">
      <Package className="h-8 w-8 opacity-75" />
    </div>
  );
}

export function BuyerCropBenchmarkChart({
  data,
  askingLabel,
  offeredLabel,
  negotiatedLabel,
  emptyLabel,
}: {
  data: CropMarketPriceDto[];
  askingLabel: string;
  offeredLabel: string;
  negotiatedLabel: string;
  emptyLabel: string;
}) {
  if (data.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-[#D3DED4] bg-[#F6F8F5]/70 p-4 text-xs text-[#64748B]">
        {emptyLabel}
      </div>
    );
  }

  const maxVal = Math.max(
    1,
    ...data.flatMap((d) => [
      d.farmerAskingAvg ?? 0,
      d.buyerOfferedAvg ?? 0,
      d.negotiatedAvg ?? 0,
    ])
  );

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-4 text-xs text-[#64748B]">
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xs bg-[#174B35]" />
          {askingLabel}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xs bg-[#168653]" />
          {offeredLabel}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xs bg-amber-500" />
          {negotiatedLabel}
        </span>
      </div>

      <div className="space-y-3">
        {data.slice(0, 6).map((item) => {
          const askPct = item.farmerAskingAvg
            ? Math.max(6, (item.farmerAskingAvg / maxVal) * 100)
            : 0;
          const offPct = item.buyerOfferedAvg
            ? Math.max(6, (item.buyerOfferedAvg / maxVal) * 100)
            : 0;
          const negPct = item.negotiatedAvg
            ? Math.max(6, (item.negotiatedAvg / maxVal) * 100)
            : 0;

          return (
            <div
              key={item.productId}
              className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/65 p-3"
            >
              <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                <span className="font-bold text-[#174B35]">
                  {item.productName}{" "}
                  <span className="font-normal text-[#64748B]">({item.unit})</span>
                </span>
                <span className="text-[11px] text-[#64748B]">
                  {item.activeSupplyCount} active · {item.openDemandCount} reqs
                </span>
              </div>

              <div className="mt-2 space-y-1.5">
                {askPct > 0 && (
                  <div className="flex items-center gap-2 text-[11px]">
                    <div className="h-2 flex-1 overflow-hidden rounded-full bg-[#E5EAE5]">
                      <div
                        className="h-full rounded-full bg-[#174B35]"
                        style={{ width: `${askPct}%` }}
                      />
                    </div>
                    <span className="w-20 text-right font-semibold text-[#174B35]">
                      {formatInr(item.farmerAskingAvg ?? 0)}
                    </span>
                  </div>
                )}
                {offPct > 0 && (
                  <div className="flex items-center gap-2 text-[11px]">
                    <div className="h-2 flex-1 overflow-hidden rounded-full bg-[#E5EAE5]">
                      <div
                        className="h-full rounded-full bg-[#168653]"
                        style={{ width: `${offPct}%` }}
                      />
                    </div>
                    <span className="w-20 text-right font-semibold text-[#168653]">
                      {formatInr(item.buyerOfferedAvg ?? 0)}
                    </span>
                  </div>
                )}
                {negPct > 0 && (
                  <div className="flex items-center gap-2 text-[11px]">
                    <div className="h-2 flex-1 overflow-hidden rounded-full bg-[#E5EAE5]">
                      <div
                        className="h-full rounded-full bg-amber-500"
                        style={{ width: `${negPct}%` }}
                      />
                    </div>
                    <span className="w-20 text-right font-semibold text-amber-700">
                      {formatInr(item.negotiatedAvg ?? 0)}
                    </span>
                  </div>
                )}
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}

export function BuyerMonthlySpendChart({
  series,
  confirmedLabel,
  paidLabel,
  emptyLabel,
}: {
  series: MonthlySpendPointDto[];
  confirmedLabel: string;
  paidLabel: string;
  emptyLabel: string;
}) {
  if (series.length === 0) {
    return (
      <div className="rounded-xl border border-dashed border-[#D3DED4] bg-[#F6F8F5]/70 p-4 text-xs text-[#64748B]">
        {emptyLabel}
      </div>
    );
  }

  const maxSpend = Math.max(
    1,
    ...series.flatMap((s) => [s.confirmedOrderValue, s.paidAmount])
  );

  return (
    <div className="space-y-3">
      <div className="flex flex-wrap items-center gap-4 text-xs text-[#64748B]">
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xs bg-[#174B35]" />
          {confirmedLabel}
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-xs bg-[#168653]" />
          {paidLabel}
        </span>
      </div>

      <div className="overflow-x-auto pb-1">
        <div className="flex min-w-[320px] items-end gap-4 pt-2">
          {series.map((pt) => {
            const confHeight = Math.max(
              6,
              Math.round((pt.confirmedOrderValue / maxSpend) * 120)
            );
            const paidHeight = Math.max(
              pt.paidAmount > 0 ? 6 : 2,
              Math.round((pt.paidAmount / maxSpend) * 120)
            );
            return (
              <div
                key={pt.periodKey}
                title={`${pt.periodLabel}: ${confirmedLabel} ${formatInr(pt.confirmedOrderValue)} | ${paidLabel} ${formatInr(pt.paidAmount)}`}
                className="flex flex-1 flex-col items-center gap-1.5 min-w-16"
              >
                <div className="flex h-32 items-end gap-1.5">
                  <div
                    className="w-4 rounded-t-md bg-[#174B35] transition-all"
                    style={{ height: `${confHeight}px` }}
                  />
                  <div
                    className="w-4 rounded-t-md bg-[#168653] transition-all"
                    style={{ height: `${paidHeight}px` }}
                  />
                </div>
                <p className="text-[11px] font-semibold text-[#1E2933] whitespace-nowrap">
                  {pt.periodLabel}
                </p>
                <p className="text-[10px] text-[#64748B]">
                  {formatInr(pt.confirmedOrderValue)}
                </p>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
