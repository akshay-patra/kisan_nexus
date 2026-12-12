"use client";

import React, { useCallback, useEffect, useState } from "react";
import { RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  getNotificationPreferences,
  updateNotificationPreferences,
  type NotificationPreferenceDto,
} from "@/lib/farmerStage9Api";

export default function NotificationPrefsModule() {
  const t = useTranslations();
  const [prefs, setPrefs] = useState<NotificationPreferenceDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [savedMsg, setSavedMsg] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setPrefs(await getNotificationPreferences());
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    } finally {
      setLoading(false);
    }
  }, [t]);

  useEffect(() => {
    let cancelled = false;
    void Promise.resolve().then(async () => {
      if (!cancelled) await load();
    });
    return () => {
      cancelled = true;
    };
  }, [load]);

  async function handleSave(e: React.FormEvent) {
    e.preventDefault();
    if (!prefs) return;
    setSaving(true);
    setSavedMsg(false);
    setError(null);
    try {
      const updated = await updateNotificationPreferences({
        inAppEnabled: prefs.inAppEnabled,
        emailEnabled: prefs.emailEnabled,
        smsEnabled: prefs.smsEnabled,
        pushEnabled: prefs.pushEnabled,
        buyerInquiriesEnabled: prefs.buyerInquiriesEnabled,
        negotiationsEnabled: prefs.negotiationsEnabled,
        ordersEnabled: prefs.ordersEnabled,
        deliveryUpdatesEnabled: prefs.deliveryUpdatesEnabled,
        paymentUpdatesEnabled: prefs.paymentUpdatesEnabled,
        settlementUpdatesEnabled: prefs.settlementUpdatesEnabled,
        supplyVerificationEnabled: prefs.supplyVerificationEnabled,
        supportTicketsEnabled: prefs.supportTicketsEnabled,
        announcementsEnabled: prefs.announcementsEnabled,
      });
      setPrefs(updated);
      setSavedMsg(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage9.notifPrefs.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage9.notifPrefs.subtitle")}</p>
        </div>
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

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}
      {savedMsg && (
        <div className="rounded-2xl border border-[#B6EBD0] bg-[#EAF7EF] px-4 py-3 text-sm text-[#174B35]">
          {t("farmer.stage9.notifPrefs.saved")}
        </div>
      )}

      {prefs && (
        <form onSubmit={(e) => void handleSave(e)} className="grid grid-cols-1 gap-6 lg:grid-cols-2">
          <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
            <h2 className="text-base font-bold text-[#174B35]">{t("farmer.stage9.notifPrefs.channelsTitle")}</h2>
            <label className="flex items-center justify-between text-sm">
              <span>{t("farmer.stage9.notifPrefs.inApp")}</span>
              <input type="checkbox" checked={prefs.inAppEnabled} onChange={(e) => setPrefs({ ...prefs, inAppEnabled: e.target.checked })} />
            </label>
            <label className="flex items-center justify-between text-sm">
              <span>{t("farmer.stage9.notifPrefs.email")}</span>
              <input type="checkbox" checked={prefs.emailEnabled} onChange={(e) => setPrefs({ ...prefs, emailEnabled: e.target.checked })} />
            </label>
            <label className="flex items-center justify-between text-sm text-[#64748B]">
              <span>{t("farmer.stage9.notifPrefs.sms")}</span>
              <input type="checkbox" disabled={!prefs.smsProviderConfigured} checked={prefs.smsEnabled} onChange={(e) => setPrefs({ ...prefs, smsEnabled: e.target.checked })} />
            </label>
            <label className="flex items-center justify-between text-sm text-[#64748B]">
              <span>{t("farmer.stage9.notifPrefs.push")}</span>
              <input type="checkbox" disabled={!prefs.pushProviderConfigured} checked={prefs.pushEnabled} onChange={(e) => setPrefs({ ...prefs, pushEnabled: e.target.checked })} />
            </label>
          </div>

          <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
            <h2 className="text-base font-bold text-[#174B35]">{t("farmer.stage9.notifPrefs.categoriesTitle")}</h2>
            {[
              ["buyerInquiriesEnabled", t("farmer.stage9.notifPrefs.buyerInquiries")],
              ["negotiationsEnabled", t("farmer.stage9.notifPrefs.negotiations")],
              ["ordersEnabled", t("farmer.stage9.notifPrefs.orders")],
              ["deliveryUpdatesEnabled", t("farmer.stage9.notifPrefs.delivery")],
              ["paymentUpdatesEnabled", t("farmer.stage9.notifPrefs.payments")],
              ["settlementUpdatesEnabled", t("farmer.stage9.notifPrefs.settlements")],
              ["supplyVerificationEnabled", t("farmer.stage9.notifPrefs.supply")],
              ["supportTicketsEnabled", t("farmer.stage9.notifPrefs.support")],
              ["announcementsEnabled", t("farmer.stage9.notifPrefs.announcements")],
            ].map(([key, label]) => (
              <label key={key} className="flex items-center justify-between text-sm">
                <span>{label}</span>
                <input
                  type="checkbox"
                  checked={Boolean(prefs[key as keyof NotificationPreferenceDto])}
                  onChange={(e) => setPrefs({ ...prefs, [key]: e.target.checked })}
                />
              </label>
            ))}
          </div>

          <div className="lg:col-span-2">
            <button
              type="submit"
              disabled={saving}
              className="rounded-xl bg-[#174B35] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#168653] disabled:opacity-60"
            >
              {saving ? t("farmer.stage9.common.saving") : t("farmer.stage9.common.save")}
            </button>
          </div>
        </form>
      )}
    </div>
  );
}
