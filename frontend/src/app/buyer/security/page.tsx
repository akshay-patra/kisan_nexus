"use client";

import { FormEvent, useCallback, useEffect, useState } from "react";
import {
  AlertTriangle,
  CheckCircle2,
  KeyRound,
  LogOut,
  Monitor,
  Shield,
  Sliders,
} from "lucide-react";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import {
  changeBuyerPassword,
  fetchBuyerDeactivations,
  fetchBuyerFullProfile,
  fetchBuyerSessions,
  requestBuyerDeactivation,
  revokeAllBuyerSessions,
  revokeBuyerSession,
  type ActiveSessionDto,
  type BuyerFullProfileDto,
  type DeactivationRequestDto,
} from "@/lib/buyerStage4Api";
import {
  BuyerButton,
  BuyerEmptyState,
  BuyerErrorState,
  BuyerSectionHeader,
  BuyerStatusBadge,
} from "@/components/buyer/BuyerUi";

function getPasswordStrength(pw: string): { label: string; score: number } {
  if (!pw) return { label: "—", score: 0 };
  let score = 0;
  if (pw.length >= 8) score += 1;
  if (/[A-Z]/.test(pw) && /[a-z]/.test(pw)) score += 1;
  if (/[0-9]/.test(pw)) score += 1;
  if (/[^A-Za-z0-9]/.test(pw)) score += 1;
  if (score <= 1) return { label: "Weak", score };
  if (score <= 3) return { label: "Moderate", score };
  return { label: "Strong", score };
}

