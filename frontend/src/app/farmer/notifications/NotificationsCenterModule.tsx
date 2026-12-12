"use client";

import React, { useCallback, useEffect, useState } from "react";
import Link from "next/link";
import { Archive, Bell, CheckCheck, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  archiveNotification,
  getFarmerNotifications,
  markAllNotificationsRead,
  markNotificationRead,
  type NotificationFeedDto,
} from "@/lib/farmerStage9Api";
import { formatDateTime } from "@/components/farmer/FinanceUi";

export default function NotificationsCenterModule() {
  const t = useTranslations();
  const [data, setData] = useState<NotificationFeedDto | null>(null);
  const [category, setCategory] = useState("ALL");
  const [unreadOnly, setUnreadOnly] = useState(false);
  const [includeArchived, setIncludeArchived] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setData(await getFarmerNotifications({ category, unreadOnly, includeArchived }));
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [category, unreadOnly, includeArchived, t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await load();
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  async function handleMarkAll() {
    await markAllNotificationsRead();
    await load();
  }

  async function handleRead(id: number) {
    await markNotificationRead(id);
    await load();
  }

  async function handleArchive(id: number) {
    await archiveNotification(id);
    await load();
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">
            {t("farmer.stage9.notifications.title")}
          </h1>
          <p className="mt-1 text-sm text-[#64748B]">
            {t("farmer.stage9.notifications.subtitle")}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => void handleMarkAll()}
            className="inline-flex items-center gap-1.5 rounded-xl border border-[#D4E6DA] bg-white px-3.5 py-2 text-sm font-semibold text-[#174B35] hover:bg-[#EAF7EF]"
          >
            <CheckCheck className="h-4 w-4" />
            {t("farmer.stage9.notifications.markAllRead")}
          </button>
          <button
            type="button"
            onClick={() => void load()}
            disabled={loading}
            className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
          >
            <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
            {t("farmer.stage9.common.refresh")}
          </button>
        </div>
      </div>

      <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-[#E5EAE5] bg-white p-4 text-sm">
        <span className="rounded-full bg-[#EAF7EF] px-3 py-1 text-xs font-bold text-[#168653]">
          {t("farmer.stage9.notifications.unreadCount")}: {data?.unreadCount ?? 0}
        </span>
        <select
          value={category}
          onChange={(e) => setCategory(e.target.value)}
          className="rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-1.5 text-sm"
        >
          <option value="ALL">{t("farmer.stage9.notifications.allCategories")}</option>
          <option value="ORDERS">ORDERS</option>
          <option value="MESSAGES">MESSAGES</option>
          <option value="SUPPORT">SUPPORT</option>
          <option value="SECURITY">SECURITY</option>
          <option value="SYSTEM">SYSTEM</option>
        </select>
        <label className="inline-flex items-center gap-1.5 text-xs font-medium text-[#1E2933]">
          <input
            type="checkbox"
            checked={unreadOnly}
            onChange={(e) => setUnreadOnly(e.target.checked)}
          />
          {t("farmer.stage9.notifications.unreadOnly")}
        </label>
        <label className="inline-flex items-center gap-1.5 text-xs font-medium text-[#1E2933]">
          <input
            type="checkbox"
            checked={includeArchived}
            onChange={(e) => setIncludeArchived(e.target.checked)}
          />
          {t("farmer.stage9.notifications.includeArchived")}
        </label>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      {!data || data.items.length === 0 ? (
        <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
          <Bell className="mx-auto h-10 w-10 text-[#168653]/60" />
          <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage9.notifications.empty")}</p>
        </div>
      ) : (
        <div className="space-y-3">
          {data.items.map((n) => (
            <div
              key={n.id}
              className={`rounded-2xl border p-4 transition ${
                n.readAt ? "border-[#E5EAE5] bg-white" : "border-[#168653]/40 bg-[#EAF7EF]/40"
              }`}
            >
              <div className="flex flex-wrap items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <span className="rounded-full bg-[#F6F8F5] px-2 py-0.5 text-[11px] font-semibold text-[#174B35]">
                      {n.category}
                    </span>
                    <span className="text-xs text-[#64748B]">{formatDateTime(n.createdAt)}</span>
                  </div>
                  <h3 className="mt-1 text-sm font-bold text-[#1E2933]">{n.title}</h3>
                  <p className="mt-0.5 text-sm text-[#64748B]">{n.body}</p>
                </div>
                <div className="flex items-center gap-2">
                  {n.relatedRoute && (
                    <Link
                      href={n.relatedRoute}
                      className="rounded-xl border border-[#D4E6DA] px-2.5 py-1 text-xs font-semibold text-[#168653] hover:bg-[#EAF7EF]"
                    >
                      Open
                    </Link>
                  )}
                  {!n.readAt && (
                    <button
                      type="button"
                      onClick={() => void handleRead(n.id)}
                      className="rounded-xl bg-[#168653] px-2.5 py-1 text-xs font-semibold text-white"
                    >
                      {t("farmer.stage9.notifications.markRead")}
                    </button>
                  )}
                  {!n.archivedAt && (
                    <button
                      type="button"
                      onClick={() => void handleArchive(n.id)}
                      className="inline-flex items-center gap-1 rounded-xl border border-[#E5EAE5] px-2.5 py-1 text-xs text-[#64748B] hover:bg-[#F6F8F5]"
                    >
                      <Archive className="h-3.5 w-3.5" />
                      {t("farmer.stage9.notifications.archive")}
                    </button>
                  )}
                </div>
              </div>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
