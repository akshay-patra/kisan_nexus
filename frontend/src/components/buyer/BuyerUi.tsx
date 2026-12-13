"use client";

import Link from "next/link";
import type { LucideIcon } from "lucide-react";
import {
  AlertCircle,
  ArrowRight,
  CheckCircle2,
  ChevronRight,
  Info,
  MapPin,
  Package,
  RefreshCw,
  Search,
  ShieldCheck,
  X,
} from "lucide-react";

type ButtonVariant = "primary" | "secondary" | "ghost" | "danger";
type ButtonSize = "sm" | "md" | "lg";

const BUTTON_VARIANTS: Record<ButtonVariant, string> = {
  primary:
    "bg-[#174B35] text-white shadow-[0_4px_12px_-3px_rgba(23,75,53,0.28)] hover:bg-[#168653] focus-visible:ring-[#168653]",
  secondary:
    "border border-[#E5EAE5] bg-white text-[#1E2933] hover:border-[#168653]/40 hover:bg-[#EAF7EF]/45 focus-visible:ring-[#168653]",
  ghost:
    "text-[#174B35] hover:bg-[#EAF7EF]/70 focus-visible:ring-[#168653]",
  danger:
    "bg-rose-600 text-white hover:bg-rose-700 focus-visible:ring-rose-500",
};

const BUTTON_SIZES: Record<ButtonSize, string> = {
  sm: "min-h-9 px-3.5 py-1.5 text-xs",
  md: "min-h-10.5 px-4.5 py-2 text-sm",
  lg: "min-h-11.5 px-5.5 py-2.5 text-sm",
};

export function BuyerButton({
  variant = "primary",
  size = "md",
  href,
  children,
  className = "",
  ...rest
}: {
  variant?: ButtonVariant;
  size?: ButtonSize;
  href?: string;
  children: React.ReactNode;
  className?: string;
} & React.ButtonHTMLAttributes<HTMLButtonElement>) {
  const classes = `inline-flex items-center justify-center gap-2 rounded-xl font-semibold transition-all duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-55 ${BUTTON_VARIANTS[variant]} ${BUTTON_SIZES[size]} ${className}`;

  if (href) {
    return (
      <Link href={href} className={classes}>
        {children}
      </Link>
    );
  }

  return (
    <button type="button" className={classes} {...rest}>
      {children}
    </button>
  );
}

export function BuyerIconButton({
  label,
  active = false,
  className = "",
  children,
  ...rest
}: {
  label: string;
  active?: boolean;
  className?: string;
  children: React.ReactNode;
} & React.ButtonHTMLAttributes<HTMLButtonElement>) {
  return (
    <button
      type="button"
      aria-label={label}
      title={label}
      className={`inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] disabled:cursor-not-allowed disabled:opacity-50 ${
        active
          ? "border-[#168653]/35 bg-[#EAF7EF] text-[#174B35]"
          : "border-[#E5EAE5] bg-white text-[#64748B] hover:border-[#168653]/30 hover:bg-[#F6F8F5] hover:text-[#174B35]"
      } ${className}`}
      {...rest}
    >
      {children}
    </button>
  );
}

export interface BreadcrumbItem {
  label: string;
  href?: string;
}

export function BuyerBreadcrumbs({ items }: { items: BreadcrumbItem[] }) {
  if (items.length === 0) return null;
  return (
    <nav aria-label="Breadcrumb" className="flex flex-wrap items-center gap-1.5 text-xs text-[#64748B]">
      {items.map((item, idx) => {
        const isLast = idx === items.length - 1;
        return (
          <span key={`${item.label}-${idx}`} className="inline-flex items-center gap-1.5">
            {idx > 0 && <ChevronRight className="h-3.5 w-3.5 text-[#64748B]/70" aria-hidden="true" />}
            {item.href && !isLast ? (
              <Link href={item.href} className="font-medium text-[#64748B] hover:text-[#174B35]">
                {item.label}
              </Link>
            ) : (
              <span className={isLast ? "font-semibold text-[#174B35]" : "font-medium"}>{item.label}</span>
            )}
          </span>
        );
      })}
    </nav>
  );
}

export type BuyerBadgeTone = "success" | "warning" | "neutral" | "danger" | "info";

const BADGE_STYLES: Record<BuyerBadgeTone, string> = {
  success: "border-[#168653]/25 bg-[#EAF7EF] text-[#174B35]",
  warning: "border-amber-500/25 bg-amber-50 text-amber-800",
  neutral: "border-[#E5EAE5] bg-[#F6F8F5] text-[#64748B]",
  danger: "border-rose-200 bg-rose-50 text-rose-700",
  info: "border-emerald-200 bg-emerald-50 text-emerald-800",
};