export default function BuyerSecurityPage() {
  const { formatDate } = useI18n();
  const tSettings = useTranslations("buyer.profile.settings");
  const tVal = useTranslations("buyer.profile.validation");
  const tCommon = useTranslations("common");

  const [profile, setProfile] = useState<BuyerFullProfileDto | null>(null);
  const [sessions, setSessions] = useState<ActiveSessionDto[]>([]);
  const [deactivations, setDeactivations] = useState<DeactivationRequestDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [changingPassword, setChangingPassword] = useState(false);

  const [busySessionId, setBusySessionId] = useState<number | null>(null);
  const [revokingAll, setRevokingAll] = useState(false);

  const [deactivationReason, setDeactivationReason] = useState("");
  const [submittingDeactivation, setSubmittingDeactivation] = useState(false);

  const loadAll = useCallback(async () => {
    try {
      const [p, s, d] = await Promise.all([
        fetchBuyerFullProfile(),
        fetchBuyerSessions(),
        fetchBuyerDeactivations(),
      ]);
      setProfile(p);
      setSessions(s);
      setDeactivations(d);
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
        const [p, s, d] = await Promise.all([
          fetchBuyerFullProfile(),
          fetchBuyerSessions(),
          fetchBuyerDeactivations(),
        ]);
        if (!active) return;
        setProfile(p);
        setSessions(s);
        setDeactivations(d);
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

  async function handleChangePassword(e: FormEvent) {
    e.preventDefault();
    if (!currentPassword || !newPassword || !confirmPassword) {
      setError(tVal("required"));
      return;
    }
    if (newPassword.length < 8) {
      setError("New password must be at least 8 characters long.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setError("New password and confirmation do not match.");
      return;
    }

    setChangingPassword(true);
    setError(null);
    setNotice(null);
    try {
      await changeBuyerPassword({ currentPassword, newPassword });
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
      setNotice("Password updated successfully.");
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setChangingPassword(false);
    }
  }

  async function handleRevokeSession(sessionId: number) {
    setBusySessionId(sessionId);
    setError(null);
    setNotice(null);
    try {
      await revokeBuyerSession(sessionId);
      setNotice("Session revoked.");
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setBusySessionId(null);
    }
  }

  async function handleRevokeAll() {
    setRevokingAll(true);
    setError(null);
    setNotice(null);
    try {
      await revokeAllBuyerSessions();
      setNotice("All active refresh sessions have been revoked.");
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setRevokingAll(false);
    }
  }

  async function handleDeactivationSubmit(e: FormEvent) {
    e.preventDefault();
    if (!deactivationReason.trim()) {
      setError(tVal("required"));
      return;
    }
    setSubmittingDeactivation(true);
    setError(null);
    setNotice(null);
    try {
      await requestBuyerDeactivation(deactivationReason.trim());
      setDeactivationReason("");
      setNotice("Account deactivation request recorded for administrative review.");
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : tCommon("retry"));
    } finally {
      setSubmittingDeactivation(false);
    }
  }

  const strength = getPasswordStrength(newPassword);

  return (
    <div className="mx-auto max-w-6xl space-y-6 p-4 sm:p-6 lg:p-8">
      <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6">
        <BuyerSectionHeader
          eyebrow="Account Protection"
          title={tSettings("securitySettings")}
          subtitle={tSettings("subtitle")}
          action={
            <BuyerButton href="/buyer/settings" variant="secondary" size="sm">
              <Sliders className="h-4 w-4" />
              {tSettings("privacyPreferences")}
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

      {loading ? (
        <div className="space-y-4">
          <div className="h-40 animate-pulse rounded-2xl border border-[#E5EAE5] bg-white" />
          <div className="h-56 animate-pulse rounded-2xl border border-[#E5EAE5] bg-white" />
        </div>
      ) : (
        <>
          {profile && (
            <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4">
              <div className="flex items-center gap-2 text-[#174B35]">
                <Shield className="h-4 w-4" />
                <h2 className="text-base font-bold">{tSettings("accountInfo")}</h2>
              </div>
              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
                <div className="rounded-xl bg-[#F6F8F5] p-3.5">
                  <p className="text-xs text-[#64748B]">Buyer / Role Account</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">
                    #{profile.buyerId} · Role #{profile.roleAccountId}
                  </p>
                </div>
                <div className="rounded-xl bg-[#F6F8F5] p-3.5">
                  <p className="text-xs text-[#64748B]">Email Verification</p>
                  <div className="mt-1">
                    <BuyerStatusBadge
                      tone={profile.emailVerified ? "success" : "warning"}
                      label={profile.emailVerified ? "VERIFIED" : "UNVERIFIED"}
                    />
                  </div>
                </div>
                <div className="rounded-xl bg-[#F6F8F5] p-3.5">
                  <p className="text-xs text-[#64748B]">Mobile Verification</p>
                  <div className="mt-1">
                    <BuyerStatusBadge
                      tone={profile.mobileVerified ? "success" : "warning"}
                      label={profile.mobileVerified ? "VERIFIED" : "UNVERIFIED"}
                    />
                  </div>
                </div>
                <div className="rounded-xl bg-[#F6F8F5] p-3.5">
                  <p className="text-xs text-[#64748B]">Registered Since</p>
                  <p className="mt-1 text-sm font-semibold text-[#1E2933]">
                    {formatDate(profile.memberSince)}
                  </p>
                </div>
              </div>
            </section>
          )}

          <form
            onSubmit={handleChangePassword}
            className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4"
          >
            <div className="flex items-center gap-2 text-[#174B35]">
              <KeyRound className="h-4 w-4" />
              <h2 className="text-base font-bold">{tSettings("passwordManagement")}</h2>
            </div>

            <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
              <label className="block space-y-1.5">
                <span className="text-xs font-semibold text-[#1E2933]">
                  {tSettings("currentPassword")}
                </span>
                <input
                  type="password"
                  required
                  autoComplete="current-password"
                  value={currentPassword}
                  onChange={(e) => setCurrentPassword(e.target.value)}
                  className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
                />
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs font-semibold text-[#1E2933]">
                  {tSettings("newPassword")}
                </span>
                <input
                  type="password"
                  required
                  minLength={8}
                  autoComplete="new-password"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
                />
                <span className="block text-[11px] text-[#64748B]">
                  {tSettings("passwordStrength")}: <strong className="text-[#174B35]">{strength.label}</strong>
                </span>
              </label>

              <label className="block space-y-1.5">
                <span className="text-xs font-semibold text-[#1E2933]">
                  {tSettings("confirmPassword")}
                </span>
                <input
                  type="password"
                  required
                  minLength={8}
                  autoComplete="new-password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-[#168653] focus:outline-none"
                />
              </label>
            </div>

            <div className="flex justify-end border-t border-[#E5EAE5] pt-4">
              <BuyerButton type="submit" disabled={changingPassword}>
                {tSettings("updatePassword")}
              </BuyerButton>
            </div>
          </form>

          <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div className="flex items-center gap-2 text-[#174B35]">
                <Monitor className="h-4 w-4" />
                <h2 className="text-base font-bold">{tSettings("activeSessions")}</h2>
              </div>
              {sessions.length > 0 && (
                <BuyerButton
                  variant="secondary"
                  size="sm"
                  onClick={handleRevokeAll}
                  disabled={revokingAll}
                >
                  <LogOut className="h-3.5 w-3.5" />
                  {tSettings("logoutAll")}
                </BuyerButton>
              )}
            </div>

            {sessions.length === 0 ? (
              <BuyerEmptyState
                title={tSettings("activeSessions")}
                description="No active refresh sessions recorded for this account."
              />
            ) : (
              <div className="divide-y divide-[#E5EAE5] rounded-xl border border-[#E5EAE5]">
                {sessions.map((session) => (
                  <div
                    key={session.id}
                    className="flex flex-wrap items-center justify-between gap-4 p-4"
                  >
                    <div className="min-w-0 space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <p className="text-sm font-semibold text-[#1E2933] truncate max-w-md">
                          {session.userAgent || "Web Browser Session"}
                        </p>
                        <BuyerStatusBadge
                          tone={session.active ? "success" : "neutral"}
                          label={session.active ? tSettings("currentSession") : "INACTIVE"}
                        />
                      </div>
                      <p className="text-xs text-[#64748B]">
                        {tSettings("sessionLocation")}: {session.ipAddress || "—"} ·{" "}
                        {tSettings("sessionLastActive")}:{" "}
                        {session.lastUsedAt
                          ? formatDate(session.lastUsedAt)
                          : formatDate(session.createdAt)}
                      </p>
                    </div>
                    {session.active && (
                      <BuyerButton
                        variant="ghost"
                        size="sm"
                        onClick={() => handleRevokeSession(session.id)}
                        disabled={busySessionId === session.id}
                        className="text-rose-600 hover:bg-rose-50 hover:text-rose-700"
                      >
                        {tSettings("revokeSession")}
                      </BuyerButton>
                    )}
                  </div>
                ))}
              </div>
            )}
          </section>

          <section className="rounded-2xl border border-[#E5EAE5] bg-white p-5 sm:p-6 space-y-4">
            <div className="flex items-center gap-2 text-rose-700">
              <AlertTriangle className="h-4 w-4" />
              <h2 className="text-base font-bold">Account Deactivation Request</h2>
            </div>
            <p className="text-xs text-[#64748B]">
              Submitting a deactivation request preserves active order and financial audit records while scheduling review by platform operations.
            </p>

            <form onSubmit={handleDeactivationSubmit} className="space-y-3">
              <textarea
                rows={2}
                value={deactivationReason}
                onChange={(e) => setDeactivationReason(e.target.value)}
                placeholder="Reason for requesting buyer account deactivation..."
                className="w-full rounded-xl border border-[#E5EAE5] bg-white px-3.5 py-2.5 text-sm text-[#1E2933] focus:border-rose-500 focus:outline-none"
              />
              <div className="flex justify-end">
                <BuyerButton variant="danger" type="submit" disabled={submittingDeactivation}>
                  Submit Deactivation Request
                </BuyerButton>
              </div>
            </form>

            {deactivations.length > 0 && (
              <div className="space-y-2 border-t border-[#E5EAE5] pt-3">
                {deactivations.map((req) => (
                  <div
                    key={req.id}
                    className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-[#F6F8F5] px-3.5 py-2.5 text-xs"
                  >
                    <div>
                      <span className="font-semibold text-[#1E2933]">{req.reason}</span>
                      <span className="ml-2 text-[#64748B]">
                        ({formatDate(req.createdAt)})
                      </span>
                    </div>
                    <BuyerStatusBadge status={req.status} />
                  </div>
                ))}
              </div>
            )}
          </section>
        </>
      )}
    </div>
  );
}
