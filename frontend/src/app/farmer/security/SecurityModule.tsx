"use client";

import React, { useCallback, useEffect, useState } from "react";
import { Lock, LogOut, ShieldAlert } from "lucide-react";
import { useTranslations } from "@/i18n/I18nProvider";
import {
  changeFarmerPassword,
  listActiveSessions,
  listDeactivationRequests,
  requestAccountDeactivation,
  revokeAllSessions,
  revokeSession,
  type ActiveSessionDto,
  type DeactivationRequestDto,
} from "@/lib/farmerStage9Api";
import { FinanceStatusBadge, formatDateTime } from "@/components/farmer/FinanceUi";

export default function SecurityModule() {
  const t = useTranslations();
  const [sessions, setSessions] = useState<ActiveSessionDto[]>([]);
  const [deactivations, setDeactivations] = useState<DeactivationRequestDto[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [pwdSuccess, setPwdSuccess] = useState(false);

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");

  const [deactReason, setDeactReason] = useState("");
  const [deactPwd, setDeactPwd] = useState("");

  const load = useCallback(async () => {
    try {
      const [s, d] = await Promise.all([listActiveSessions(), listDeactivationRequests()]);
      setSessions(s);
      setDeactivations(d);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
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

  async function handleChangePwd(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    setPwdSuccess(false);
    try {
      await changeFarmerPassword(currentPassword, newPassword);
      setCurrentPassword("");
      setNewPassword("");
      setPwdSuccess(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    }
  }

  async function handleDeactivate(e: React.FormEvent) {
    e.preventDefault();
    setError(null);
    try {
      await requestAccountDeactivation(deactReason.trim(), deactPwd);
      setDeactReason("");
      setDeactPwd("");
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : t("farmer.stage9.common.errorFallback"));
    }
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold text-[#174B35]">{t("farmer.stage9.security.title")}</h1>
        <p className="mt-1 text-sm text-[#64748B]">{t("farmer.stage9.security.subtitle")}</p>
      </div>

      {error && (
        <div className="rounded-2xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700">{error}</div>
      )}
      {pwdSuccess && (
        <div className="rounded-2xl border border-[#B6EBD0] bg-[#EAF7EF] px-4 py-3 text-sm text-[#174B35]">
          {t("farmer.stage9.security.pwdUpdated")}
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <form onSubmit={(e) => void handleChangePwd(e)} className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
          <h2 className="flex items-center gap-2 text-base font-bold text-[#174B35]">
            <Lock className="h-4 w-4 text-[#168653]" />
            {t("farmer.stage9.security.changePwdTitle")}
          </h2>
          <input
            type="password"
            required
            placeholder={t("farmer.stage9.security.currentPwd")}
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="password"
            required
            minLength={12}
            placeholder={t("farmer.stage9.security.newPwd")}
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <button
            type="submit"
            className="rounded-xl bg-[#174B35] px-4 py-2 text-sm font-semibold text-white hover:bg-[#168653]"
          >
            {t("farmer.stage9.security.updatePwdBtn")}
          </button>
        </form>

        <form onSubmit={(e) => void handleDeactivate(e)} className="rounded-2xl border border-rose-200 bg-white p-5 space-y-3">
          <h2 className="flex items-center gap-2 text-base font-bold text-rose-700">
            <ShieldAlert className="h-4 w-4" />
            {t("farmer.stage9.security.deactivationTitle")}
          </h2>
          <p className="text-xs text-[#64748B]">{t("farmer.stage9.security.deactivationNote")}</p>
          <input
            type="text"
            required
            placeholder={t("farmer.stage9.security.deactivationReason")}
            value={deactReason}
            onChange={(e) => setDeactReason(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <input
            type="password"
            required
            placeholder={t("farmer.stage9.security.currentPwd")}
            value={deactPwd}
            onChange={(e) => setDeactPwd(e.target.value)}
            className="w-full rounded-xl border border-[#D4E6DA] bg-[#F6F8F5] px-3 py-2 text-sm"
          />
          <button
            type="submit"
            className="rounded-xl border border-rose-300 bg-rose-50 px-4 py-2 text-sm font-semibold text-rose-700 hover:bg-rose-100"
          >
            {t("farmer.stage9.security.submitDeactivation")}
          </button>
          {deactivations.map((d) => (
            <div key={d.id} className="flex items-center justify-between rounded-xl bg-[#F6F8F5] p-2.5 text-xs">
              <span>{d.reason}</span>
              <FinanceStatusBadge status={d.status} />
            </div>
          ))}
        </form>
      </div>

      <div className="rounded-2xl border border-[#E5EAE5] bg-white p-5 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="text-base font-bold text-[#174B35]">{t("farmer.stage9.security.sessionsTitle")}</h2>
          <button
            type="button"
            onClick={() => void revokeAllSessions().then(load)}
            className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 bg-rose-50 px-3 py-1.5 text-xs font-semibold text-rose-700"
          >
            <LogOut className="h-3.5 w-3.5" />
            {t("farmer.stage9.security.revokeAll")}
          </button>
        </div>
        {sessions.length === 0 ? (
          <p className="text-sm text-[#64748B]">{t("farmer.stage9.security.noSessions")}</p>
        ) : (
          <div className="space-y-2">
            {sessions.map((s) => (
              <div key={s.id} className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#E5EAE5] bg-[#F6F8F5] p-3 text-xs">
                <div>
                  <p className="font-semibold text-[#1E2933]">{s.role} • {s.ipAddress ?? "Unknown IP"}</p>
                  <p className="text-[#64748B]">{s.userAgent ?? "Browser Session"} • {formatDateTime(s.createdAt)}</p>
                </div>
                <button
                  type="button"
                  onClick={() => void revokeSession(s.id).then(load)}
                  className="rounded-lg border border-rose-200 bg-white px-2.5 py-1 font-semibold text-rose-700 hover:bg-rose-50"
                >
                  {t("farmer.stage9.security.revoke")}
                </button>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