export function resolveBuyerStatusTone(status?: string | null): BuyerBadgeTone {
  const s = (status || "").toUpperCase();
  if (["VERIFIED", "CONFIRMED", "DELIVERED", "COMPLETED", "ACCEPTED", "SUCCESSFUL", "OPEN", "ACTIVE"].includes(s)) {
    return "success";
  }
  if (["PENDING", "IN_PROGRESS", "DISPATCHED", "PREPARING", "PICKUP_SCHEDULED", "COUNTERED", "PARTIALLY_REFUNDED"].includes(s)) {
    return "warning";
  }
  if (["REJECTED", "CANCELLED", "FAILED", "EXPIRED", "DISPUTED"].includes(s)) {
    return "danger";
  }
  return "neutral";
}

export function BuyerStatusBadge({
  tone,
  status,
  label,
  className = "",
}: {
  tone?: BuyerBadgeTone;
  status?: string | null;
  label?: string;
  className?: string;
}) {
  const resolvedTone = tone ?? resolveBuyerStatusTone(status);
  const text = label ?? (status ? status.replaceAll("_", " ") : "UNKNOWN");
  return (
    <span
      className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[11px] font-semibold whitespace-nowrap ${BADGE_STYLES[resolvedTone]} ${className}`}
    >
      {text}
    </span>
  );
}

export function BuyerSectionHeader({
  eyebrow,
  title,
  subtitle,
  action,
  badge,
}: {
  eyebrow?: string;
  title: string;
  subtitle?: string;
  action?: React.ReactNode;
  badge?: React.ReactNode;
}) {
  return (
    <div className="flex flex-wrap items-start justify-between gap-3">
      <div className="min-w-0">
        {eyebrow && (
          <p className="text-[11px] font-bold uppercase tracking-[0.08em] text-[#168653]">{eyebrow}</p>
        )}
        <div className="mt-0.5 flex flex-wrap items-center gap-2">
          <h2 className="text-base font-bold text-[#1E2933] sm:text-lg">{title}</h2>
          {badge}
        </div>
        {subtitle && <p className="mt-1 text-xs text-[#64748B] sm:text-sm">{subtitle}</p>}
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  );
}

export function BuyerKpiCard({
  label,
  value,
  subtext,
  icon: Icon,
  href,
  loading = false,
}: {
  label: string;
  value: React.ReactNode;
  subtext?: React.ReactNode;
  icon: LucideIcon;
  href?: string;
  loading?: boolean;
}) {
  const body = (
    <div className="flex h-full flex-col justify-between gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-5 transition-all duration-150 hover:border-[#168653]/35 hover:shadow-[0_8px_24px_-12px_rgba(23,75,53,0.18)]">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-xs font-semibold uppercase tracking-wide text-[#64748B]">{label}</p>
          {loading ? (
            <div className="mt-2.5 h-7 w-24 animate-pulse rounded-lg bg-[#E5EAE5]" />
          ) : (
            <p className="mt-2 text-2xl font-bold tracking-tight text-[#174B35]">{value}</p>
          )}
        </div>
        <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#168653] ring-1 ring-[#168653]/15">
          <Icon className="h-5 w-5" />
        </div>
      </div>
      {subtext && (
        <div className="flex items-center justify-between gap-2 border-t border-[#E5EAE5]/80 pt-2.5 text-xs text-[#64748B]">
          <span className="truncate">{subtext}</span>
          {href && <ArrowRight className="h-3.5 w-3.5 shrink-0 text-[#168653]" />}
        </div>
      )}
    </div>
  );

  if (href) {
    return (
      <Link href={href} className="block h-full focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] rounded-2xl">
        {body}
      </Link>
    );
  }
  return body;
}

export interface PipelineStage {
  id: string;
  label: string;
  count: number;
  href?: string;
  active?: boolean;
}

export function BuyerProcurementPipeline({
  title,
  subtitle,
  stages,
  loading = false,
}: {
  title: string;
  subtitle?: string;
  stages: PipelineStage[];
  loading?: boolean;
}) {
  return (
    <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
      <BuyerSectionHeader title={title} subtitle={subtitle} />
      <div className="mt-4 grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
        {stages.map((stage, idx) => {
          const cardContent = (
            <div
              className={`relative flex items-center justify-between rounded-xl border px-4 py-3.5 transition-colors ${
                stage.active
                  ? "border-[#168653]/35 bg-[#EAF7EF]/60"
                  : "border-[#E5EAE5] bg-[#F6F8F5]/75 hover:border-[#168653]/30"
              }`}
            >
              <div className="min-w-0">
                <p className="text-[11px] font-bold uppercase tracking-wider text-[#64748B]">
                  0{idx + 1} · {stage.label}
                </p>
                {loading ? (
                  <div className="mt-1.5 h-6 w-12 animate-pulse rounded bg-[#E5EAE5]" />
                ) : (
                  <p className="mt-1 text-xl font-bold text-[#174B35]">{stage.count}</p>
                )}
              </div>
              {idx < stages.length - 1 && (
                <ChevronRight className="hidden h-4 w-4 shrink-0 text-[#168653]/60 lg:block" aria-hidden="true" />
              )}
            </div>
          );

          return stage.href ? (
            <Link key={stage.id} href={stage.href} className="block rounded-xl focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653]">
              {cardContent}
            </Link>
          ) : (
            <div key={stage.id}>{cardContent}</div>
          );
        })}
      </div>
    </section>
  );
}

export function BuyerProductPreviewCard({
  productName,
  category,
  quantityLabel,
  priceLabel,
  quality,
  location,
  verified = false,
  actionHref,
  actionLabel,
}: {
  productName: string;
  category?: string;
  quantityLabel: string;
  priceLabel: string;
  quality?: string;
  location?: string | null;
  verified?: boolean;
  actionHref?: string;
  actionLabel?: string;
}) {
  return (
    <div className="flex flex-col justify-between gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 transition-colors hover:border-[#168653]/35">
      <div className="space-y-2">
        <div className="flex items-start justify-between gap-2">
          <div className="flex items-center gap-2.5 min-w-0">
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#174B35]">
              <Package className="h-4.5 w-4.5" />
            </div>
            <div className="min-w-0">
              <p className="truncate text-sm font-bold text-[#1E2933]">{productName}</p>
              {category && <p className="text-xs text-[#64748B]">{category}</p>}
            </div>
          </div>
          {verified && (
            <span className="inline-flex items-center gap-1 rounded-full bg-[#EAF7EF] px-2 py-0.5 text-[11px] font-semibold text-[#174B35]">
              <CheckCircle2 className="h-3 w-3" /> Verified
            </span>
          )}
        </div>

        <div className="grid grid-cols-2 gap-2 rounded-xl bg-[#F6F8F5] p-2.5 text-xs">
          <div>
            <p className="text-[#64748B]">Qty</p>
            <p className="font-semibold text-[#1E2933]">{quantityLabel}</p>
          </div>
          <div>
            <p className="text-[#64748B]">Price</p>
            <p className="font-semibold text-[#174B35]">{priceLabel}</p>
          </div>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-[#64748B]">
          {location && (
            <span className="inline-flex items-center gap-1 truncate">
              <MapPin className="h-3.5 w-3.5 shrink-0 text-[#168653]" />
              <span className="truncate">{location}</span>
            </span>
          )}
          {quality && <BuyerStatusBadge tone="neutral" label={quality} />}
        </div>
      </div>

      {actionHref && actionLabel && (
        <BuyerButton href={actionHref} variant="secondary" size="sm" className="w-full">
          {actionLabel}
        </BuyerButton>
      )}
    </div>
  );
}

export function BuyerSupplierPreviewCard({
  supplierName,
  region,
  cropsLabel,
  verified = false,
  actionHref,
  actionLabel,
}: {
  supplierName: string;
  region?: string | null;
  cropsLabel?: string;
  verified?: boolean;
  actionHref?: string;
  actionLabel?: string;
}) {
  return (
    <div className="flex flex-col justify-between gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4">
      <div className="space-y-1.5">
        <div className="flex items-start justify-between gap-2">
          <p className="truncate text-sm font-bold text-[#1E2933]">{supplierName}</p>
          {verified && <ShieldCheck className="h-4 w-4 shrink-0 text-[#168653]" />}
        </div>
        {region && (
          <p className="flex items-center gap-1 text-xs text-[#64748B]">
            <MapPin className="h-3.5 w-3.5 shrink-0 text-[#168653]" />
            <span className="truncate">{region}</span>
          </p>
        )}
        {cropsLabel && <p className="text-xs text-[#64748B]">{cropsLabel}</p>}
      </div>
      {actionHref && actionLabel && (
        <BuyerButton href={actionHref} variant="secondary" size="sm" className="w-full">
          {actionLabel}
        </BuyerButton>
      )}
    </div>
  );
}

export interface BuyerTableColumn<T> {
  key: string;
  header: string;
  align?: "left" | "right";
  render: (row: T) => React.ReactNode;
}

export function BuyerDataTable<T>({
  columns,
  rows,
  rowKey,
  emptyState,
  loading = false,
}: {
  columns: BuyerTableColumn<T>[];
  rows: T[];
  rowKey: (row: T) => string | number;
  emptyState?: React.ReactNode;
  loading?: boolean;
}) {
  if (loading) {
    return <BuyerLoadingState rows={3} />;
  }
  if (rows.length === 0) {
    return emptyState ? <>{emptyState}</> : null;
  }
  return (
    <div className="overflow-x-auto rounded-xl border border-[#E5EAE5]">
      <table className="min-w-full divide-y divide-[#E5EAE5] text-left text-sm">
        <thead className="bg-[#F6F8F5] text-[11px] font-bold uppercase tracking-wider text-[#64748B]">
          <tr>
            {columns.map((col) => (
              <th
                key={col.key}
                className={`px-4 py-3 whitespace-nowrap ${col.align === "right" ? "text-right" : ""}`}
              >
                {col.header}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-[#E5EAE5] bg-white">
          {rows.map((row) => (
            <tr key={rowKey(row)} className="hover:bg-[#F6F8F5]/70">
              {columns.map((col) => (
                <td
                  key={col.key}
                  className={`px-4 py-3 text-[#1E2933] ${col.align === "right" ? "text-right" : ""}`}
                >
                  {col.render(row)}
                </td>
              ))}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function BuyerFilterBar({
  searchValue,
  onSearchChange,
  searchPlaceholder,
  children,
}: {
  searchValue: string;
  onSearchChange: (val: string) => void;
  searchPlaceholder: string;
  children?: React.ReactNode;
}) {
  return (
    <div className="flex flex-col gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 sm:flex-row sm:items-center sm:justify-between">
      <div className="relative flex-1">
        <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
        <input
          type="search"
          value={searchValue}
          onChange={(e) => onSearchChange(e.target.value)}
          placeholder={searchPlaceholder}
          className="h-10 w-full rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] pl-9 pr-8 text-sm text-[#1E2933] placeholder:text-[#64748B] focus:border-[#168653] focus:bg-white focus:outline-none"
        />
        {searchValue && (
          <button
            type="button"
            onClick={() => onSearchChange("")}
            aria-label="Clear search"
            className="absolute right-2.5 top-1/2 -translate-y-1/2 text-[#64748B] hover:text-[#1E2933]"
          >
            <X className="h-3.5 w-3.5" />
          </button>
        )}
      </div>
      {children && <div className="flex flex-wrap items-center gap-2">{children}</div>}
    </div>
  );
}

