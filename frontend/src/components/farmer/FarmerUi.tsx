"use client";

import Link from "next/link";
import { useEffect, useId, useRef, useState } from "react";
import type { LucideIcon } from "lucide-react";
import {
  AlertCircle,
  CheckCircle2,
  ChevronRight,
  Info,
  RefreshCw,
  Search,
  X,
} from "lucide-react";

type ButtonVariant = "primary" | "secondary" | "ghost" | "danger";
type ButtonSize = "sm" | "md" | "lg";

const BUTTON_VARIANTS: Record<ButtonVariant, string> = {
  primary:
    "bg-[#174B35] text-white shadow-[0_6px_16px_-4px_rgba(23,75,53,0.28)] hover:bg-[#168653] focus-visible:ring-[#168653]",
  secondary:
    "border border-[#E5EAE5] bg-white text-[#1E2933] hover:border-[#168653]/35 hover:bg-[#EAF7EF]/45 focus-visible:ring-[#168653]",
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

export function FarmerButton({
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
  const classes = `inline-flex items-center justify-center gap-2 rounded-xl font-semibold transition-all duration-200 active:scale-[0.98] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-offset-2 disabled:cursor-not-allowed disabled:opacity-55 ${BUTTON_VARIANTS[variant]} ${BUTTON_SIZES[size]} ${className}`;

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

export function FarmerIconButton({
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
      className={`inline-flex h-10 w-10 shrink-0 items-center justify-center rounded-xl border transition-all duration-150 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] disabled:cursor-not-allowed disabled:opacity-50 ${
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

export type BadgeTone = "success" | "warning" | "neutral" | "danger" | "info";

const BADGE_STYLES: Record<BadgeTone, string> = {
  success: "border-[#168653]/25 bg-[#EAF7EF] text-[#174B35]",
  warning: "border-amber-500/25 bg-amber-50 text-amber-800",
  neutral: "border-[#E5EAE5] bg-[#F6F8F5] text-[#64748B]",
  danger: "border-rose-200 bg-rose-50 text-rose-700",
  info: "border-emerald-200 bg-emerald-50 text-emerald-800",
};

export function FarmerStatusBadge({
  tone = "neutral",
  children,
  className = "",
}: {
  tone?: BadgeTone;
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-semibold whitespace-nowrap ${BADGE_STYLES[tone]} ${className}`}
    >
      {children}
    </span>
  );
}

export function FarmerKpiCard({
  label,
  value,
  subtext,
  icon: Icon,
  href,
}: {
  label: string;
  value: React.ReactNode;
  subtext?: React.ReactNode;
  icon: LucideIcon;
  href?: string;
}) {
  const inner = (
    <>
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <p className="text-xs font-medium text-[#64748B] sm:text-sm">{label}</p>
          <p className="mt-2 text-2xl font-bold leading-none tracking-tight text-[#1E2933] tabular-nums">
            {value}
          </p>
        </div>
        <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#EAF7EF] text-[#168653] ring-1 ring-[#168653]/15">
          <Icon className="h-5 w-5" />
        </div>
      </div>
      {subtext && (
        <div className="mt-3.5">
          <span className="inline-flex rounded-full bg-[#EAF7EF] px-2.5 py-0.5 text-xs font-semibold text-[#174B35]">
            {subtext}
          </span>
        </div>
      )}
    </>
  );

  if (href) {
    return (
      <Link
        href={href}
        className="flex h-full flex-col justify-between rounded-2xl border border-[#E5EAE5] bg-white p-5 shadow-[0_2px_10px_-4px_rgba(23,75,53,0.06)] transition-all duration-200 hover:-translate-y-0.5 hover:border-[#168653]/35 hover:shadow-[0_12px_24px_-12px_rgba(23,75,53,0.16)] focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653]"
      >
        {inner}
      </Link>
    );
  }

  return (
    <div className="flex h-full flex-col justify-between rounded-2xl border border-[#E5EAE5] bg-white p-5 shadow-[0_2px_10px_-4px_rgba(23,75,53,0.06)]">
      {inner}
    </div>
  );
}

export function FarmerInfoCard({
  title,
  subtitle,
  actions,
  children,
  className = "",
}: {
  title?: React.ReactNode;
  subtitle?: React.ReactNode;
  actions?: React.ReactNode;
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <section
      className={`rounded-2xl border border-[#E5EAE5] bg-white shadow-[0_2px_10px_-4px_rgba(23,75,53,0.05)] ${className}`}
    >
      {(title || subtitle || actions) && (
        <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#E5EAE5] px-5 py-4">
          <div className="min-w-0">
            {title && (
              <h2 className="text-base font-semibold tracking-tight text-[#1E2933]">
                {title}
              </h2>
            )}
            {subtitle && <p className="mt-0.5 text-xs text-[#64748B]">{subtitle}</p>}
          </div>
          {actions && <div className="flex shrink-0 items-center gap-2">{actions}</div>}
        </div>
      )}
      <div className="p-5">{children}</div>
    </section>
  );
}

export function FarmerInput({
  label,
  error,
  icon: Icon,
  id,
  className = "",
  ...rest
}: {
  label: string;
  error?: string;
  icon?: LucideIcon;
  className?: string;
} & React.InputHTMLAttributes<HTMLInputElement>) {
  const generatedId = useId();
  const fieldId = id ?? generatedId;

  return (
    <div>
      <label
        htmlFor={fieldId}
        className="mb-1.5 block text-sm font-medium text-[#1E2933]"
      >
        {label}
      </label>
      <div className="relative">
        {Icon && (
          <Icon className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-[#64748B]" />
        )}
        <input
          id={fieldId}
          className={`h-11 w-full rounded-xl border bg-white text-sm text-[#1E2933] outline-none transition-colors placeholder:text-[#64748B]/75 focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF] disabled:bg-[#F6F8F5] disabled:text-[#64748B] ${
            Icon ? "pl-10 pr-4" : "px-3.5"
          } ${error ? "border-rose-300" : "border-[#E5EAE5]"} ${className}`}
          {...rest}
        />
      </div>
      {error && <p className="mt-1 text-xs font-medium text-rose-600">{error}</p>}
    </div>
  );
}

export function FarmerSelect({
  label,
  error,
  id,
  children,
  className = "",
  ...rest
}: {
  label: string;
  error?: string;
  className?: string;
  children: React.ReactNode;
} & React.SelectHTMLAttributes<HTMLSelectElement>) {
  const generatedId = useId();
  const fieldId = id ?? generatedId;

  return (
    <div>
      <label
        htmlFor={fieldId}
        className="mb-1.5 block text-sm font-medium text-[#1E2933]"
      >
        {label}
      </label>
      <select
        id={fieldId}
        className={`h-11 w-full rounded-xl border bg-white px-3.5 text-sm text-[#1E2933] outline-none transition-colors focus:border-[#168653] focus:ring-2 focus:ring-[#EAF7EF] disabled:bg-[#F6F8F5] ${
          error ? "border-rose-300" : "border-[#E5EAE5]"
        } ${className}`}
        {...rest}
      >
        {children}
      </select>
      {error && <p className="mt-1 text-xs font-medium text-rose-600">{error}</p>}
    </div>
  );
}

export function FarmerSearchField({
  value,
  onChange,
  placeholder,
  ariaLabel,
  className = "",
}: {
  value: string;
  onChange: (value: string) => void;
  placeholder: string;
  ariaLabel?: string;
  className?: string;
}) {
  return (
    <div
      className={`flex h-11 items-center gap-2.5 rounded-xl border border-[#E5EAE5] bg-white px-3.5 focus-within:border-[#168653] focus-within:ring-2 focus-within:ring-[#EAF7EF] ${className}`}
    >
      <Search className="h-4 w-4 shrink-0 text-[#64748B]" aria-hidden="true" />
      <input
        type="search"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        aria-label={ariaLabel ?? placeholder}
        className="w-full bg-transparent text-sm text-[#1E2933] outline-none placeholder:text-[#64748B]/75"
      />
    </div>
  );
}

export interface TableColumn<T> {
  key: string;
  header: string;
  render: (row: T) => React.ReactNode;
  align?: "left" | "right";
}

export function FarmerDataTable<T>({
  columns,
  rows,
  getRowKey,
  emptyTitle,
  emptySubtitle,
}: {
  columns: TableColumn<T>[];
  rows: T[];
  getRowKey: (row: T) => string | number;
  emptyTitle: string;
  emptySubtitle: string;
}) {
  if (rows.length === 0) {
    return <FarmerEmptyState title={emptyTitle} subtitle={emptySubtitle} />;
  }

  // Commented by agent, reason: Use canonical Tailwind v4 spacing class min-w-160 instead of min-w-[640px]
  // <table className="w-full min-w-[640px] border-collapse text-left text-sm">
  // End commented by agent
  return (
    <div className="overflow-hidden rounded-2xl border border-[#E5EAE5] bg-white">
      <div className="overflow-x-auto">
        <table className="w-full min-w-160 border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-[#E5EAE5] bg-[#F6F8F5] text-xs font-semibold uppercase tracking-wider text-[#64748B]">
              {columns.map((col) => (
                <th
                  key={col.key}
                  className={`px-4 py-3.5 ${col.align === "right" ? "text-right" : ""}`}
                >
                  {col.header}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-[#E5EAE5]">
            {rows.map((row) => (
              <tr
                key={getRowKey(row)}
                className="transition-colors hover:bg-[#EAF7EF]/35"
              >
                {columns.map((col) => (
                  <td
                    key={col.key}
                    className={`px-4 py-3.5 text-[#1E2933] ${
                      col.align === "right" ? "text-right" : ""
                    }`}
                  >
                    {col.render(row)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

export function FarmerTabs({
  tabs,
  activeKey,
  onChange,
}: {
  tabs: { key: string; label: string }[];
  activeKey: string;
  onChange: (key: string) => void;
}) {
  return (
    <div
      role="tablist"
      className="inline-flex flex-wrap gap-1 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-1"
    >
      {tabs.map((tab) => {
        const selected = tab.key === activeKey;
        return (
          <button
            key={tab.key}
            role="tab"
            type="button"
            aria-selected={selected}
            onClick={() => onChange(tab.key)}
            className={`rounded-lg px-3.5 py-2 text-xs font-semibold transition-all focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#168653] sm:text-sm ${
              selected
                ? "bg-white text-[#174B35] shadow-xs"
                : "text-[#64748B] hover:text-[#1E2933]"
            }`}
          >
            {tab.label}
          </button>
        );
      })}
    </div>
  );
}

export interface BreadcrumbItem {
  label: string;
  href?: string;
}

export function FarmerBreadcrumbs({ items }: { items: BreadcrumbItem[] }) {
  return (
    <nav aria-label="Breadcrumb" className="flex flex-wrap items-center gap-1.5 text-xs">
      {items.map((item, idx) => {
        const isLast = idx === items.length - 1;
        return (
          <span key={`${item.label}-${idx}`} className="inline-flex items-center gap-1.5">
            {idx > 0 && (
              <ChevronRight className="h-3.5 w-3.5 text-[#64748B]/70" aria-hidden="true" />
            )}
            {item.href && !isLast ? (
              <Link
                href={item.href}
                className="font-medium text-[#64748B] transition-colors hover:text-[#174B35]"
              >
                {item.label}
              </Link>
            ) : (
              <span
                aria-current={isLast ? "page" : undefined}
                className={isLast ? "font-semibold text-[#174B35]" : "text-[#64748B]"}
              >
                {item.label}
              </span>
            )}
          </span>
        );
      })}
    </nav>
  );
}

export function FarmerPageHeader({
  title,
  description,
  breadcrumbs,
  actions,
  badge,
}: {
  title: string;
  description?: string;
  breadcrumbs?: BreadcrumbItem[];
  actions?: React.ReactNode;
  badge?: React.ReactNode;
}) {
  return (
    <div className="mb-6 flex flex-col justify-between gap-4 border-b border-[#E5EAE5] pb-5 sm:flex-row sm:items-end">
      <div className="min-w-0">
        {breadcrumbs && breadcrumbs.length > 0 && (
          <div className="mb-2">
            <FarmerBreadcrumbs items={breadcrumbs} />
          </div>
        )}
        <div className="flex flex-wrap items-center gap-2.5">
          <h1 className="text-2xl font-bold tracking-tight text-[#1E2933] sm:text-[1.75rem]">
            {title}
          </h1>
          {badge}
        </div>
        {description && (
          <p className="mt-1.5 max-w-2xl text-sm leading-relaxed text-[#64748B]">
            {description}
          </p>
        )}
      </div>
      {actions && <div className="flex shrink-0 flex-wrap gap-2.5">{actions}</div>}
    </div>
  );
}

export function FarmerDropdownMenu({
  trigger,
  align = "right",
  children,
}: {
  trigger: (props: { open: boolean; toggle: () => void }) => React.ReactNode;
  align?: "left" | "right";
  children: (close: () => void) => React.ReactNode;
}) {
  const [open, setOpen] = useState(false);
  const rootRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    const onPointer = (event: MouseEvent) => {
      if (rootRef.current && !rootRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    };
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") setOpen(false);
    };
    document.addEventListener("mousedown", onPointer);
    document.addEventListener("keydown", onKey);
    return () => {
      document.removeEventListener("mousedown", onPointer);
      document.removeEventListener("keydown", onKey);
    };
  }, []);

  return (
    <div ref={rootRef} className="relative inline-block">
      {trigger({ open, toggle: () => setOpen((prev) => !prev) })}
      {open && (
        <div
          className={`kn-dropdown-in absolute top-full z-50 mt-2 min-w-52 rounded-2xl border border-[#E5EAE5] bg-white p-2 shadow-[0_18px_40px_-14px_rgba(23,75,53,0.2)] ${
            align === "right" ? "right-0" : "left-0"
          }`}
        >
          {children(() => setOpen(false))}
        </div>
      )}
    </div>
  );
}

export function FarmerConfirmDialog({
  open,
  title,
  description,
  confirmLabel,
  cancelLabel,
  onConfirm,
  onCancel,
  destructive = false,
}: {
  open: boolean;
  title: string;
  description: string;
  confirmLabel: string;
  cancelLabel: string;
  onConfirm: () => void;
  onCancel: () => void;
  destructive?: boolean;
}) {
  useEffect(() => {
    if (!open) return;
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape") onCancel();
    };
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [open, onCancel]);

  if (!open) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="kn-confirm-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-[#174B35]/35 p-4 backdrop-blur-[2px]"
    >
      <div className="w-full max-w-md rounded-2xl border border-[#E5EAE5] bg-white p-6 shadow-2xl">
        <h2 id="kn-confirm-title" className="text-lg font-bold text-[#1E2933]">
          {title}
        </h2>
        <p className="mt-2 text-sm leading-relaxed text-[#64748B]">{description}</p>
        <div className="mt-6 flex flex-col-reverse gap-2.5 sm:flex-row sm:justify-end">
          <FarmerButton variant="secondary" onClick={onCancel}>
            {cancelLabel}
          </FarmerButton>
          <FarmerButton
            variant={destructive ? "danger" : "primary"}
            onClick={onConfirm}
          >
            {confirmLabel}
          </FarmerButton>
        </div>
      </div>
    </div>
  );
}

export function FarmerEmptyState({
  icon: Icon = Info,
  title,
  subtitle,
  action,
}: {
  icon?: LucideIcon;
  title: string;
  subtitle: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="flex flex-col items-center justify-center rounded-2xl border border-[#E5EAE5] bg-white px-6 py-10 text-center">
      <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-[#EAF7EF] text-[#168653]">
        <Icon className="h-5 w-5" />
      </div>
      <p className="mt-3.5 text-sm font-semibold text-[#1E2933]">{title}</p>
      <p className="mt-1.5 max-w-md text-xs leading-relaxed text-[#64748B]">
        {subtitle}
      </p>
      {action && <div className="mt-5">{action}</div>}
    </div>
  );
}

export function FarmerLoadingState({ rows = 3 }: { rows?: number }) {
  return (
    <div className="space-y-3" aria-busy="true">
      {Array.from({ length: rows }).map((_, idx) => (
        <div
          key={idx}
          className="flex items-center justify-between rounded-2xl border border-[#E5EAE5] bg-white p-4 motion-safe:animate-pulse"
        >
          <div className="space-y-2">
            <div className="h-4 w-36 rounded bg-slate-200/80" />
            <div className="h-3 w-52 rounded bg-slate-200/60" />
          </div>
          <div className="h-7 w-20 rounded-full bg-[#EAF7EF]" />
        </div>
      ))}
    </div>
  );
}

export function FarmerErrorState({
  title,
  subtitle,
  retryLabel,
  onRetry,
}: {
  title: string;
  subtitle: string;
  retryLabel: string;
  onRetry?: () => void;
}) {
  return (
    <div className="flex flex-col items-center justify-center rounded-2xl border border-rose-200 bg-white px-6 py-10 text-center">
      <div className="flex h-12 w-12 items-center justify-center rounded-2xl bg-rose-50 text-rose-600">
        <AlertCircle className="h-5 w-5" />
      </div>
      <p className="mt-3.5 text-sm font-semibold text-[#1E2933]">{title}</p>
      <p className="mt-1.5 max-w-md text-xs leading-relaxed text-[#64748B]">
        {subtitle}
      </p>
      {onRetry && (
        <div className="mt-5">
          <FarmerButton onClick={onRetry}>
            <RefreshCw className="h-4 w-4" />
            {retryLabel}
          </FarmerButton>
        </div>
      )}
    </div>
  );
}

export function FarmerFeedbackBanner({
  tone = "info",
  message,
  onDismiss,
}: {
  tone?: "success" | "error" | "info";
  message: string;
  onDismiss?: () => void;
}) {
  const styles =
    tone === "success"
      ? "border-emerald-200 bg-[#EAF7EF] text-[#174B35]"
      : tone === "error"
        ? "border-rose-200 bg-rose-50 text-rose-700"
        : "border-[#E5EAE5] bg-white text-[#1E2933]";
  const Icon = tone === "success" ? CheckCircle2 : tone === "error" ? AlertCircle : Info;

  return (
    <div
      role={tone === "error" ? "alert" : "status"}
      className={`flex items-center justify-between gap-3 rounded-xl border px-4 py-3 text-sm ${styles}`}
    >
      <div className="flex items-center gap-2.5">
        <Icon className="h-4 w-4 shrink-0" />
        <span>{message}</span>
      </div>
      {onDismiss && (
        <button
          type="button"
          onClick={onDismiss}
          className="rounded-lg p-1 opacity-70 transition hover:opacity-100"
        >
          <X className="h-4 w-4" />
        </button>
      )}
    </div>
  );
}
