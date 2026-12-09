"use client";

import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { ArrowRight, Eye, EyeOff, LockKeyhole, Phone } from "lucide-react";
import { FormEvent, useState } from "react";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { readBrowserLocaleCookie } from "@/i18n/config";
import { AuthUser, useI18n, useTranslations } from "@/i18n/I18nProvider";

const ROLE_DASHBOARD: Record<AuthUser["role"], string> = {
  FARMER: "/farmer/dashboard",
  FPO: "/fpo/dashboard",
  BUYER: "/buyer/dashboard",
  ADMIN: "/admin/dashboard",
};

export default function Login() {
  const router = useRouter();
  const { syncAfterLogin } = useI18n();
  const t = useTranslations("auth.login");
  const tCommon = useTranslations("common");

  const [loginMethod, setLoginMethod] = useState<"mobile" | "email">("mobile");
  const [identifier, setIdentifier] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [isReadOnly, setIsReadOnly] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [statusMessage, setStatusMessage] = useState<{
    type: "error" | "info";
    key: string;
  } | null>(null);

  const handleMethodSwitch = (method: "mobile" | "email") => {
    setLoginMethod(method);
    setIdentifier("");
    setStatusMessage(null);
  };

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (submitting) return;
    setStatusMessage(null);

    const trimmedIdentifier = identifier.trim();
    if (!trimmedIdentifier) {
      setStatusMessage({
        type: "error",
        key:
          loginMethod === "mobile"
            ? "validation.mobileRequired"
            : "validation.emailRequired",
      });
      return;
    }

    if (
      loginMethod === "email" &&
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedIdentifier)
    ) {
      setStatusMessage({
        type: "error",
        key: "validation.emailInvalid",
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
      const browserLocale = readBrowserLocaleCookie();
      const response = await fetch("/api/auth/login", {
        method: "POST",
        credentials: "include",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          loginMethod,
          identifier: trimmedIdentifier,
          password,
          ...(browserLocale ? { browserLanguage: browserLocale } : {}),
        }),
      });

      const payload = await response.json().catch(() => null);
      if (!response.ok) {
        if (response.status === 401 || response.status === 400) {
          const rawMsg =
            payload && typeof payload.message === "string"
              ? payload.message.toLowerCase()
              : "";
          setStatusMessage({
            type: "error",
            key: rawMsg.includes("inactive")
              ? "validation.accountInactive"
              : "validation.invalidCredentials",
          });
          return;
        }
        setStatusMessage({
          type: "info",
          key: "notices.apiNotConnected",
        });
        return;
      }

      if (payload && typeof payload.id === "number") {
        const loggedInUser = payload as AuthUser;
        syncAfterLogin(loggedInUser);
        router.push(ROLE_DASHBOARD[loggedInUser.role] ?? "/");
        return;
      }

      setStatusMessage({
        type: "info",
        key: "notices.apiNotConnected",
      });
    } catch {
      setStatusMessage({
        type: "info",
        key: "notices.apiNotConnected",
      });
    } finally {
      setSubmitting(false);
    }
  };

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

        {/* Subtle Moving Sunlight Radial Layer */}
        <div
          className="kn-login-sunlight absolute -inset-10"
          style={{
            background:
              "radial-gradient(ellipse at 52% 34%, rgba(251, 191, 86, 0.24) 0%, rgba(16, 185, 129, 0.09) 42%, transparent 72%)",
          }}
        />

        {/* Subtle Dark Emerald Overlay with Gentle Atmospheric Movement */}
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

      {/* Centered Floating Glassmorphic Login Card */}
      <div className="relative z-10 flex min-h-screen w-full items-center justify-center px-4 py-8 sm:px-6">
        <section
          aria-label={t("sectionAriaLabel")}
          className="kn-login-card-in w-full max-w-[456px] rounded-[28px] border border-white/65 bg-white/62 p-6 shadow-[0_30px_80px_-16px_rgba(6,28,18,0.48)] ring-1 ring-[#123D2B]/10 backdrop-blur-md sm:p-8"
        >
          {/* Kisan Nexus Brand Lockup */}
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

          {/* Heading & Description */}
          <div
            className="kn-login-stagger mb-6"
            style={{ "--login-delay": "150ms" } as React.CSSProperties}
          >
            <h1 className="text-[1.7rem] font-bold tracking-tight text-[#123D2B] sm:text-3xl">
              {t("heading")}
            </h1>
            <p className="mt-1.5 text-sm text-[#40594B]">
              {t("description")}
            </p>
          </div>

          {/* Login Method Selector with Smooth Sliding Active Pill */}
          <div
            className="kn-login-stagger relative mb-5 grid grid-cols-2 rounded-xl border border-[#123D2B]/12 bg-white/45 p-1"
            style={{ "--login-delay": "200ms" } as React.CSSProperties}
          >
            <span
              aria-hidden="true"
              className="pointer-events-none absolute top-1 bottom-1 left-1 w-[calc(50%-0.25rem)] rounded-lg bg-white/95 shadow-xs ring-1 ring-[#123D2B]/10 transition-transform duration-300 ease-[cubic-bezier(0.22,1,0.36,1)]"
              style={{
                transform:
                  loginMethod === "email" ? "translateX(100%)" : "translateX(0%)",
              }}
            />
            <button
              type="button"
              onClick={() => handleMethodSwitch("mobile")}
              className={`relative z-10 rounded-lg px-4 py-2 text-sm font-semibold transition-colors duration-200 ${
                loginMethod === "mobile"
                  ? "text-[#123D2B]"
                  : "text-[#40594B] hover:text-[#123D2B]"
              }`}
            >
              {t("methodMobile")}
            </button>
            <button
              type="button"
              onClick={() => handleMethodSwitch("email")}
              className={`relative z-10 rounded-lg px-4 py-2 text-sm font-semibold transition-colors duration-200 ${
                loginMethod === "email"
                  ? "text-[#123D2B]"
                  : "text-[#40594B] hover:text-[#123D2B]"
              }`}
            >
              {t("methodEmail")}
            </button>
          </div>

          <form
            onSubmit={handleSubmit}
            className="space-y-4"
            autoComplete="on"
            noValidate
          >
            {/* Mobile / Email Input */}
            <div
              className="kn-login-stagger"
              style={{ "--login-delay": "240ms" } as React.CSSProperties}
            >
              <label
                htmlFor={loginMethod === "mobile" ? "login-mobile" : "login-email"}
                className="mb-1.5 block text-sm font-medium text-[#243D31]"
              >
                {loginMethod === "mobile" ? t("mobileLabel") : t("emailLabel")}
              </label>

              <div className="relative">
                {loginMethod === "mobile" ? (
                  <Phone className="pointer-events-none absolute top-1/2 left-3.5 h-4.5 w-4.5 -translate-y-1/2 text-[#89948C]" />
                ) : (
                  <span className="pointer-events-none absolute top-1/2 left-3.5 -translate-y-1/2 text-sm font-medium text-[#89948C]">
                    @
                  </span>
                )}

                <input
                  id={loginMethod === "mobile" ? "login-mobile" : "login-email"}
                  name={loginMethod === "mobile" ? "tel" : "email"}
                  type={loginMethod === "mobile" ? "tel" : "email"}
                  autoComplete={loginMethod === "mobile" ? "tel" : "email"}
                  readOnly={isReadOnly}
                  onFocus={() => setIsReadOnly(false)}
                  value={identifier}
                  onChange={(e) => {
                    setIdentifier(e.target.value);
                    if (statusMessage) setStatusMessage(null);
                  }}
                  placeholder={
                    loginMethod === "mobile"
                      ? t("mobilePlaceholder")
                      : t("emailPlaceholder")
                  }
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

                <button
                  type="button"
                  onClick={() =>
                    setStatusMessage({
                      type: "info",
                      key: "notices.forgotPasswordInfo",
                    })
                  }
                  className="text-xs font-semibold text-[#087A50] transition-colors duration-200 hover:text-[#123D2B] hover:underline sm:text-sm"
                >
                  {t("forgotPassword")}
                </button>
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
                {t(statusMessage.key)}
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
                className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-[#12372A] text-sm font-semibold text-white shadow-[0_10px_24px_-8px_rgba(18,55,42,0.5)] transition-all duration-200 hover:-translate-y-0.5 hover:bg-[#176b3a] hover:shadow-[0_14px_28px_-8px_rgba(23,107,58,0.48)] focus:ring-4 focus:ring-[#087A50]/25 focus:outline-none disabled:cursor-not-allowed disabled:opacity-75"
              >
                {submitting ? t("submitting") : t("submit")}
                <ArrowRight className="h-4 w-4" />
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
        </section>
      </div>
    </main>
  );
}