export function BuyerEmptyState({
  icon: Icon = Info,
  title,
  description,
  action,
  tag,
}: {
  icon?: LucideIcon;
  title: string;
  description: string;
  action?: React.ReactNode;
  tag?: string;
}) {
  return (
    <div className="flex flex-col items-start justify-between gap-3 rounded-xl border border-dashed border-[#D3DED4] bg-[#F6F8F5]/70 p-4 sm:flex-row sm:items-center">
      <div className="flex items-start gap-3">
        <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-white text-[#168653] ring-1 ring-[#E5EAE5]">
          <Icon className="h-4.5 w-4.5" />
        </div>
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <p className="text-sm font-semibold text-[#1E2933]">{title}</p>
            {tag && (
              <span className="rounded-full border border-[#E5EAE5] bg-white px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-[#64748B]">
                {tag}
              </span>
            )}
          </div>
          <p className="mt-0.5 text-xs text-[#64748B]">{description}</p>
        </div>
      </div>
      {action && <div className="shrink-0">{action}</div>}
    </div>
  );
}

export function BuyerLoadingState({ rows = 3 }: { rows?: number }) {
  return (
    <div className="space-y-2.5">
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="h-12 animate-pulse rounded-xl border border-[#E5EAE5] bg-[#F6F8F5]" />
      ))}
    </div>
  );
}

export function BuyerErrorState({
  message,
  retryLabel,
  onRetry,
}: {
  message: string;
  retryLabel?: string;
  onRetry?: () => void;
}) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">
      <div className="flex items-center gap-2.5">
        <AlertCircle className="h-4.5 w-4.5 shrink-0" />
        <span>{message}</span>
      </div>
      {onRetry && retryLabel && (
        <button
          type="button"
          onClick={onRetry}
          className="inline-flex items-center gap-1.5 rounded-lg border border-rose-300 bg-white px-3 py-1 text-xs font-semibold text-rose-700 hover:bg-rose-50"
        >
          <RefreshCw className="h-3.5 w-3.5" />
          {retryLabel}
        </button>
      )}
    </div>
  );
}
