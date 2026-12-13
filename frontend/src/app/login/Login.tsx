"use client";

import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  ArrowLeft,
  ArrowRight,
  Boxes,
  CheckCircle2,
  Eye,
  EyeOff,
  Loader2,
  LockKeyhole,
  Shield,
  ShoppingBag,
  Sprout,
  UserCheck,
} from "lucide-react";
import { FormEvent, useEffect, useState } from "react";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { useTranslations } from "@/i18n/I18nProvider";
import { ApiError } from "@/lib/api/apiError";
import { useAuth } from "@/lib/auth/AuthContext";
import { getDashboardRouteForRole, maskEmail } from "@/lib/auth/authRoutes";
import type { UserRole } from "@/types/auth";

const ROLE_META: Record<
  UserRole,
  { label: string; description: string; icon: typeof Sprout }
> = {
  FARMER: {
    label: "Farmer",
    description: "Manage crop supply, matches, and orders",
    icon: Sprout,
  },
  FPO: {
    label: "FPO",
    description: "Coordinate farmer aggregation and logistics",
    icon: Boxes,
  },
  BUYER: {
    label: "Buyer",
    description: "Post procurement requirements and browse supply",
    icon: ShoppingBag,
  },
  ADMIN: {
    label: "Administrator",
    description: "Platform governance, moderation, and oversight",
    icon: Shield,
  },
};

