"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import { Bell, CheckCircle2, Globe, ShieldCheck, Sliders } from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  fetchBuyerFullProfile,
  fetchBuyerNotificationPrefs,
  fetchBuyerPreferences,
  updateBuyerNotificationPrefs,
  updateBuyerPreferences,
  type BuyerFullProfileDto,
  type NotificationPreferenceDto,
  type UserPreferenceDto,
} from "@/lib/buyerStage4Api";
import {
  BuyerButton,
  BuyerErrorState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";

export default function BuyerSettingsPage() {
  const { formatDate } = useI18n();
  const tSettings = useTranslations("buyer.profile.settings");
  const tActions = useTranslations("buyer.profile.actions");
  const tCommon = useTranslations("common");

  const [profile, setProfile] = useState<BuyerFullProfileDto | null>(null);
  const [prefs, setPrefs] = useState<UserPreferenceDto | null>(null);
  const [notifPrefs, setNotifPrefs] = useState<NotificationPreferenceDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [savingPrefs, setSavingPrefs] = useState(false);
  const [savingNotifs, setSavingNotifs] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const loadAll = useCallback(async () => {
    try {
      const [p, u, n] = await Promise.all([
        fetchBuyerFullProfile(),
        fetchBuyerPreferences(),
        fetchBuyerNotificationPrefs(),
      ]);
      setProfile(p);
      setPrefs(u);
      setNotifPrefs(n);
      setError(null);
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setLoading(false);
    }
  }, [tCommon]);

  useEffect(() => {
    let active = true;
    (async () => {
      try {
        const [p, u, n] = await Promise.all([
          fetchBuyerFullProfile(),
          fetchBuyerPreferences(),
          fetchBuyerNotificationPrefs(),
        ]);
        if (!active) return;
        setProfile(p);
        setPrefs(u);
        setNotifPrefs(n);
        setError(null);
      } catch (err) {
        if (!active) return;
        setError(err instanceof Error ? err.message : tCommon("retry"));
      } finally {
        if (active) setLoading(false);
      }
    })();
    return () => {
      active = false;
    };
  }, [tCommon]);

  async function handleSavePreferences(e: FormEvent) {
    e.preventDefault();
    if (!prefs) return;
    setSavingPrefs(true);
    setError(null);
    setNotice(null);
    try {
      const updated = await updateBuyerPreferences({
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
      setNotice(tActions("saved"));
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setSavingPrefs(false);
    }
  }

  async function handleSaveNotificationPrefs(e: FormEvent) {
    e.preventDefault();
    if (!notifPrefs) return;
    setSavingNotifs(true);
    setError(null);
    setNotice(null);
    try {
      const updated = await updateBuyerNotificationPrefs({
        inAppEnabled: notifPrefs.inAppEnabled,
        emailEnabled: notifPrefs.emailEnabled,
        smsEnabled: notifPrefs.smsEnabled,
        pushEnabled: notifPrefs.pushEnabled,
        buyerInquiriesEnabled: notifPrefs.buyerInquiriesEnabled,
        negotiationsEnabled: notifPrefs.negotiationsEnabled,
        ordersEnabled: notifPrefs.ordersEnabled,
        deliveryUpdatesEnabled: notifPrefs.deliveryUpdatesEnabled,
        paymentUpdatesEnabled: notifPrefs.paymentUpdatesEnabled,
        settlementUpdatesEnabled: notifPrefs.settlementUpdatesEnabled,
        supplyVerificationEnabled: notifPrefs.supplyVerificationEnabled,
        supportTicketsEnabled: notifPrefs.supportTicketsEnabled,
        announcementsEnabled: notifPrefs.announcementsEnabled,
      });
      setNotifPrefs(updated);
      setNotice(tActions("saved"));
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setSavingNotifs(false);
    }
  }

  return (
    <div className="mx-auto max-w-6xl space-y-6 p-4 sm:p-6 lg:p-8">
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <BuyerSectionHeader
          eyebrow="Account Management"
          title={tSettings("title")}
          subtitle={tSettings("subtitle")}
          action={
            <BuyerButton href="/buyer/security" variant="secondary" size="sm">
              <ShieldCheck className="h-4 w-4" />
              {tSettings("securitySettings")}
            </BuyerButton>
          }
        />
      </section>

      {error && (
        <BuyerErrorState
          message={error}
          onRetry={loadAll}
          retryLabel={tCommon("retry")}
        />
      )}

      {notice && (
        <div className="flex items-center gap-2 rounded-xl border border-[#168653]/25 bg-[#EAF7EF] px-4 py-3 text-sm font-medium text-[#174B35]">
          <CheckCircle2 className="h-4 w-4 shrink-0 text-[#168653]" />
          <span>{notice}</span>
        </div>
      )}

      {loading || !prefs || !notifPrefs ? (
        <div className="space-y-4">
          <div className="h-40 animate-pulse rounded-2xl border border-[#E5EAE5] bg-white" />
          <div className="h-64 animate-pulse rounded-2xl border border-[#E5EAE5] bg-white" />
        </div>
      ) : (
        <>
          {profile && (
            <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4">
              <div className="flex items-center gap-2 text-[#174B35]">
                <Sliders className="h-4 w-4" />
                <h2 className="text-base font-bold">{tSettings("accountInfo")}</h2>
              </div>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                <div className="rounded-xl bg-[#F6F8F5] p-3.5">
                  <p className="text-xs text-[#64748B]">Buyer ID</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">#{profile.buyerId}</p>
                </div>
                <div className="rounded-xl bg-[#F6F8F5] p-3.5">
                  <p className="text-xs text-[#64748B]">Organization</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933] truncate">
                    {profile.organizationName || profile.accountHolderName}
                  </p>
                </div>
                <div className="rounded-xl bg-[#F6F8F5] p-3.5">
                  <p className="text-xs text-[#64748B]">Account Status</p>
                  <div className="mt-1 flex items-center gap-2">
                    <BuyerStatusBadge status={profile.accountStatus} />
                  </div>
                </div>
                <div className="rounded-xl bg-[#F6F8F5] p-3.5">
                  <p className="text-xs text-[#64748B]">Member Since</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">
                    {formatDate(profile.memberSince)}
                  </p>
                </div>
              </div>
            </section>
          )}

          <form
            onSubmit={handleSavePreferences}
            className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-5"
          >
            <div className="flex items-center gap-2 text-[#174B35]">
              <Globe className="h-4 w-4" />
              <h2 className="text-base font-bold">{tSettings("privacyPreferences")}</h2>
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <label className="block space-y-1.5">
                <span className="text-xs font-semibold text-[#1E2933]">Language</span>
                <select
                  value={prefs.preferredLanguage}
                  onChange={(e) => setPrefs({ ...prefs, preferredLanguage: e.target.value })}
                  className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
                >
                  <option value="en">English (en)</option>
                  <option value="hi">Hindi (hi)</option>
                  <option value="mr">Marathi (mr)</option>
                </select>
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs font-semibold text-[#1E2933]">Date Format</span>
                <select
                  value={prefs.dateFormat}
                  onChange={(e) => setPrefs({ ...prefs, dateFormat: e.target.value })}
                  className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
                >
                  <option value="DD/MM/YYYY">DD/MM/YYYY</option>
                  <option value="YYYY-MM-DD">YYYY-MM-DD</option>
                  <option value="MM/DD/YYYY">MM/DD/YYYY</option>
                </select>
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs font-semibold text-[#1E2933]">Number Format</span>
                <select
                  value={prefs.numberFormat}
                  onChange={(e) => setPrefs({ ...prefs, numberFormat: e.target.value })}
                  className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
                >
                  <option value="en-IN">Indian (1,00,000)</option>
                  <option value="en-US">International (100,000)</option>
                </select>
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs font-semibold text-[#1E2933]">Timezone</span>
                <select
                  value={prefs.timezone}
                  onChange={(e) => setPrefs({ ...prefs, timezone: e.target.value })}
                  className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
                >
                  <option value="Asia/Kolkata">Asia/Kolkata (IST)</option>
                  <option value="UTC">UTC</option>
                </select>
              </label>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-3 pt-1">
              <label className="flex items-start gap-2.5 rounded-xl border border-[#E5EAE5] p-3.5 cursor-pointer hover:bg-[#F6F8F5]">
                <input
                  type="checkbox"
                  checked={prefs.profilePublic}
                  onChange={(e) => setPrefs({ ...prefs, profilePublic: e.target.checked })}
                  className="mt-0.5 h-4 w-4 rounded border-[#E5EAE5] text-[#174B35] focus:ring-[#168653]"
                />
                <span>
                  <span className="block text-sm font-semibold text-[#1E2933]">
                    Directory Visibility
                  </span>
                  <span className="block text-xs text-[#64748B]">
                    Allow verified farmers & FPOs to discover your business profile.
                  </span>
                </span>
              </label>

              <label className="flex items-start gap-2.5 rounded-xl border border-[#E5EAE5] p-3.5 cursor-pointer hover:bg-[#F6F8F5]">
                <input
                  type="checkbox"
                  checked={prefs.allowBuyerMessages}
                  onChange={(e) => setPrefs({ ...prefs, allowBuyerMessages: e.target.checked })}
                  className="mt-0.5 h-4 w-4 rounded border-[#E5EAE5] text-[#174B35] focus:ring-[#168653]"
                />
                <span>
                  <span className="block text-sm font-semibold text-[#1E2933]">
                    Direct Inquiries
                  </span>
                  <span className="block text-xs text-[#64748B]">
                    Receive procurement inquiries and negotiation messages.
                  </span>
                </span>
              </label>

              <label className="flex items-start gap-2.5 rounded-xl border border-[#E5EAE5] p-3.5 cursor-pointer hover:bg-[#F6F8F5]">
                <input
                  type="checkbox"
                  checked={prefs.highContrast}
                  onChange={(e) => setPrefs({ ...prefs, highContrast: e.target.checked })}
                  className="mt-0.5 h-4 w-4 rounded border-[#E5EAE5] text-[#174B35] focus:ring-[#168653]"
                />
                <span>
                  <span className="block text-sm font-semibold text-[#1E2933]">
                    High Contrast Preference
                  </span>
                  <span className="block text-xs text-[#64748B]">
                    Store accessibility display preference in your profile.
                  </span>
                </span>
              </label>
            </div>

            <div className="flex justify-end border-t border-[#E5EAE5] pt-4">
              <BuyerButton type="submit" disabled={savingPrefs}>
                {savingPrefs ? tActions("saving") : tActions("save")}
              </BuyerButton>
            </div>
          </form>

          <form
            onSubmit={handleSaveNotificationPrefs}
            className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-5"
          >
            <div className="flex items-center gap-2 text-[#174B35]">
              <Bell className="h-4 w-4" />
              <h2 className="text-base font-bold">{tSettings("communicationPrefs")}</h2>
            </div>

            <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-4">
              <label className="flex items-center justify-between rounded-xl border border-[#E5EAE5] p-3.5 cursor-pointer">
                <span className="text-sm font-semibold text-[#1E2933]">In-App Alerts</span>
                <input
                  type="checkbox"
                  checked={notifPrefs.inAppEnabled}
                  onChange={(e) =>
                    setNotifPrefs({ ...notifPrefs, inAppEnabled: e.target.checked })
                  }
                  className="h-4 w-4 rounded border-[#E5EAE5] text-[#174B35]"
                />
              </label>

              <label className="flex items-center justify-between rounded-xl border border-[#E5EAE5] p-3.5 cursor-pointer">
                <span className="text-sm font-semibold text-[#1E2933]">Email Alerts</span>
                <input
                  type="checkbox"
                  checked={notifPrefs.emailEnabled}
                  onChange={(e) =>
                    setNotifPrefs({ ...notifPrefs, emailEnabled: e.target.checked })
                  }
                  className="h-4 w-4 rounded border-[#E5EAE5] text-[#174B35]"
                />
              </label>

              <label className="flex items-center justify-between rounded-xl border border-[#E5EAE5] p-3.5 opacity-80">
                <span>
                  <span className="block text-sm font-semibold text-[#1E2933]">SMS Alerts</span>
                  {!notifPrefs.smsProviderConfigured && (
                    <span className="text-[11px] text-[#64748B]">Provider not configured</span>
                  )}
                </span>
                <input
                  type="checkbox"
                  checked={notifPrefs.smsEnabled}
                  disabled={!notifPrefs.smsProviderConfigured}
                  onChange={(e) =>
                    setNotifPrefs({ ...notifPrefs, smsEnabled: e.target.checked })
                  }
                  className="h-4 w-4 rounded border-[#E5EAE5] text-[#174B35]"
                />
              </label>

              <label className="flex items-center justify-between rounded-xl border border-[#E5EAE5] p-3.5 opacity-80">
                <span>
                  <span className="block text-sm font-semibold text-[#1E2933]">Push Alerts</span>
                  {!notifPrefs.pushProviderConfigured && (
                    <span className="text-[11px] text-[#64748B]">Provider not configured</span>
                  )}
                </span>
                <input
                  type="checkbox"
                  checked={notifPrefs.pushEnabled}
                  disabled={!notifPrefs.pushProviderConfigured}
                  onChange={(e) =>
                    setNotifPrefs({ ...notifPrefs, pushEnabled: e.target.checked })
                  }
                  className="h-4 w-4 rounded border-[#E5EAE5] text-[#174B35]"
                />
              </label>
            </div>

            <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2 lg:grid-cols-3 pt-1">
              {(
                [
                  ["buyerInquiriesEnabled", "Supplier Inquiries"],
                  ["negotiationsEnabled", "Offer Negotiations"],
                  ["ordersEnabled", "Order Confirmations"],
                  ["deliveryUpdatesEnabled", "Delivery & Logistics Updates"],
                  ["paymentUpdatesEnabled", "Payments & Invoices"],
                  ["supportTicketsEnabled", "Support Tickets"],
                  ["announcementsEnabled", "Platform Announcements"],
                ] as const
              ).map(([key, label]) => (
                <label
                  key={key}
                  className="flex items-center gap-2.5 rounded-xl bg-[#F6F8F5] px-3.5 py-2.5 text-sm text-[#1E2933] cursor-pointer"
                >
                  <input
                    type="checkbox"
                    checked={Boolean(notifPrefs[key])}
                    onChange={(e) =>
                      setNotifPrefs({ ...notifPrefs, [key]: e.target.checked })
                    }
                    className="h-4 w-4 rounded border-[#E5EAE5] text-[#174B35]"
                  />
                  <span>{label}</span>
                </label>
              ))}
            </div>

            <div className="flex justify-end border-t border-[#E5EAE5] pt-4">
              <BuyerButton type="submit" disabled={savingNotifs}>
                {savingNotifs ? tActions("saving") : tActions("save")}
              </BuyerButton>
            </div>
          </form>
        </>
      )}
    </div>
  );
}
