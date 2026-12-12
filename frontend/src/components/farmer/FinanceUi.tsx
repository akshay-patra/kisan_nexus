"use client";

import React from "react";
import { AlertCircle, CheckCircle2 } from "lucide-react";
import type { GatewayStatusDto } from "@/lib/farmerStage8Api";

export function formatInr(amount: number | null | undefined, currency = "INR"): string {
  if (amount == null || Number.isNaN(Number(amount))) return "₹0.00";
  try {
    return new Intl.NumberFormat("en-IN", {
      style: "currency",
      currency: currency || "INR",
      maximumFractionDigits: 2,
    }).format(Number(amount));
  } catch {
    return `₹${Number(amount).toFixed(2)}`;
  }
}

export function formatDateTime(iso: string | null | undefined): string {
  if (!iso) return "—";
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  return d.toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
}

export function GatewayStatusBanner({
  status,
  title,
}: {
  status: GatewayStatusDto;
  title: string;
}) {
  if (status.configured) {
    return (
      <div className="flex items-start gap-3 rounded-2xl border border-[#B6EBD0] bg-[#EAF7EF] p-4 text-sm text-[#174B35]">
        <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-[#168653]" />
        <div>
          <p className="font-semibold">{title}: {status.provider}</p>
          <p className="text-xs text-[#174B35]/80">{status.message}</p>
        </div>
      </div>
    );
  }
  return (
    <div className="flex items-start gap-3 rounded-2xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
      <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-amber-700" />
      <div>
        <p className="font-semibold">{title}: {status.provider}</p>
        <p className="text-xs text-amber-800">{status.message}</p>
      </div>
    </div>
  );
}

export function FinanceKpiCard({
  label,
  value,
  tone = "default",
  icon,
}: {
  label: string;
  value: string;
  tone?: "default" | "green" | "amber";
  icon?: React.ReactNode;
}) {
  const badgeTone =
    tone === "green"
      ? "bg-[#EAF7EF] text-[#168653]"
      : tone === "amber"
      ? "bg-amber-50 text-amber-700"
      : "bg-[#F6F8F5] text-[#174B35]";
  return (
    <div className="rounded-2xl border border-[#E5EAE5] bg-white p-4 shadow-xs">
      <div className="flex items-center justify-between gap-2">
        <p className="text-xs font-medium text-[#64748B]">{label}</p>
        {icon && <div className={`flex h-8 w-8 items-center justify-center rounded-xl ${badgeTone}`}>{icon}</div>}
      </div>
      <p className="mt-2 text-xl font-bold text-[#1E2933]">{value}</p>
    </div>
  );
}

export function FinanceStatusBadge({ status }: { status: string }) {
  const s = status.toUpperCase();
  const tone =
    s === "SUCCESSFUL" || s === "COMPLETED" || s === "VERIFIED" || s === "PAID" || s === "APPROVED" || s === "RESOLVED"
      ? "bg-[#EAF7EF] text-[#168653] border-[#B6EBD0]"
      : s === "FAILED" || s === "REJECTED" || s === "CANCELLED" || s === "REVERSED"
      ? "bg-rose-50 text-rose-700 border-rose-200"
      : s === "PROCESSING" || s === "INITIATED" || s === "PENDING" || s === "UNDER_REVIEW" || s === "ELIGIBLE"
      ? "bg-amber-50 text-amber-800 border-amber-200"
      : "bg-slate-100 text-slate-700 border-slate-200";
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${tone}`}>
      {status}
    </span>
  );
}