export default function Login({
  initialResetSuccess = false,
}: {
  initialResetSuccess?: boolean;
}) {
  const router = useRouter();
  const {
    status,
    activeRole,
    pendingRoleSelection,
    login,
    selectRole,
    cancelRoleSelection,
  } = useAuth();
  const t = useTranslations("auth.login");
  const tCommon = useTranslations("common");
  const [identifier, setIdentifier] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [isReadOnly, setIsReadOnly] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [selectingRoleId, setSelectingRoleId] = useState<number | null>(null);
  const [statusMessage, setStatusMessage] = useState<{
    type: "error" | "info" | "success";
    text?: string;
    key?: string;
  } | null>(
    initialResetSuccess
      ? {
          type: "success",
          text: "Password updated successfully. Sign in with your new password.",
        }
      : null
  );

  useEffect(() => {
    if (status === "authenticated" && activeRole && !pendingRoleSelection) {
      router.replace(getDashboardRouteForRole(activeRole));
    }
  }, [status, activeRole, pendingRoleSelection, router]);

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (submitting) return;
    setStatusMessage(null);

    const trimmedIdentifier = identifier.trim();
    if (!trimmedIdentifier) {
      setStatusMessage({
        type: "error",
        text: "Please enter your email address or mobile number.",
      });
      return;
    }

    if (
      trimmedIdentifier.includes("@") &&
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedIdentifier)
    ) {
      setStatusMessage({
        type: "error",
        key: "validation.emailInvalid",
      });
      return;
    }

    if (
      !trimmedIdentifier.includes("@") &&
      !/^\+?\d{10,15}$/.test(trimmedIdentifier.replace(/[\s-]/g, ""))
    ) {
      setStatusMessage({
        type: "error",
        text: "Please enter a valid email address or 10-digit mobile number.",
      });
      return;
    }

    if (!password) {
      setStatusMessage({
        type: "error",
        key: "validation.passwordRequired",
      });
      return;
    }

    setSubmitting(true);
    try {
      const response = await login(trimmedIdentifier, password);
      if (!response.requiresRoleSelection && response.selectedRole?.role) {
        setPassword("");
        router.replace(getDashboardRouteForRole(response.selectedRole.role));
      } else if (response.requiresRoleSelection) {
        setPassword("");
      }
    } catch (err) {
      if (err instanceof ApiError) {
        setStatusMessage({ type: "error", text: err.message });
      } else {
        setStatusMessage({
          type: "error",
          text: "Unable to sign in right now. Please try again.",
        });
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleRoleSelect = async (roleAccountId: number) => {
    if (selectingRoleId !== null) return;
    setStatusMessage(null);
    setSelectingRoleId(roleAccountId);

    try {
      const response = await selectRole(roleAccountId);
      const targetRole = response.selectedRole?.role;
      router.replace(getDashboardRouteForRole(targetRole));
    } catch (err) {
      if (err instanceof ApiError) {
        setStatusMessage({ type: "error", text: err.message });
      } else {
        setStatusMessage({
          type: "error",
          text: "Unable to activate the selected role. Please sign in again.",
        });
      }
    } finally {
      setSelectingRoleId(null);
    }
  };

  if (status === "loading" || (status === "authenticated" && !pendingRoleSelection)) {
    return (
      <main className="relative flex min-h-screen w-screen max-w-full items-center justify-center bg-[#12372A] px-4 text-white">
        <div role="status" aria-live="polite" className="flex flex-col items-center">
          <Loader2 className="h-8 w-8 animate-spin text-emerald-300" />
          <p className="mt-3 text-sm font-medium text-emerald-100">
            {status === "authenticated" ? "Opening your dashboard..." : "Checking active session..."}
          </p>
        </div>
      </main>
    );
  }


  // Commented by agent, reason: Use canonical Tailwind v4 spacing class max-w-114 instead of max-w-[456px]
  // className="kn-login-card-in w-full max-w-[456px] rounded-[28px] border border-white/65 bg-white/62 p-6 shadow-[0_30px_80px_-16px_rgba(6,28,18,0.48)] ring-1 ring-[#123D2B]/10 backdrop-blur-md sm:p-8"
  // End commented by agent
  return (
    <main className="relative min-h-screen w-screen max-w-full overflow-x-hidden bg-[#12372A] text-slate-900">
      {/* Top-Right Language Selector */}
      <div className="fixed top-4 right-4 z-30 sm:top-5 sm:right-6">
        <LanguageSwitcher variant="glass" />
      </div>
      {/* Full-Screen Wheat-Field Sunset Background */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed inset-0 z-0 overflow-hidden"
      >
        <div
          className="kn-login-bg-zoom h-full w-full"
          style={{
            backgroundImage: 'url("/the%20wheat-field%20sunset%20image.jpg")',
            backgroundSize: "cover",
            backgroundPosition: "center",
            backgroundRepeat: "no-repeat",
          }}
        />
        <div
          className="kn-login-sunlight absolute -inset-10"
          style={{
            background:
              "radial-gradient(ellipse at 52% 34%, rgba(251, 191, 86, 0.24) 0%, rgba(16, 185, 129, 0.09) 42%, transparent 72%)",
          }}
        />
        <div
          className="kn-login-overlay-glow absolute inset-0"
          style={{
            background:
              "linear-gradient(180deg, rgba(12, 46, 32, 0.30) 0%, rgba(16, 56, 39, 0.22) 48%, rgba(9, 34, 24, 0.44) 100%)",
          }}
        />
        <div
          className="absolute inset-0"
          style={{
            background:
              "radial-gradient(circle at center, rgba(10, 38, 26, 0.10) 0%, rgba(8, 30, 21, 0.44) 100%)",
          }}
        />
      </div>

      {/* Centered Floating Glassmorphic Card */}
      <div className="relative z-10 flex min-h-screen w-full items-center justify-center px-4 py-8 sm:px-6">
        <section
          aria-label={t("sectionAriaLabel")}
          className="kn-login-card-in w-full max-w-114 rounded-[28px] border border-white/65 bg-white/62 p-6 shadow-[0_30px_80px_-16px_rgba(6,28,18,0.48)] ring-1 ring-[#123D2B]/10 backdrop-blur-md sm:p-8"
        >
          {/* Brand Lockup */}
          <div
            className="kn-login-stagger mb-6 border-b border-[#123D2B]/12 pb-5"
            style={{ "--login-delay": "90ms" } as React.CSSProperties}
          >
            <Link
              href="/"
              className="group inline-flex items-center gap-3 transition-opacity hover:opacity-95"
            >
              <Image
                src="/kisan_nexus_logo_white_bg.png"
                alt={tCommon("logoAlt")}
                width={44}
                height={44}
                priority
                className="h-11 w-11 rounded-xl border border-[#123D2B]/10 object-contain shadow-xs transition-transform duration-300 group-hover:scale-105"
              />
              <div>
                <div className="text-lg font-bold leading-tight tracking-tight text-[#123D2B]">
                  {tCommon("brandName")}
                </div>
                <div className="text-xs font-medium text-[#40594B]">
                  {tCommon("taglineHyphen")}
                </div>
              </div>
            </Link>
          </div>

          {pendingRoleSelection ? (
            <div className="space-y-4">
              <div>
                <div className="inline-flex items-center gap-1.5 rounded-full bg-emerald-100/90 px-2.5 py-1 text-[11px] font-semibold text-[#123D2B]">
                  <UserCheck className="h-3.5 w-3.5 text-[#087A50]" />
                  Verified Identity
                </div>
                <h1 className="mt-2.5 text-2xl font-bold tracking-tight text-[#123D2B]">
                  Select your active role
                </h1>
                <p className="mt-1 text-sm text-[#40594B]">
                  Welcome, <span className="font-semibold text-[#123D2B]">{pendingRoleSelection.fullName}</span>. Choose which workspace to open for this session.
                </p>
              </div>

              <div className="space-y-2.5" role="list" aria-label="Available role accounts">
                {pendingRoleSelection.availableRoles.map((roleItem) => {
                  const meta = ROLE_META[roleItem.role];
                  const Icon = meta.icon;
                  const isBusy = selectingRoleId === roleItem.roleAccountId;
                  return (
                    <button
                      key={roleItem.roleAccountId}
                      type="button"
                      disabled={selectingRoleId !== null}
                      onClick={() => handleRoleSelect(roleItem.roleAccountId)}
                      className="flex w-full items-center justify-between gap-3 rounded-2xl border border-[#123D2B]/15 bg-white/95 p-3.5 text-left shadow-xs transition hover:-translate-y-0.5 hover:border-[#087A50] hover:bg-emerald-50/70 disabled:cursor-not-allowed disabled:opacity-65"
                    >
                      <div className="flex items-center gap-3 min-w-0">
                        <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-[#12372A] text-white">
                          <Icon className="h-5 w-5" />
                        </span>
                        <div className="min-w-0">
                          <div className="flex items-center gap-2">
                            <span className="text-sm font-bold text-[#123D2B]">
                              {meta.label}
                            </span>
                            {roleItem.profileCompleted && (
                              <CheckCircle2 className="h-3.5 w-3.5 text-[#087A50]" />
                            )}
                          </div>
                          <p className="truncate text-xs text-[#40594B]">
                            {roleItem.email ? maskEmail(roleItem.email) : meta.description}
                          </p>
                        </div>
                      </div>
                      {isBusy ? (
                        <Loader2 className="h-4 w-4 shrink-0 animate-spin text-[#087A50]" />
                      ) : (
                        <ArrowRight className="h-4 w-4 shrink-0 text-[#087A50]" />
                      )}
                    </button>
                  );
                })}
              </div>

              {statusMessage && (
                <div
                  role={statusMessage.type === "error" ? "alert" : "status"}
                  className={`rounded-xl border px-3.5 py-2.5 text-xs font-medium ${
                    statusMessage.type === "error"
                      ? "border-red-300 bg-red-50/95 text-red-700"
                      : "border-[#087A50]/25 bg-emerald-50/95 text-[#123D2B]"
                  }`}
                >
                  {statusMessage.key ? t(statusMessage.key) : statusMessage.text}
                </div>
              )}

              <button
                type="button"
                disabled={selectingRoleId !== null}
                onClick={() => {
                  cancelRoleSelection();
                  setStatusMessage(null);
                }}
                className="flex w-full items-center justify-center gap-1.5 pt-1 text-xs font-semibold text-[#243D31] hover:text-[#123D2B] hover:underline"
              >
                <ArrowLeft className="h-3.5 w-3.5" />
                Sign in with a different account
              </button>
            </div>
          ) : (
            <>
              {/* Heading & Description */}
              <div
                className="kn-login-stagger mb-6"
                style={{ "--login-delay": "150ms" } as React.CSSProperties}
              >
                <h1 className="text-[1.7rem] font-bold tracking-tight text-[#123D2B] sm:text-3xl">
                  Welcome back
                </h1>
                <p className="mt-1.5 text-sm text-[#40594B]">
                  Sign in with your registered email or mobile number.
                </p>
              </div>

              <form
                onSubmit={handleSubmit}
                className="space-y-4"
                autoComplete="on"
                noValidate
              >
                {/* Unified Identifier Input */}
                <div
                  className="kn-login-stagger"
                  style={{ "--login-delay": "240ms" } as React.CSSProperties}
                >
                  <label
                    htmlFor="login-identifier"
                    className="mb-1.5 block text-sm font-medium text-[#243D31]"
                  >
                    Email or mobile number
                  </label>

                  <div className="relative">
                    <span className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-sm font-medium text-[#89948C]">
                      @
                    </span>

                    <input
                      id="login-identifier"
                      name="username"
                      type="text"
                      autoComplete="username"
                      readOnly={isReadOnly}
                      onFocus={() => setIsReadOnly(false)}
                      value={identifier}
                      onChange={(e) => {
                        setIdentifier(e.target.value);
                        if (statusMessage) setStatusMessage(null);
                      }}
                      placeholder="Email address or 10-digit mobile number"
                      className="h-11.5 w-full rounded-xl border border-[#123D2B]/15 bg-white/95 pr-4 pl-10.5 text-sm text-[#24332C] shadow-xs transition-all duration-200 placeholder:text-[#89948C] focus:border-[#087A50] focus:bg-white focus:ring-4 focus:ring-[#087A50]/15 focus:outline-none"
                    />
                  </div>
                </div>

                {/* Password Input */}
                <div
                  className="kn-login-stagger"
                  style={{ "--login-delay": "280ms" } as React.CSSProperties}
                >
                  <div className="mb-1.5 flex items-center justify-between">
                    <label
                      htmlFor="login-password"
                      className="text-sm font-medium text-[#243D31]"
                    >
                      {t("passwordLabel")}
                    </label>

                    <Link
                      href="/forgot-password"
                      className="text-xs font-semibold text-[#087A50] transition-colors duration-200 hover:text-[#123D2B] hover:underline sm:text-sm"
                    >
                      {t("forgotPassword")}
                    </Link>
                  </div>

                  <div className="relative">
                    <LockKeyhole className="pointer-events-none absolute top-1/2 left-3.5 h-4.5 w-4.5 -translate-y-1/2 text-[#89948C]" />

                    <input
                      id="login-password"
                      name="password"
                      type={showPassword ? "text" : "password"}
                      autoComplete="current-password"
                      readOnly={isReadOnly}
                      onFocus={() => setIsReadOnly(false)}
                      value={password}
                      onChange={(e) => {
                        setPassword(e.target.value);
                        if (statusMessage) setStatusMessage(null);
                      }}
                      placeholder={t("passwordPlaceholder")}
                      className="h-11.5 w-full rounded-xl border border-[#123D2B]/15 bg-white/95 pr-11 pl-10.5 text-sm text-[#24332C] shadow-xs transition-all duration-200 placeholder:text-[#89948C] focus:border-[#087A50] focus:bg-white focus:ring-4 focus:ring-[#087A50]/15 focus:outline-none"
                    />

                    <button
                      type="button"
                      onClick={() => setShowPassword((prev) => !prev)}
                      aria-label={showPassword ? t("hidePassword") : t("showPassword")}
                      className="absolute top-1/2 right-3 -translate-y-1/2 rounded-md p-1 text-[#40594B] transition-colors duration-200 hover:text-[#123D2B]"
                    >
                      {showPassword ? (
                        <EyeOff className="h-4 w-4" />
                      ) : (
                        <Eye className="h-4 w-4" />
                      )}
                    </button>
                  </div>
                </div>

                {statusMessage && (
                  <div
                    role={statusMessage.type === "error" ? "alert" : "status"}
                    className={`rounded-xl border px-3.5 py-2.5 text-xs font-medium ${
                      statusMessage.type === "error"
                        ? "border-red-300 bg-red-50/95 text-red-700"
                        : "border-[#087A50]/25 bg-emerald-50/95 text-[#123D2B]"
                    }`}
                  >
                    {statusMessage.key ? t(statusMessage.key) : statusMessage.text}
                  </div>
                )}

                {/* Primary Login Button */}
                <div
                  className="kn-login-stagger pt-1"
                  style={{ "--login-delay": "320ms" } as React.CSSProperties}
                >
                  <button
                    type="submit"
                    disabled={submitting}
                    className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-[#12372A] text-sm font-semibold text-white shadow-[0_10px_24px_-8px_rgba(18,55,42,0.5)] transition-all duration-200 hover:-translate-y-0.5 hover:bg-[#176b3a] hover:shadow-[0_14px_28px_-8px_rgba(23,107,58,0.48)] focus:ring-4 focus:ring-[#087A50]/25 focus:outline-none disabled:translate-y-0 disabled:cursor-not-allowed disabled:opacity-65"
                  >
                    {submitting ? (
                      <>
                        <Loader2 className="h-4 w-4 animate-spin" />
                        {t("submitting")}
                      </>
                    ) : (
                      <>
                        {t("submit")}
                        <ArrowRight className="h-4 w-4" />
                      </>
                    )}
                  </button>
                </div>
              </form>

              {/* Divider */}
              <div
                className="kn-login-stagger my-6 flex items-center gap-4"
                style={{ "--login-delay": "360ms" } as React.CSSProperties}
              >
                <div className="h-px flex-1 bg-[#123D2B]/15" />
                <span className="text-xs font-medium text-[#40594B]">{tCommon("or")}</span>
                <div className="h-px flex-1 bg-[#123D2B]/15" />
              </div>

              {/* Create Account Footer Link */}
              <p
                className="kn-login-stagger text-center text-sm text-[#40594B]"
                style={{ "--login-delay": "400ms" } as React.CSSProperties}
              >
                {t("noAccountPrefix")}{" "}
                <Link
                  href="/register"
                  className="font-semibold text-[#087A50] underline-offset-2 transition-colors duration-200 hover:text-[#123D2B] hover:underline"
                >
                  {t("createAccount")}
                </Link>
              </p>
            </>
          )}
        </section>
      </div>
    </main>
  );
}
