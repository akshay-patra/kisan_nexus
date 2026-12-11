"use client";

import { useState } from "react";

export interface BarSeriesPoint {
  label: string;
  primaryValue: number;
  secondaryValue?: number;
  meta?: string;
}

export function InteractiveComparisonChart({
  data,
  primaryLabel,
  secondaryLabel,
  unitPrefix = "",
  unitSuffix = "",
  emptyLabel,
}: {
  data: BarSeriesPoint[];
  primaryLabel: string;
  secondaryLabel?: string;
  unitPrefix?: string;
  unitSuffix?: string;
  emptyLabel: string;
}) {
  const [activeIndex, setActiveIndex] = useState<number | null>(null);

  if (data.length === 0) {
    return (
      <div className="flex h-48 items-center justify-center rounded-xl border border-dashed border-[#E5EAE5] bg-[#F6F8F5] px-4 text-center text-xs text-[#64748B]">
        {emptyLabel}
      </div>
    );
  }

  const maxVal = Math.max(
    1,
    ...data.flatMap((d) => [d.primaryValue, d.secondaryValue ?? 0])
  );

  const selected =
    activeIndex !== null && data[activeIndex] ? data[activeIndex] : null;

  return (
    <div className="space-y-3">
      {/* Legend & Live Tooltip Bar */}
      <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
        <div className="flex flex-wrap items-center gap-4">
          <span className="inline-flex items-center gap-1.5 font-medium text-[#1E2933]">
            <span className="h-2.5 w-2.5 rounded-sm bg-[#168653]" />
            {primaryLabel}
          </span>
          {secondaryLabel && (
            <span className="inline-flex items-center gap-1.5 font-medium text-[#64748B]">
              <span className="h-2.5 w-2.5 rounded-sm bg-[#174B35]/35" />
              {secondaryLabel}
            </span>
          )}
        </div>

        {selected && (
          <div className="rounded-lg border border-[#168653]/25 bg-[#EAF7EF] px-2.5 py-1 text-[11px] font-semibold text-[#174B35] tabular-nums">
            {`${selected.label}: ${unitPrefix}${selected.primaryValue.toLocaleString("en-IN")}${unitSuffix}`}
            {secondaryLabel && selected.secondaryValue !== undefined
              ? ` · ${secondaryLabel}: ${unitPrefix}${selected.secondaryValue.toLocaleString("en-IN")}${unitSuffix}`
              : ""}
            {selected.meta ? ` (${selected.meta})` : ""}
          </div>
        )}
      </div>

      {/* Responsive Bars Grid */}
      <div className="rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]/65 p-4">
        <div className="grid h-44 items-end gap-2.5 overflow-x-auto sm:gap-3" style={{ gridTemplateColumns: `repeat(${data.length}, minmax(44px, 1fr))` }}>
          {data.map((point, idx) => {
            const hPrimary = Math.max(6, Math.round((point.primaryValue / maxVal) * 100));
            const hSecondary =
              point.secondaryValue !== undefined
                ? Math.max(
                    point.secondaryValue > 0 ? 6 : 0,
                    Math.round((point.secondaryValue / maxVal) * 100)
                  )
                : 0;
            const isHovered = activeIndex === idx;

            return (
              <button
                key={`${point.label}-${idx}`}
                type="button"
                onMouseEnter={() => setActiveIndex(idx)}
                onFocus={() => setActiveIndex(idx)}
                onMouseLeave={() => setActiveIndex(null)}
                onClick={() => setActiveIndex(idx)}
                className={`group flex h-full flex-col justify-end rounded-lg px-1 pt-2 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] ${
                  isHovered ? "bg-white/90" : "hover:bg-white/60"
                }`}
              >
                <div className="flex h-32 w-full items-end justify-center gap-1">
                  <div
                    className="w-3.5 rounded-t-md bg-[#168653] transition-all duration-300 group-hover:bg-[#174B35] sm:w-4.5"
                    style={{ height: `${point.primaryValue > 0 ? hPrimary : 3}%` }}
                  />
                  {secondaryLabel && point.secondaryValue !== undefined && (
                    <div
                      className="w-3.5 rounded-t-md bg-[#174B35]/30 transition-all duration-300 sm:w-4.5"
                      style={{ height: `${hSecondary}%` }}
                    />
                  )}
                </div>
                <span className="mt-2 w-full truncate text-center text-[11px] font-medium text-[#64748B]">
                  {point.label}
                </span>
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
}

export function HorizontalBreakdownChart({
  items,
  emptyLabel,
  valueFormatter,
}: {
  items: { label: string; value: number; count?: number; toneClass?: string }[];
  emptyLabel: string;
  valueFormatter: (value: number) => string;
}) {
  const nonZeroMax = Math.max(1, ...items.map((i) => i.value));

  if (items.length === 0) {
    return (
      <div className="flex h-32 items-center justify-center rounded-xl border border-dashed border-[#E5EAE5] bg-[#F6F8F5] px-4 text-center text-xs text-[#64748B]">
        {emptyLabel}
      </div>
    );
  }

  return (
    <div className="space-y-3">
      {items.map((item) => {
        const pct = item.value > 0 ? Math.max(4, Math.round((item.value / nonZeroMax) * 100)) : 0;
        return (
          <div key={item.label} className="space-y-1.5">
            <div className="flex items-center justify-between gap-2 text-xs">
              <span className="font-semibold text-[#1E2933]">{item.label}</span>
              <span className="font-medium text-[#64748B] tabular-nums">
                {valueFormatter(item.value)}
                {item.count !== undefined ? ` (${item.count})` : ""}
              </span>
            </div>
            <div className="h-2.5 w-full overflow-hidden rounded-full bg-[#EAF7EF]">
              <div
                className={`h-full rounded-full transition-all duration-500 ${
                  item.toneClass ?? "bg-[#168653]"
                }`}
                style={{ width: `${pct}%` }}
              />
            </div>
          </div>
        );
      })}
    </div>
  );
}
