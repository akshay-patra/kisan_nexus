"use client";

import { useCallback, useEffect, useState } from "react";
import { RotateCcw } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  FarmerButton,
  FarmerSearchField,
  FarmerStatusBadge,
} from "@/components/farmer/FarmerUi";
import {
  fetchNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  statusBadgeTone,
  type NotificationItem,
} from "@/lib/farmerPortalApi";
import { isQuantityUnit } from "@/lib/quantityUnits";

function toIntlLocale(locale: string): string {
  if (locale === "hi") return "hi-IN";
  if (locale === "mr") return "mr-IN";
  return "en-IN";
}

export function formatNumber(
  value: number | null | undefined,
  locale: string,
  maxFractionDigits = 2
): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return "0";
  }
  return new Intl.NumberFormat(toIntlLocale(locale), {
    maximumFractionDigits: maxFractionDigits,
  }).format(value);
}

export function formatInr(
  value: number | null | undefined,
  locale: string,
  maxFractionDigits = 0
): string {
  if (value === null || value === undefined || Number.isNaN(value)) {
    return "₹0";
  }
  return new Intl.NumberFormat(toIntlLocale(locale), {
    style: "currency",
    currency: "INR",
    maximumFractionDigits: maxFractionDigits,
  }).format(value);
}

export function inDateRange(
  isoDate: string | null | undefined,
  fromDate: string,
  toDate: string
): boolean {
  if (!fromDate && !toDate) return true;
  if (!isoDate) return false;
  const day = isoDate.slice(0, 10);
  if (fromDate && day < fromDate) return false;
  if (toDate && day > toDate) return false;
  return true;
}

export function getGreetingTranslationKey():
  | "greetingMorning"
  | "greetingAfternoon"
  | "greetingEvening" {
  const hour = new Date().getHours();
  if (hour < 12) return "greetingMorning";
  if (hour < 17) return "greetingAfternoon";
  return "greetingEvening";
}

export function Stage3StatusBadge({ status }: { status: string }) {
  const t = useTranslations("farmer.stage3");
  const knownStatuses = new Set([
    "AVAILABLE",
    "RESERVED",
    "PARTIALLY_ALLOCATED",
    "SOLD",
    "CANCELLED",
    "EXPIRED",
    "PENDING",
    "CONFIRMED",
    "AGGREGATING",
    "DISPATCHED",
    "DELIVERED",
    "VERIFIED",
    "REJECTED",
    "SUGGESTED",
    "VIEWED",
    "ACCEPTED",
    "CONVERTED",
    "DRAFT",
    "PENDING_VERIFICATION",
    "PAUSED",
    "PREPARING",
    "READY_FOR_PICKUP",
    "PICKUP_SCHEDULED",
    "PICKED_UP",
    "IN_TRANSIT",
    "COMPLETED",
    "DELIVERY_FAILED",
    "CANCELLATION_REQUESTED",
    "DISPUTED",
    "ON_HOLD",
    "HIGH",
    "MEDIUM",
    "LOW",
    "YES",
    "NO",
  ]);
  const label = knownStatuses.has(status) ? t(`statuses.${status}`) : status;
  return <FarmerStatusBadge tone={statusBadgeTone(status)}>{label}</FarmerStatusBadge>;
}

export function formatUnitLabel(unit: string, t: (key: string) => string): string {
  if (isQuantityUnit(unit)) {
    return t(`statuses.${unit}`);
  }
  return unit.toLowerCase();
}

export function Stage3FilterBar({
  searchValue,
  onSearchChange,
  searchPlaceholder,
  extraControls,
  shownCount,
  totalCount,
  onReset,
}: {
  searchValue?: string;
  onSearchChange?: (val: string) => void;
  searchPlaceholder?: string;
  extraControls?: React.ReactNode;
  shownCount: number;
  totalCount: number;
  onReset: () => void;
}) {
  const t = useTranslations("farmer.stage3");

  return (
    <div className="mb-6 rounded-2xl border border-[#E5EAE5] bg-white p-4 shadow-[0_2px_10px_-4px_rgba(23,75,53,0.04)]">
      <div className="grid grid-cols-1 gap-3 md:grid-cols-12 md:items-end">
        {onSearchChange && (
          <div className="md:col-span-4">
            <FarmerSearchField
              value={searchValue ?? ""}
              onChange={onSearchChange}
              placeholder={searchPlaceholder ?? t("filters.searchPlaceholder")}
            />
          </div>
        )}
        {extraControls}
      </div>
      <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-[#E5EAE5]/70 pt-3 text-xs text-[#64748B]">
        <span>{t("filters.showingCount", { shown: shownCount, total: totalCount })}</span>
        <FarmerButton variant="ghost" size="sm" onClick={onReset}>
          <RotateCcw className="h-3.5 w-3.5" />
          {t("filters.reset")}
        </FarmerButton>
      </div>
    </div>
  );
}

export function useFarmerNotificationsPanel() {
  const { authUser, authLoading } = useI18n();
  const [items, setItems] = useState<NotificationItem[]>([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(false);

  const userId = authUser?.id ?? null;

  const refresh = useCallback(async () => {
    if (!userId) return;
    setLoading(true);
    try {
      const res = await fetchNotifications();
      setItems(res.items);
      setUnreadCount(res.unreadCount);
    } catch {
      setItems([]);
      setUnreadCount(0);
    } finally {
      setLoading(false);
    }
  }, [userId]);

  useEffect(() => {
    if (authLoading || !userId) return;
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (cancelled) return;
      await refresh();
    });
    return () => {
      cancelled = true;
    };
  }, [authLoading, userId, refresh]);

  const handleMarkRead = useCallback(async (id: number) => {
    try {
      const updated = await markNotificationRead(id);
      setItems((prev) =>
        prev.map((item) => (item.id === id ? updated : item))
      );
      setUnreadCount((prev) => Math.max(0, prev - 1));
    } catch {
      // ignore failed mark-read and let user retry
    }
  }, []);

  const handleMarkAllRead = useCallback(async () => {
    try {
      await markAllNotificationsRead();
      const nowIso = new Date().toISOString();
      setItems((prev) =>
        prev.map((item) =>
          item.readAt ? item : { ...item, readAt: nowIso }
        )
      );
      setUnreadCount(0);
    } catch {
      // ignore failed mark-all
    }
  }, []);

  return {
    items,
    unreadCount,
    loading,
    refresh,
    handleMarkRead,
    handleMarkAllRead,
  };
}
