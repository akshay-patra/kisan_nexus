"use client";

import React, { useCallback, useEffect, useState } from "react";
import { RefreshCw } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import type { Locale } from "@/i18n/config";
import {
  getUserPreferences,
  updateUserPreferences,
  type UserPreferenceDto,
} from "@/lib/farmerStage9Api";

export default function GeneralSettingsModule() {
  const t = useTranslations();
  const { setLocale } = useI18n();
  const [prefs, setPrefs] = useState<UserPreferenceDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [savedMsg, setSavedMsg] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setPrefs(await getUserPreferences());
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
      const updated = await updateUserPreferences({
        preferredLanguage: prefs.preferredLanguage,
        dateFormat: prefs.dateFormat,
        numberFormat: prefs.numberFormat,
        currencyDisplay: prefs.currencyDisplay,
        timezone: prefs.timezone,
        profilePublic: prefs.profilePublic,
        allowBuyerMessages: prefs.allowBuyerMessages,
        highContrast: prefs.highContrast,
      });
      setPrefs(updated);
      if (
        updated.preferredLanguage === "en" ||
        updated.preferredLanguage === "hi" ||
        updated.preferredLanguage === "mr"
      ) {
        setLocale(updated.preferredLanguage as Locale);
      }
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
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage9.settings.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage9.settings.subtitle")}</p>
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
          {t("farmer.stage9.settings.saved")}
        </div>
      )}

      {prefs && (
        <form onSubmit={(e) => void handleSave(e)} className="rounded-2xl border border-[#E5EAE5] bg-white p-6 space-y-4">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
            <label className="block text-xs font-semibold text-[#64748B]">
              {t("farmer.stage9.settings.language")}
              <select
                value={prefs.preferredLanguage}
                onChange={(e) => setPrefs({ ...prefs, preferredLanguage: e.target.value })}
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm text-[#1E2933]"
              >
                <option value="en">English</option>
                <option value="hi">हिन्दी (Hindi)</option>
                <option value="mr">मराठी (Marathi)</option>
              </select>
            </label>

            <label className="block text-xs font-semibold text-[#64748B]">
              {t("farmer.stage9.settings.dateFormat")}
              <select
                value={prefs.dateFormat}
                onChange={(e) => setPrefs({ ...prefs, dateFormat: e.target.value })}
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm text-[#1E2933]"
              >
                <option value="DD/MM/YYYY">DD/MM/YYYY</option>
                <option value="YYYY-MM-DD">YYYY-MM-DD</option>
              </select>
            </label>

            <label className="block text-xs font-semibold text-[#64748B]">
              {t("farmer.stage9.settings.numberFormat")}
              <select
                value={prefs.numberFormat}
                onChange={(e) => setPrefs({ ...prefs, numberFormat: e.target.value })}
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm text-[#1E2933]"
              >
                <option value="en-IN">Indian (1,00,000.00)</option>
                <option value="en-US">International (100,000.00)</option>
              </select>
            </label>

            <label className="block text-xs font-semibold text-[#64748B]">
              {t("farmer.stage9.settings.timezone")}
              <input
                type="text"
                value={prefs.timezone}
                onChange={(e) => setPrefs({ ...prefs, timezone: e.target.value })}
                className="mt-1 w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm text-[#1E2933]"
              />
            </label>
          </div>

          <div className="space-y-2.5 pt-2">
            <label className="flex items-center gap-2 text-sm text-[#1E2933]">
              <input
                type="checkbox"
                checked={prefs.profilePublic}
                onChange={(e) => setPrefs({ ...prefs, profilePublic: e.target.checked })}
              />
              {t("farmer.stage9.settings.profilePublic")}
            </label>
            <label className="flex items-center gap-2 text-sm text-[#1E2933]">
              <input
                type="checkbox"
                checked={prefs.allowBuyerMessages}
                onChange={(e) => setPrefs({ ...prefs, allowBuyerMessages: e.target.checked })}
              />
              {t("farmer.stage9.settings.allowBuyerMessages")}
            </label>
            <label className="flex items-center gap-2 text-sm text-[#1E2933]">
              <input
                type="checkbox"
                checked={prefs.highContrast}
                onChange={(e) => setPrefs({ ...prefs, highContrast: e.target.checked })}
              />
              {t("farmer.stage9.settings.highContrast")}
            </label>
          </div>

          <button
            type="submit"
            disabled={saving}
            className="rounded-xl bg-[#174B35] px-5 py-2.5 text-sm font-semibold text-white hover:bg-[#168653] disabled:opacity-60"
          >
            {saving ? t("farmer.stage9.common.saving") : t("farmer.stage9.common.save")}
          </button>
        </form>
      )}
    </div>
  );
}
