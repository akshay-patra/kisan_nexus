"use client";

import React, { useCallback, useEffect, useState } from "react";
import { Building2, RefreshCw } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  listFarmerPayoutAccounts,
  saveFarmerPayoutAccount,
  type PayoutAccountDto,
} from "@/lib/farmerStage8Api";
import { FinanceStatusBadge, formatDateTime } from "@/components/farmer/FinanceUi";

export default function PayoutSettingsModule() {
  const t = useTranslations();
  const [accounts, setAccounts] = useState<PayoutAccountDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const [holderName, setHolderName] = useState("");
  const [bankName, setBankName] = useState("");
  const [ifsc, setIfsc] = useState("");
  const [accountNumber, setAccountNumber] = useState("");
  const [upiId, setUpiId] = useState("");

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setAccounts(await listFarmerPayoutAccounts());
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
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
    setSaving(true);
    setError(null);
    try {
      await saveFarmerPayoutAccount({
        accountHolderName: holderName.trim(),
        bankName: bankName.trim(),
        ifscCode: ifsc.trim().toUpperCase(),
        accountNumber: accountNumber.trim(),
        upiId: upiId.trim() || undefined,
      });
      setHolderName("");
      setBankName("");
      setIfsc("");
      setAccountNumber("");
      setUpiId("");
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage8.common.errorFallback"));
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage8.payoutSettings.title")}</h1>
          <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage8.payoutSettings.subtitle")}</p>
        </div>
        <button
          type="button"
          onClick={() => void load()}
          disabled={loading}
          className="inline-flex items-center gap-2 rounded-xl bg-[#168653] px-4 py-2 text-sm font-semibold text-white hover:bg-[#174B35]"
        >
          <RefreshCw className={`h-4 w-4 ${loading ? "animate-spin" : ""}`} />
          {t("farmer.stage8.common.refresh")}
        </button>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <form onSubmit={(e) => void handleSave(e)} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3 h-fit">
          <h2 className="text-base font-bold text-[#174B35]">{t("farmer.stage8.payoutSettings.addTitle")}</h2>
          <input
            type="text"
            required
            placeholder={t("farmer.stage8.payoutSettings.holderName")}
            value={holderName}
            onChange={(e) => setHolderName(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="text"
            required
            placeholder={t("farmer.stage8.payoutSettings.bankName")}
            value={bankName}
            onChange={(e) => setBankName(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="text"
            required
            placeholder={t("farmer.stage8.payoutSettings.ifsc")}
            value={ifsc}
            onChange={(e) => setIfsc(e.target.value.toUpperCase())}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm uppercase"
          />
          <input
            type="password"
            required
            pattern="[0-9]{9,18}"
            placeholder={t("farmer.stage8.payoutSettings.accountNumber")}
            value={accountNumber}
            onChange={(e) => setAccountNumber(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="text"
            placeholder={t("farmer.stage8.payoutSettings.upiId")}
            value={upiId}
            onChange={(e) => setUpiId(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <button
            type="submit"
            disabled={saving}
            className="w-full rounded-xl bg-[#174B35] px-4 py-2.5 text-sm font-semibold text-white hover:bg-[#168653] disabled:opacity-60"
          >
            {saving ? t("farmer.stage8.common.saving") : t("farmer.stage8.payoutSettings.saveAccount")}
          </button>
        </form>

        <div className="space-y-4 lg:col-span-2">
          {accounts.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-[#CBE0D2] bg-white p-10 text-center">
              <Building2 className="mx-auto h-10 w-10 text-[#168653]/60" />
              <p className="mt-3 text-sm text-[#1E2933]">{t("farmer.stage8.payoutSettings.empty")}</p>
            </div>
          ) : (
            accounts.map((acc) => (
              <div key={acc.id} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-2">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <span className="text-base font-bold text-[#174B35]">{acc.bankName}</span>
                    {acc.primary && (
                      <span className="rounded-full bg-[#EAF7EF] px-2 py-0.5 text-xs font-semibold text-[#168653]">
                        {t("farmer.stage8.payoutSettings.primary")}
                      </span>
                    )}
                  </div>
                  <FinanceStatusBadge status={acc.verificationStatus} />
                </div>
                <p className="text-sm font-medium text-[#1E2933]">{acc.accountHolderName}</p>
                <p className="font-mono text-xs text-[#64748B]">
                  A/C: {acc.accountNumberMasked} • IFSC: {acc.ifscCode}
                  {acc.upiIdMasked ? ` • UPI: ${acc.upiIdMasked}` : ""}
                </p>
                <p className="text-xs text-[#64748B]">{formatDateTime(acc.updatedAt)}</p>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
