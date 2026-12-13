"use client";

import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  ArrowRight,
  Boxes,
  Building2,
  Check,
  CheckCircle2,
  Eye,
  EyeOff,
  Loader2,
  LockKeyhole,
  Mail,
  MapPin,
  Phone,
  ShieldCheck,
  ShoppingBag,
  Sprout,
  User,
} from "lucide-react";
import { FormEvent, useEffect, useRef, useState } from "react";
import { LanguageSwitcher } from "@/components/LanguageSwitcher";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";
import { ApiError } from "@/lib/api/apiError";
import { authApi } from "@/lib/auth/authApi";
import { useAuth } from "@/lib/auth/AuthContext";
import {
  getDashboardRouteForRole,
  maskEmail,
  validatePasswordPolicyClient,
} from "@/lib/auth/authRoutes";
import type { RegistrationRole } from "@/types/auth";

type Role = RegistrationRole;

interface RoleOption {
  value: Role;
  labelKey: string;
  subtitleKey: string;
  icon: typeof Sprout;
}

const ROLE_OPTIONS: RoleOption[] = [
  {
    value: "FARMER",
    labelKey: "roles.farmerLabel",
    subtitleKey: "roles.farmerSubtitle",
    icon: Sprout,
  },
  {
    value: "FPO",
    labelKey: "roles.fpoLabel",
    subtitleKey: "roles.fpoSubtitle",
    icon: Boxes,
  },
  {
    value: "BUYER",
    labelKey: "roles.buyerLabel",
    subtitleKey: "roles.buyerSubtitle",
    icon: ShoppingBag,
  },
];

const BENEFIT_KEYS = [
  "benefits.supplyDiscovery",
  "benefits.buyerMatching",
  "benefits.fpoAggregation",
  "benefits.optimizedLogistics",
];

const BANNER_URL = "/Farmer%E2%80%99s%20Market%20Handshake%20Banner.png";

type FieldKey =
  | "fullName"
  | "mobile"
  | "email"
  | "location"
  | "fpoName"
  | "password"
  | "confirmPassword";

interface FeedbackState {
  type: "info" | "success" | "error";
  key?: string;
  text?: string;
  rawMessage?: string;
}

function getPasswordStrength(value: string): {
  score: 0 | 1 | 2 | 3 | 4;
  labelKey: string;
  barClass: string;
  textClass: string;
} {
  if (!value) {
    return {
      score: 0,
      labelKey: "",
      barClass: "bg-white/25",
      textClass: "text-[#C7DCCF]",
    };
  }

  let points = 0;
  if (value.length >= 12) points += 1;
  if (/[a-z]/.test(value) && /[A-Z]/.test(value)) points += 1;
  if (/\d/.test(value) || /\s/.test(value)) points += 1;
  if (/[^A-Za-z0-9\s]/.test(value) || value.length >= 16) points += 1;

  if (points <= 1) {
    return {
      score: 1,
      labelKey: "strength.weak",
      barClass: "bg-rose-400",
      textClass: "text-rose-200",
    };
  }
  if (points === 2) {
    return {
      score: 2,
      labelKey: "strength.fair",
      barClass: "bg-amber-300",
      textClass: "text-amber-200",
    };
  }
  if (points === 3) {
    return {
      score: 3,
      labelKey: "strength.good",
      barClass: "bg-[#20B875]",
      textClass: "text-[#C7F4D8]",
    };
  }
  return {
    score: 4,
    labelKey: "strength.strong",
    barClass: "bg-[#20B875]",
    textClass: "text-[#A8F5C7]",
  };
}

export default function Register() {
  const router = useRouter();
  const { status, activeRole } = useAuth();
  const redirectTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const { locale, translateApiMessage } = useI18n();
  const t = useTranslations("auth.register");
  const tCommon = useTranslations("common");

  const [role, setRole] = useState<Role>("FARMER");
  const [fullName, setFullName] = useState("");
  const [mobileNumber, setMobileNumber] = useState("");
  const [email, setEmail] = useState("");
  const [location, setLocation] = useState("");
  const [fpoName, setFpoName] = useState("");
  const [fpoRegistrationNumber, setFpoRegistrationNumber] = useState("");
  const [operatingArea, setOperatingArea] = useState("");
  const [organizationName, setOrganizationName] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");

  const [showPassword, setShowPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);
  const [isReadOnly, setIsReadOnly] = useState(true);

  const [otpSent, setOtpSent] = useState(false);
  const [otpVerified, setOtpVerified] = useState(false);
  const [otpCode, setOtpCode] = useState("");
  const [otpCountdown, setOtpCountdown] = useState(0);
  const [sendingOtp, setSendingOtp] = useState(false);
  const [verifyingOtp, setVerifyingOtp] = useState(false);
  const [otpFeedback, setOtpFeedback] = useState<FeedbackState | null>(null);

  const [touched, setTouched] = useState<Partial<Record<FieldKey, boolean>>>({});

  const [submitting, setSubmitting] = useState(false);
  const [formFeedback, setFormFeedback] = useState<FeedbackState | null>(null);

  useEffect(() => {
    if (status === "authenticated" && activeRole) {
      router.replace(getDashboardRouteForRole(activeRole));
    }
  }, [status, activeRole, router]);

  useEffect(() => {
    return () => {
      if (redirectTimerRef.current) {
        clearTimeout(redirectTimerRef.current);
      }
    };
  }, []);

  useEffect(() => {
    if (otpCountdown <= 0) return;
    const timer = setInterval(() => {
      setOtpCountdown((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => clearInterval(timer);
  }, [otpCountdown]);

  const markTouched = (field: FieldKey) => {
    setTouched((prev) => (prev[field] ? prev : { ...prev, [field]: true }));
  };

  const normalizedMobile = mobileNumber.replace(/\s+/g, "").trim();
  const trimmedName = fullName.trim();
  const trimmedEmail = email.trim().toLowerCase();
  const trimmedLocation = location.trim();
  const trimmedFpoName = fpoName.trim();

  const isNameValid = trimmedName.length >= 2;
  const isMobileValid = /^\+?\d{10,15}$/.test(normalizedMobile);
  const isEmailValid =
    trimmedEmail.length > 0 && /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(trimmedEmail);
  const isLocationValid = trimmedLocation.length >= 2;
  const isFpoNameValid = role !== "FPO" || trimmedFpoName.length >= 2;
  const passwordPolicyError = password.length > 0 ? validatePasswordPolicyClient(password) : null;
  const isPasswordValid = password.length > 0 && passwordPolicyError === null;
  const isConfirmValid =
    isPasswordValid && confirmPassword.length > 0 && confirmPassword === password;
  const passwordStrength = getPasswordStrength(password);

  const renderFeedback = (state: FeedbackState) => {
    if (state.text) {
      return state.text;
    }
    if (state.key === "feedback.registerSuccessRedirect") {
      const msgText = state.rawMessage
        ? translateApiMessage(
            state.rawMessage,
            "auth.register.feedback.registerSuccessFallback"
          )
        : t("feedback.registerSuccessFallback");
      return t("feedback.registerSuccessRedirect", { message: msgText });
    }
    if (state.rawMessage && state.key) {
      return translateApiMessage(state.rawMessage, `auth.register.${state.key}`);
    }
    return state.key ? t(state.key) : "";
  };

  const handleMobileChange = (value: string) => {
    setMobileNumber(value);
    if (formFeedback?.type === "error") {
      setFormFeedback(null);
    }
  };

  const handleEmailChange = (value: string) => {
    setEmail(value);
    if (otpSent || otpVerified || otpCode || otpFeedback || otpCountdown > 0) {
      setOtpSent(false);
      setOtpVerified(false);
      setOtpCode("");
      setOtpCountdown(0);
      setOtpFeedback(null);
    }
    if (formFeedback?.type === "error") {
      setFormFeedback(null);
    }
  };

  const handleSendOtp = async (isResend = false) => {
    if (
      sendingOtp ||
      verifyingOtp ||
      submitting ||
      (isResend && otpCountdown > 0)
    )
      return;

    if (!isEmailValid) {
      setOtpFeedback({
        type: "error",
        text: "Enter a valid email address before requesting verification OTP.",
      });
      return;
    }

    setSendingOtp(true);
    setOtpFeedback(null);
    setFormFeedback(null);

    try {
      const payload = isResend
        ? await authApi.resendOtp({
            destination: trimmedEmail,
            purpose: "EMAIL_VERIFICATION",
          })
        : await authApi.sendOtp({
            destination: trimmedEmail,
            purpose: "EMAIL_VERIFICATION",
          });

      setOtpSent(true);
      setOtpVerified(false);
      setOtpCountdown(60);
      setOtpFeedback({
        type: "info",
        text:
          payload.message ||
          `A 6-digit verification code has been sent to ${maskEmail(trimmedEmail)}.`,
      });
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 429 && err.retryAfterSeconds) {
          setOtpCountdown(err.retryAfterSeconds);
        }
        setOtpFeedback({ type: "error", text: err.message });
      } else {
        setOtpFeedback({
          type: "error",
          text: "Unable to reach the email verification service. Please try again.",
        });
      }
    } finally {
      setSendingOtp(false);
    }
  };

  const handleVerifyOtp = async () => {
    if (verifyingOtp || sendingOtp || submitting) return;

    const cleanOtp = otpCode.trim();
    if (!/^\d{6}$/.test(cleanOtp)) {
      setOtpFeedback({
        type: "error",
        key: "validation.otpMustBe6Digits",
      });
      return;
    }

    setVerifyingOtp(true);
    setOtpFeedback(null);
    setFormFeedback(null);

    try {
      const payload = await authApi.verifyOtp({
        destination: trimmedEmail,
        otp: cleanOtp,
        purpose: "EMAIL_VERIFICATION",
      });

      if (!payload.success) {
        setOtpVerified(false);
        setOtpFeedback({
          type: "error",
          text: payload.message || "Invalid or expired OTP. Please check and try again.",
        });
        return;
      }

      setOtpVerified(true);
      setOtpCountdown(0);
      setOtpFeedback({
        type: "success",
        text: payload.message || "Email address verified successfully.",
      });
    } catch (err) {
      setOtpVerified(false);
      if (err instanceof ApiError) {
        setOtpFeedback({ type: "error", text: err.message });
      } else {
        setOtpFeedback({
          type: "error",
          text: "Unable to verify OTP right now. Please try again.",
        });
      }
    } finally {
      setVerifyingOtp(false);
    }
  };

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (submitting) return;

    setFormFeedback(null);

    if (trimmedName.length < 2) {
      setFormFeedback({
        type: "error",
        key: "validation.nameRequiredSubmit",
      });
      return;
    }

    if (!isMobileValid) {
      setFormFeedback({
        type: "error",
        key: "validation.mobileInvalidSubmit",
      });
      return;
    }

    if (!isEmailValid) {
      setFormFeedback({
        type: "error",
        text: "Please enter a valid mandatory email address.",
      });
      return;
    }

    if (!otpVerified) {
      setFormFeedback({
        type: "error",
        text: "Please send and verify your email OTP before creating an account.",
      });
      return;
    }

    if (role === "FPO" && trimmedFpoName.length < 2) {
      setFormFeedback({
        type: "error",
        text: "FPO name is required when registering as an FPO.",
      });
      return;
    }

    const policyError = validatePasswordPolicyClient(password);
    if (policyError) {
      setFormFeedback({
        type: "error",
        text: policyError,
      });
      return;
    }

    if (password !== confirmPassword) {
      setFormFeedback({
        type: "error",
        key: "validation.passwordsMismatchSubmit",
      });
      return;
    }

    setSubmitting(true);

    try {
      const payload = await authApi.register({
        fullName: trimmedName,
        mobileNumber: normalizedMobile,
        email: trimmedEmail,
        ...(trimmedLocation ? { location: trimmedLocation } : {}),
        ...(locale ? { preferredLanguage: locale } : {}),
        ...(role === "FPO"
          ? {
              fpoName: trimmedFpoName,
              ...(fpoRegistrationNumber.trim()
                ? { fpoRegistrationNumber: fpoRegistrationNumber.trim() }
                : {}),
              ...(operatingArea.trim()
                ? { operatingArea: operatingArea.trim() }
                : {}),
            }
          : {}),
        ...(role === "BUYER" && organizationName.trim()
          ? { organizationName: organizationName.trim() }
          : {}),
        password,
        role,
      });

      setPassword("");
      setConfirmPassword("");
      setFormFeedback({
        type: "success",
        key: "feedback.registerSuccessRedirect",
        rawMessage: payload.message || undefined,
      });

      redirectTimerRef.current = setTimeout(() => {
        router.push("/login");
      }, 900);
    } catch (err) {
      if (err instanceof ApiError) {
        setFormFeedback({ type: "error", text: err.message });
      } else {
        setFormFeedback({
          type: "error",
          key: "feedback.networkError",
        });
      }
    } finally {
      setSubmitting(false);
    }
  };

  if (status === "loading" || (status === "authenticated" && activeRole)) {
    return (
      <main className="flex min-h-screen w-screen max-w-full items-center justify-center bg-[#0E3524] text-white">
        <div role="status" aria-live="polite" className="flex flex-col items-center">
          <Loader2 className="h-8 w-8 animate-spin text-emerald-300" />
          <p className="mt-3 text-sm font-medium text-emerald-100">
            {status === "authenticated" ? "Redirecting to your dashboard..." : "Checking session..."}
          </p>
        </div>
      </main>
    );
  }

  // Commented by agent, reason: Use canonical Tailwind v4 classes max-w-360, lg:max-h-195, aspect-16/10, sm:aspect-video, lg:max-w-125, xl:max-w-135, max-w-140, rounded-3xl, sm:rounded-4xl, lg:max-w-155
  // max-w-[1440px], lg:max-h-[780px], aspect-[16/10], sm:aspect-[16/9], lg:max-w-[500px], xl:max-w-[540px], max-w-[560px], rounded-[24px], sm:rounded-[32px], lg:max-w-[620px]
  // End commented by agent
  return (
    <main className="relative min-h-screen w-full overflow-x-hidden bg-[#0E3524] text-slate-900">
      {/* Mobile / Tablet Ambient Emerald Backdrop (avoids portrait background distortion) */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed inset-0 z-0 lg:hidden"
        style={{
          background:
            "radial-gradient(circle at 22% 18%, rgba(23, 107, 58, 0.42) 0%, rgba(14, 53, 36, 0.96) 58%, rgba(7, 31, 20, 1) 100%)",
        }}
      />

      {/* Desktop Full-Screen Agricultural Marketplace Background Layer (preserved verbatim on lg+) */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed inset-0 z-0 hidden overflow-hidden lg:block"
      >
        <div
          className="kn-reg-bg-zoom h-full w-full"
          style={{
            backgroundImage: `url("${BANNER_URL}")`,
            backgroundSize: "cover",
            backgroundPosition: "center",
            backgroundRepeat: "no-repeat",
          }}
        />
        {/* Subtle top/bottom emerald scrim preserving the farmer & buyer handshake center-left */}
        <div
          className="absolute inset-0"
          style={{
            background:
              "linear-gradient(180deg, rgba(6, 28, 19, 0.44) 0%, rgba(6, 28, 19, 0.04) 24%, rgba(6, 28, 19, 0.06) 54%, rgba(5, 25, 17, 0.72) 78%, rgba(4, 20, 14, 0.90) 100%)",
          }}
        />
        <div
          className="absolute inset-0"
          style={{
            background:
              "radial-gradient(circle at 16% 88%, rgba(4, 21, 14, 0.62) 0%, rgba(4, 21, 14, 0) 54%)",
          }}
        />
      </div>

      {/* Main Viewport Content */}
      <div className="relative z-10 mx-auto flex min-h-screen w-full max-w-360 flex-col justify-between gap-4 px-3 py-4 sm:gap-5 sm:px-6 sm:py-5 lg:flex-row lg:items-center lg:justify-between lg:gap-10 lg:px-10 lg:py-3.5 xl:px-12">
        {/* Left Side — Header + Mobile Hero Card (< lg) / Desktop Floating Copy (lg+) */}
        <section className="flex flex-col justify-between text-white lg:min-h-[calc(100vh-2.25rem)] lg:max-h-195 lg:flex-1 lg:py-1">
          {/* Section A: Top Brand Identity + Language Switcher */}
          <div
            className="kn-reg-fade-up flex items-center justify-between gap-2 sm:gap-3"
            style={{ "--reg-delay": "0ms" } as React.CSSProperties}
          >
            <Link
              href="/"
              className="group flex min-w-0 items-center gap-2.5 transition-opacity hover:opacity-95 sm:gap-3"
            >
              <Image
                src="/kisan_nexus_logo_white_bg.png"
                alt={tCommon("logoAlt")}
                width={44}
                height={44}
                priority
                className="h-9 w-9 shrink-0 rounded-xl object-contain shadow-md ring-1 ring-white/25 transition-transform duration-300 group-hover:scale-105 sm:h-11 sm:w-11"
              />
              <div className="min-w-0 [text-shadow:0_2px_12px_rgba(0,0,0,0.45)]">
                <div className="truncate text-base font-bold leading-tight tracking-tight text-white sm:text-xl">
                  {tCommon("brandName")}
                </div>
                <div className="truncate text-[10px] font-medium tracking-wide text-emerald-200 sm:text-xs">
                  {tCommon("taglineSpace")}
                </div>
              </div>
            </Link>

            <LanguageSwitcher variant="glass" className="shrink-0" />
          </div>

          {/* Section B (Mobile & Tablet < 1024px): Dedicated Framed Hero Banner focusing on Farmer & Buyer Handshake */}
          <div
            className="kn-reg-fade-up mt-3 overflow-hidden rounded-2xl border border-emerald-400/25 bg-[#0A2F1F] shadow-[0_18px_42px_-12px_rgba(3,18,12,0.75)] sm:mt-4 sm:rounded-3xl lg:hidden"
            style={{ "--reg-delay": "70ms" } as React.CSSProperties}
          >
            <div className="relative aspect-16/10 w-full overflow-hidden sm:aspect-video">
              <Image
                src="/Farmer’s Market Handshake Banner.png"
                alt="Farmer and buyer shaking hands at Kisan Nexus agricultural marketplace"
                fill
                loading="eager"
                sizes="(max-width: 1023px) 100vw, 1px"
                className="object-cover object-[18%_35%] sm:object-[20%_38%]"
              />
              <div
                aria-hidden="true"
                className="pointer-events-none absolute inset-0"
                style={{
                  background:
                    "linear-gradient(180deg, rgba(6, 28, 19, 0.16) 0%, rgba(6, 28, 19, 0.0) 32%, rgba(6, 28, 19, 0.08) 68%, rgba(10, 47, 31, 0.94) 99%)",
                }}
              />
            </div>

            <div className="relative -mt-1.5 bg-linear-to-b from-[#0A2F1F] to-[#0C3523] px-4 pt-1.5 pb-4 sm:px-6 sm:pt-2 sm:pb-5">
              <p className="mb-1 text-[10.5px] font-semibold uppercase tracking-[0.2em] text-emerald-300 sm:text-xs">
                {t("eyebrow")}
              </p>

              <h1 className="text-[1.4rem] font-bold leading-[1.15] tracking-tight text-white sm:text-3xl">
                {t("heroLine1")}
                <br />
                {t("heroLine2")}
              </h1>

              <p className="mt-2 max-w-xl text-[13px] leading-relaxed text-emerald-50/95 sm:text-[14.5px]">
                {t("heroDescription")}
              </p>

              <ul className="mt-3 grid grid-cols-1 gap-x-4 gap-y-1.5 min-[400px]:grid-cols-2 sm:mt-3.5 sm:gap-y-2">
                {BENEFIT_KEYS.map((benefitKey, idx) => (
                  <li
                    key={`mobile-${benefitKey}`}
                    className="kn-reg-benefit flex items-center gap-2 text-xs font-medium text-white/95 sm:text-[13.5px]"
                    style={{ "--reg-delay": `${210 + idx * 55}ms` } as React.CSSProperties}
                  >
                    <span className="flex h-4.5 w-4.5 shrink-0 items-center justify-center rounded-full bg-emerald-400/20 text-emerald-300 ring-1 ring-emerald-300/40 sm:h-5 sm:w-5">
                      <Check className="h-2.5 w-2.5 stroke-[2.75] sm:h-3 sm:w-3" />
                    </span>
                    <span className="min-w-0 leading-snug">{t(benefitKey)}</span>
                  </li>
                ))}
              </ul>
            </div>
          </div>

          {/* Desktop Lower-Left Marketplace Messaging (preserved verbatim on lg+) */}
          <div className="hidden lg:mt-auto lg:block lg:max-w-125 xl:max-w-135">
            <p
              className="kn-reg-fade-up mb-2 text-[11px] font-semibold uppercase tracking-[0.22em] text-emerald-300 [text-shadow:0_1px_10px_rgba(0,0,0,0.5)] sm:text-xs"
              style={{ "--reg-delay": "90ms" } as React.CSSProperties}
            >
              {t("eyebrow")}
            </p>

            <h1
              className="kn-reg-fade-up text-2xl font-bold leading-[1.15] tracking-tight text-white [text-shadow:0_2px_18px_rgba(0,0,0,0.55)] sm:text-3xl lg:text-[2.25rem] xl:text-[2.5rem]"
              style={{ "--reg-delay": "160ms" } as React.CSSProperties}
            >
              {t("heroLine1")}
              <br />
              {t("heroLine2")}
            </h1>

            <p
              className="kn-reg-fade-up mt-2.5 max-w-md text-sm leading-relaxed text-white/95 [text-shadow:0_1px_12px_rgba(0,0,0,0.55)] sm:text-[15px]"
              style={{ "--reg-delay": "230ms" } as React.CSSProperties}
            >
              {t("heroDescription")}
            </p>

            {/* Four Benefits with Subtle Green Check Icons */}
            <ul className="mt-4 grid grid-cols-1 gap-x-5 gap-y-2 sm:grid-cols-2 lg:mt-5">
              {BENEFIT_KEYS.map((benefitKey, idx) => (
                <li
                  key={benefitKey}
                  className="kn-reg-benefit flex items-center gap-2.5 text-xs font-medium text-white/95 [text-shadow:0_1px_10px_rgba(0,0,0,0.5)] sm:text-[13.5px]"
                  style={{ "--reg-delay": `${290 + idx * 70}ms` } as React.CSSProperties}
                >
                  <span
                    className="kn-reg-icon-pop flex h-5 w-5 shrink-0 items-center justify-center rounded-full bg-emerald-400/20 text-emerald-300 ring-1 ring-emerald-300/40"
                    style={{ "--reg-delay": `${320 + idx * 70}ms` } as React.CSSProperties}
                  >
                    <Check className="h-3 w-3 stroke-[2.75]" />
                  </span>
                  <span>{t(benefitKey)}</span>
                </li>
              ))}
            </ul>

            <p
              className="kn-reg-fade-up mt-4 text-xs font-medium text-emerald-100/80 [text-shadow:0_1px_8px_rgba(0,0,0,0.45)] lg:mt-5"
              style={{ "--reg-delay": "580ms" } as React.CSSProperties}
            >
              {t("copyright")}
            </p>
          </div>
        </section>

        {/* Section C / Desktop Right Side — Refined Emerald Glassmorphic Registration Card */}
        <section
          aria-label={t("formAriaLabel")}
          className="kn-reg-card-in w-full max-w-140 self-center rounded-3xl border border-[#A8F5C7]/30 bg-[#0B3B25]/58 p-4 shadow-[0_28px_80px_-14px_rgba(4,24,16,0.62)] ring-1 ring-white/15 backdrop-blur-lg sm:rounded-4xl sm:p-6 lg:w-[44%] lg:max-w-155 lg:shrink-0 lg:bg-[#0B3B25]/48 lg:px-7 lg:py-4.5 xl:px-8 xl:py-5"
        >
          <div
            className="kn-reg-field-in mb-2.5"
            style={{ "--reg-delay": "140ms" } as React.CSSProperties}
          >
            <h2 className="text-[1.4rem] font-bold tracking-tight text-white [text-shadow:0_2px_10px_rgba(4,24,16,0.38)] sm:text-[1.5rem]">
              {t("heading")}
            </h2>
            <p className="mt-0.5 text-[13px] font-medium text-[#E1F2E7]">
              {t("subtitle")}
            </p>
          </div>

          {/* Interactive Role Selection Cards */}
          <div
            className="kn-reg-field-in mb-2.5"
            style={{ "--reg-delay": "200ms" } as React.CSSProperties}
          >
            <span className="mb-1.5 block text-[10.5px] font-semibold uppercase tracking-[0.16em] text-[#C7F4D8]">
              {t("selectRoleHeading")}
            </span>
            <div
              className="grid grid-cols-1 gap-2 min-[400px]:grid-cols-3 sm:gap-2.5"
              role="radiogroup"
              aria-label={t("roleGroupAriaLabel")}
            >
              {ROLE_OPTIONS.map((option) => {
                const active = role === option.value;
                const Icon = option.icon;
                return (
                  <button
                    key={option.value}
                    type="button"
                    role="radio"
                    aria-checked={active}
                    onClick={() => {
                      setRole(option.value);
                      if (formFeedback?.type === "error") setFormFeedback(null);
                    }}
                    className={`group relative flex flex-row items-center justify-between gap-2.5 rounded-2xl border px-3 py-2.5 text-left transition-all duration-200 focus:ring-2 focus:ring-[#A8F5C7]/60 focus:outline-none min-[400px]:flex-col min-[400px]:items-start min-[400px]:justify-start min-[400px]:gap-0 min-[400px]:p-2 sm:p-2.5 ${
                      active
                        ? "border-[#20B875] bg-[#DDF8E9] text-[#145B37] shadow-[0_8px_20px_-8px_rgba(32,184,117,0.45)] ring-1 ring-[#20B875]/35 min-[400px]:scale-[1.02]"
                        : "border-[#E1E8E2] bg-[#F3F6F3] text-[#263A30] hover:-translate-y-0.5 hover:border-[#20B875]/65 hover:bg-[#DDF8E9]/60"
                    }`}
                  >
                    <div className="flex items-center gap-2.5 min-[400px]:w-full min-[400px]:justify-between min-[400px]:gap-1">
                      <span
                        className={`flex h-6.5 w-6.5 shrink-0 items-center justify-center rounded-lg transition-colors duration-200 ${
                          active
                            ? "bg-[#16804A] text-white"
                            : "bg-white text-[#718278] group-hover:bg-[#DDF8E9] group-hover:text-[#145B37]"
                        }`}
                      >
                        <Icon className="h-3.5 w-3.5" />
                      </span>
                      <div className="min-[400px]:hidden">
                        <div
                          className={`text-xs font-semibold ${
                            active ? "text-[#145B37]" : "text-[#263A30]"
                          }`}
                        >
                          {t(option.labelKey)}
                        </div>
                        <div
                          className={`text-[10.5px] leading-tight ${
                            active ? "text-[#145B37]/85" : "text-[#263A30]/75"
                          }`}
                        >
                          {t(option.subtitleKey)}
                        </div>
                      </div>
                      {active && (
                        <span className="kn-reg-check-pop hidden h-4 w-4 shrink-0 items-center justify-center rounded-full bg-[#16804A] text-white min-[400px]:flex">
                          <Check className="h-2.5 w-2.5 stroke-[2.75]" />
                        </span>
                      )}
                    </div>
                    {active && (
                      <span className="kn-reg-check-pop flex h-4 w-4 shrink-0 items-center justify-center rounded-full bg-[#16804A] text-white min-[400px]:hidden">
                        <Check className="h-2.5 w-2.5 stroke-[2.75]" />
                      </span>
                    )}
                    <div
                      className={`mt-1.5 hidden text-xs font-semibold min-[400px]:block ${
                        active ? "text-[#145B37]" : "text-[#263A30]"
                      }`}
                    >
                      {t(option.labelKey)}
                    </div>
                    <div
                      className={`hidden text-[10.5px] leading-tight min-[400px]:block ${
                        active ? "text-[#145B37]/85" : "text-[#263A30]/75"
                      }`}
                    >
                      {t(option.subtitleKey)}
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          <form
            onSubmit={handleSubmit}
            autoComplete="off"
            className="space-y-1.5"
            noValidate
          >
            {/* 1. Full name */}
            <div
              className="kn-reg-field-in"
              style={{ "--reg-delay": "250ms" } as React.CSSProperties}
            >
              <div className="mb-0.5 flex items-center justify-between gap-2">
                <label
                  htmlFor="reg-full-name"
                  className="block text-[11.5px] font-medium text-[#F4FFF7]"
                >
                  {t("fields.fullNameLabel")}
                </label>
                {touched.fullName && !isNameValid && (
                  <span className="text-[11px] font-medium text-rose-200">
                    {t("validation.nameMinLength")}
                  </span>
                )}
              </div>
              <div className="group relative">
                <User className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#718278] transition-colors duration-200 group-focus-within:text-[#16804A]" />
                <input
                  id="reg-full-name"
                  type="text"
                  name="kn_full_name"
                  value={fullName}
                  onChange={(e) => setFullName(e.target.value)}
                  onBlur={() => markTouched("fullName")}
                  placeholder={t("fields.fullNamePlaceholder")}
                  autoComplete="off"
                  readOnly={isReadOnly}
                  onFocus={() => setIsReadOnly(false)}
                  required
                  className={`h-9.5 w-full rounded-xl border bg-white pl-10 text-sm text-[#263A30] shadow-xs transition-all duration-200 placeholder:text-[#89958D] focus:ring-3 focus:outline-none sm:h-10 ${
                    isNameValid
                      ? "border-[#20B875]/75 pr-9 focus:border-[#20B875] focus:ring-[#20B875]/20"
                      : touched.fullName
                      ? "border-rose-300 pr-3.5 focus:border-rose-400 focus:ring-rose-300/20"
                      : "border-[#E1E8E2] pr-3.5 focus:border-[#20B875] focus:ring-[#20B875]/20"
                  }`}
                />
                {isNameValid && (
                  <CheckCircle2
                    aria-hidden="true"
                    className="kn-reg-check-pop pointer-events-none absolute top-1/2 right-3 h-4 w-4 -translate-y-1/2 text-[#20B875]"
                  />
                )}
              </div>
            </div>

            {/* 2. Mobile number (mandatory; mobile verification deferred until SMS OTP phase) */}
            <div
              className="kn-reg-field-in"
              style={{ "--reg-delay": "290ms" } as React.CSSProperties}
            >
              <div className="mb-0.5 flex items-center justify-between gap-2">
                <label
                  htmlFor="reg-mobile"
                  className="block text-[11.5px] font-medium text-[#F4FFF7]"
                >
                  {t("fields.mobileLabel")}
                </label>
                {touched.mobile && !isMobileValid && (
                  <span className="text-[11px] font-medium text-rose-200">
                    Enter a valid 10-digit number
                  </span>
                )}
              </div>

              <div className="group relative">
                <Phone className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#718278] transition-colors duration-200 group-focus-within:text-[#16804A]" />
                <input
                  id="reg-mobile"
                  type="tel"
                  inputMode="tel"
                  name="kn_mobile"
                  value={mobileNumber}
                  onChange={(e) => handleMobileChange(e.target.value)}
                  onBlur={() => markTouched("mobile")}
                  placeholder="Enter 10-digit mobile number"
                  autoComplete="off"
                  readOnly={isReadOnly}
                  onFocus={() => setIsReadOnly(false)}
                  required
                  className={`h-9.5 w-full rounded-xl border bg-white pl-10 text-sm text-[#263A30] shadow-xs transition-all duration-200 placeholder:text-[#89958D] focus:ring-3 focus:outline-none sm:h-10 ${
                    isMobileValid
                      ? "border-[#20B875]/75 pr-9 focus:border-[#20B875] focus:ring-[#20B875]/20"
                      : touched.mobile
                      ? "border-rose-300 pr-3.5 focus:border-rose-400 focus:ring-rose-300/20"
                      : "border-[#E1E8E2] pr-3.5 focus:border-[#20B875] focus:ring-[#20B875]/20"
                  }`}
                />
                {isMobileValid && (
                  <CheckCircle2
                    aria-hidden="true"
                    className="kn-reg-check-pop pointer-events-none absolute top-1/2 right-3 h-4 w-4 -translate-y-1/2 text-[#20B875]"
                  />
                )}
              </div>
            </div>

            {/* 3. Email address (mandatory) + Email OTP verification */}
            <div
              className="kn-reg-field-in"
              style={{ "--reg-delay": "330ms" } as React.CSSProperties}
            >
              <div className="mb-0.5 flex items-center justify-between gap-2">
                <label
                  htmlFor="reg-email"
                  className="block text-[11.5px] font-medium text-[#F4FFF7]"
                >
                  Email address
                </label>
                {otpVerified ? (
                  <span className="kn-reg-check-pop inline-flex items-center gap-1 rounded-full bg-[#DDF8E9] px-2 py-0.5 text-[10.5px] font-semibold text-[#145B37]">
                    <CheckCircle2 className="h-3 w-3 text-[#16804A]" />
                    {t("otp.verifiedBadge")}
                  </span>
                ) : touched.email && !isEmailValid ? (
                  <span className="text-[11px] font-medium text-rose-200">
                    Enter a valid email
                  </span>
                ) : null}
              </div>

              <div className="flex gap-2">
                <div className="group relative min-w-0 flex-1">
                  <Mail className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#718278] transition-colors duration-200 group-focus-within:text-[#16804A]" />
                  <input
                    id="reg-email"
                    type="email"
                    name="kn_email"
                    value={email}
                    onChange={(e) => handleEmailChange(e.target.value)}
                    onBlur={() => markTouched("email")}
                    placeholder={t("fields.emailPlaceholder")}
                    autoComplete="off"
                    readOnly={isReadOnly}
                    onFocus={() => setIsReadOnly(false)}
                    required
                    className={`h-9.5 w-full rounded-xl border bg-white pl-10 text-sm text-[#263A30] shadow-xs transition-all duration-200 placeholder:text-[#89958D] focus:ring-3 focus:outline-none sm:h-10 ${
                      otpVerified || isEmailValid
                        ? "border-[#20B875] pr-9 focus:border-[#20B875] focus:ring-[#20B875]/20"
                        : touched.email
                        ? "border-rose-300 pr-3.5 focus:border-rose-400 focus:ring-rose-300/20"
                        : "border-[#E1E8E2] pr-3.5 focus:border-[#20B875] focus:ring-[#20B875]/20"
                    }`}
                  />
                  {isEmailValid && (
                    <CheckCircle2
                      aria-hidden="true"
                      className="kn-reg-check-pop pointer-events-none absolute top-1/2 right-3 h-4 w-4 -translate-y-1/2 text-[#20B875]"
                    />
                  )}
                </div>

                <button
                  type="button"
                  disabled={
                    sendingOtp ||
                    verifyingOtp ||
                    submitting ||
                    otpVerified ||
                    (otpSent && otpCountdown > 0)
                  }
                  onClick={() => handleSendOtp(otpSent)}
                  className={`inline-flex h-9.5 shrink-0 items-center justify-center gap-1.5 whitespace-nowrap rounded-xl border px-2.5 text-xs font-semibold transition-all duration-200 focus:ring-2 focus:ring-[#A8F5C7]/60 focus:outline-none sm:h-10 sm:px-4 ${
                    otpVerified
                      ? "cursor-default border-[#20B875] bg-[#DDF8E9] text-[#145B37]"
                      : "border-[#20B875]/45 bg-[#DDF8E9] text-[#145B37] hover:-translate-y-0.5 hover:border-[#11683B] hover:bg-[#11683B] hover:text-white active:translate-y-0 disabled:translate-y-0 disabled:cursor-not-allowed disabled:opacity-65 disabled:hover:bg-[#DDF8E9] disabled:hover:text-[#145B37]"
                  }`}
                >
                  {sendingOtp ? (
                    <>
                      <Loader2 className="h-3.5 w-3.5 animate-spin" />
                      {t("otp.sending")}
                    </>
                  ) : otpVerified ? (
                    t("otp.otpVerifiedBtn")
                  ) : otpSent ? (
                    otpCountdown > 0 ? (
                      t("otp.resendCountdown", { seconds: otpCountdown })
                    ) : (
                      t("otp.resendOtp")
                    )
                  ) : (
                    t("otp.sendOtp")
                  )}
                </button>
              </div>

              {otpSent && !otpVerified && (
                <div className="kn-reg-otp-reveal mt-1.5 rounded-xl border border-[#20B875]/40 bg-white/95 p-2.5 shadow-sm">
                  <div className="mb-1.5 flex items-center justify-between gap-2 text-[11px] font-medium text-[#145B37]">
                    <span className="inline-flex items-center gap-1">
                      <ShieldCheck className="h-3.5 w-3.5 text-[#16804A]" />
                      {t("otp.enterPrompt")}
                    </span>
                    <button
                      type="button"
                      disabled={sendingOtp || verifyingOtp || otpCountdown > 0}
                      onClick={() => handleSendOtp(true)}
                      className="font-semibold text-[#16804A] underline underline-offset-2 transition-colors hover:text-[#11683B] disabled:cursor-not-allowed disabled:no-underline disabled:opacity-60"
                    >
                      {otpCountdown > 0
                        ? t("otp.resendLinkCountdown", { seconds: otpCountdown })
                        : t("otp.resendLink")}
                    </button>
                  </div>
                  <div className="flex gap-2">
                    <input
                      type="text"
                      inputMode="numeric"
                      maxLength={6}
                      value={otpCode}
                      onChange={(e) =>
                        setOtpCode(e.target.value.replace(/\D/g, "").slice(0, 6))
                      }
                      placeholder="Enter 6-digit email OTP"
                      aria-label="6-digit email verification code"
                      className="h-9 flex-1 rounded-lg border border-[#E1E8E2] bg-white px-3 text-sm tracking-widest text-[#263A30] transition-colors placeholder:tracking-normal placeholder:text-[#89958D] focus:border-[#20B875] focus:outline-none"
                    />
                    <button
                      type="button"
                      disabled={verifyingOtp || sendingOtp || otpCode.length !== 6}
                      onClick={handleVerifyOtp}
                      className="inline-flex h-9 shrink-0 items-center justify-center gap-1.5 rounded-lg bg-[#16804A] px-3.5 text-xs font-semibold text-white transition hover:bg-[#11683B] disabled:cursor-not-allowed disabled:opacity-60"
                    >
                      {verifyingOtp ? (
                        <>
                          <Loader2 className="h-3.5 w-3.5 animate-spin" />
                          {t("otp.checking")}
                        </>
                      ) : (
                        t("otp.verifyOtp")
                      )}
                    </button>
                  </div>
                </div>
              )}

              {otpFeedback && (
                <p
                  role={otpFeedback.type === "error" ? "alert" : "status"}
                  className={`mt-1 rounded-lg px-2.5 py-1 text-[11.5px] font-medium transition-opacity duration-200 ${
                    otpFeedback.type === "error"
                      ? "bg-rose-950/75 text-rose-200"
                      : otpFeedback.type === "success"
                      ? "bg-[#DDF8E9]/90 text-[#145B37]"
                      : "bg-[#082E1C]/65 text-[#C7F4D8]"
                  }`}
                >
                  {renderFeedback(otpFeedback)}
                </p>
              )}
            </div>

            {role === "FPO" && (
              <div className="space-y-1.5 rounded-xl border border-white/15 bg-white/5 p-2.5">
                <div>
                  <div className="mb-0.5 flex items-center justify-between gap-2">
                    <label
                      htmlFor="reg-fpo-name"
                      className="block text-[11.5px] font-medium text-[#F4FFF7]"
                    >
                      FPO name
                    </label>
                    {touched.fpoName && !isFpoNameValid && (
                      <span className="text-[11px] font-medium text-rose-200">
                        Required for FPO accounts
                      </span>
                    )}
                  </div>
                  <div className="group relative">
                    <Building2 className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#718278]" />
                    <input
                      id="reg-fpo-name"
                      type="text"
                      value={fpoName}
                      onChange={(e) => setFpoName(e.target.value)}
                      onBlur={() => markTouched("fpoName")}
                      placeholder="Registered FPO organization name"
                      required
                      className="h-9.5 w-full rounded-xl border border-[#E1E8E2] bg-white pr-3.5 pl-10 text-sm text-[#263A30] shadow-xs placeholder:text-[#89958D] focus:border-[#20B875] focus:outline-none sm:h-10"
                    />
                  </div>
                </div>
                <div className="grid grid-cols-1 gap-1.5 sm:grid-cols-2">
                  <input
                    id="reg-fpo-reg-num"
                    type="text"
                    value={fpoRegistrationNumber}
                    onChange={(e) => setFpoRegistrationNumber(e.target.value)}
                    placeholder="Reg. number (optional)"
                    aria-label="FPO registration number"
                    className="h-9 w-full rounded-xl border border-[#E1E8E2] bg-white px-3 text-xs text-[#263A30] placeholder:text-[#89958D] focus:border-[#20B875] focus:outline-none"
                  />
                  <input
                    id="reg-fpo-area"
                    type="text"
                    value={operatingArea}
                    onChange={(e) => setOperatingArea(e.target.value)}
                    placeholder="Operating area (optional)"
                    aria-label="FPO operating area"
                    className="h-9 w-full rounded-xl border border-[#E1E8E2] bg-white px-3 text-xs text-[#263A30] placeholder:text-[#89958D] focus:border-[#20B875] focus:outline-none"
                  />
                </div>
              </div>
            )}

            {role === "BUYER" && (
              <div>
                <label
                  htmlFor="reg-org-name"
                  className="mb-0.5 block text-[11.5px] font-medium text-[#F4FFF7]"
                >
                  Organization / business name{" "}
                  <span className="font-normal text-[#C7DCCF]">(optional)</span>
                </label>
                <div className="group relative">
                  <Building2 className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#718278]" />
                  <input
                    id="reg-org-name"
                    type="text"
                    value={organizationName}
                    onChange={(e) => setOrganizationName(e.target.value)}
                    placeholder="Company or trader name"
                    className="h-9.5 w-full rounded-xl border border-[#E1E8E2] bg-white pr-3.5 pl-10 text-sm text-[#263A30] shadow-xs placeholder:text-[#89958D] focus:border-[#20B875] focus:outline-none sm:h-10"
                  />
                </div>
              </div>
            )}

            {/* 4. Location */}
            <div
              className="kn-reg-field-in"
              style={{ "--reg-delay": "370ms" } as React.CSSProperties}
            >
              <label
                htmlFor="reg-location"
                className="mb-0.5 block text-[11.5px] font-medium text-[#F4FFF7]"
              >
                {t("fields.locationLabel")}
              </label>
              <div className="group relative">
                <MapPin className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#718278] transition-colors duration-200 group-focus-within:text-[#16804A]" />
                <input
                  id="reg-location"
                  type="text"
                  name="kn_location"
                  value={location}
                  onChange={(e) => setLocation(e.target.value)}
                  onBlur={() => markTouched("location")}
                  placeholder={t("fields.locationPlaceholder")}
                  autoComplete="off"
                  readOnly={isReadOnly}
                  onFocus={() => setIsReadOnly(false)}
                  className={`h-9.5 w-full rounded-xl border bg-white pl-10 text-sm text-[#263A30] shadow-xs transition-all duration-200 placeholder:text-[#89958D] focus:ring-3 focus:outline-none sm:h-10 ${
                    isLocationValid
                      ? "border-[#20B875]/75 pr-9 focus:border-[#20B875] focus:ring-[#20B875]/20"
                      : "border-[#E1E8E2] pr-3.5 focus:border-[#20B875] focus:ring-[#20B875]/20"
                  }`}
                />
                {isLocationValid && (
                  <CheckCircle2
                    aria-hidden="true"
                    className="kn-reg-check-pop pointer-events-none absolute top-1/2 right-3 h-4 w-4 -translate-y-1/2 text-[#20B875]"
                  />
                )}
              </div>
            </div>

            {/* 5. Password + Strength Indicator */}
            <div
              className="kn-reg-field-in"
              style={{ "--reg-delay": "410ms" } as React.CSSProperties}
            >
              <div className="mb-0.5 flex items-center justify-between gap-2">
                <label
                  htmlFor="reg-password"
                  className="block text-[11.5px] font-medium text-[#F4FFF7]"
                >
                  {t("fields.passwordLabel")}
                </label>
                {password.length > 0 ? (
                  <span
                    className={`text-[11px] font-semibold ${passwordStrength.textClass}`}
                  >
                    {t(passwordStrength.labelKey)}
                    {!isPasswordValid ? " (min 12 chars)" : ""}
                  </span>
                ) : touched.password ? (
                  <span className="text-[11px] font-medium text-rose-200">
                    Minimum 12 characters required
                  </span>
                ) : null}
              </div>

              <div className="group relative">
                <LockKeyhole className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#718278] transition-colors duration-200 group-focus-within:text-[#16804A]" />
                <input
                  id="reg-password"
                  type={showPassword ? "text" : "password"}
                  name="kn_password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  onBlur={() => markTouched("password")}
                  placeholder="Minimum 12 characters"
                  autoComplete="new-password"
                  readOnly={isReadOnly}
                  onFocus={() => setIsReadOnly(false)}
                  required
                  className={`h-9.5 w-full rounded-xl border bg-white pr-10 pl-10 text-sm text-[#263A30] shadow-xs transition-all duration-200 placeholder:text-[#89958D] focus:ring-3 focus:outline-none sm:h-10 ${
                    isPasswordValid
                      ? "border-[#20B875]/75 focus:border-[#20B875] focus:ring-[#20B875]/20"
                      : touched.password
                      ? "border-rose-300 focus:border-rose-400 focus:ring-rose-300/20"
                      : "border-[#E1E8E2] focus:border-[#20B875] focus:ring-[#20B875]/20"
                  }`}
                />
                <button
                  type="button"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={
                    showPassword
                      ? t("fields.hidePassword")
                      : t("fields.showPassword")
                  }
                  className="absolute top-1/2 right-3 -translate-y-1/2 rounded-md p-1 text-[#718278] transition-all duration-150 hover:scale-110 hover:text-[#145B37] focus:outline-none"
                >
                  {showPassword ? (
                    <EyeOff className="h-4 w-4" />
                  ) : (
                    <Eye className="h-4 w-4" />
                  )}
                </button>
              </div>

              {password.length > 0 && (
                <div
                  aria-label={t("strength.ariaLabel", {
                    label: t(passwordStrength.labelKey),
                  })}
                  className="mt-1 grid grid-cols-4 gap-1"
                >
                  {[1, 2, 3, 4].map((step) => (
                    <span
                      key={step}
                      className={`h-1 rounded-full transition-colors duration-200 ${
                        passwordStrength.score >= step
                          ? passwordStrength.barClass
                          : "bg-white/20"
                      }`}
                    />
                  ))}
                </div>
              )}
            </div>

            {/* 6. Confirm password + Matching Feedback */}
            <div
              className="kn-reg-field-in"
              style={{ "--reg-delay": "450ms" } as React.CSSProperties}
            >
              <div className="mb-0.5 flex items-center justify-between gap-2">
                <label
                  htmlFor="reg-confirm-password"
                  className="block text-[11.5px] font-medium text-[#F4FFF7]"
                >
                  {t("fields.confirmPasswordLabel")}
                </label>
                {confirmPassword.length > 0 && (
                  <span
                    className={`inline-flex items-center gap-1 text-[11px] font-medium ${
                      isConfirmValid ? "text-[#A8F5C7]" : "text-rose-200"
                    }`}
                  >
                    {isConfirmValid ? (
                      <>
                        <CheckCircle2 className="h-3 w-3" />
                        {t("validation.passwordsMatch")}
                      </>
                    ) : (
                      t("validation.passwordsMismatch")
                    )}
                  </span>
                )}
              </div>

              <div className="group relative">
                <LockKeyhole className="pointer-events-none absolute top-1/2 left-3.5 h-4 w-4 -translate-y-1/2 text-[#718278] transition-colors duration-200 group-focus-within:text-[#16804A]" />
                <input
                  id="reg-confirm-password"
                  type={showConfirmPassword ? "text" : "password"}
                  name="kn_confirm_password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  onBlur={() => markTouched("confirmPassword")}
                  placeholder={t("fields.confirmPasswordPlaceholder")}
                  autoComplete="new-password"
                  readOnly={isReadOnly}
                  onFocus={() => setIsReadOnly(false)}
                  required
                  className={`h-9.5 w-full rounded-xl border bg-white pr-10 pl-10 text-sm text-[#263A30] shadow-xs transition-all duration-200 placeholder:text-[#89958D] focus:ring-3 focus:outline-none sm:h-10 ${
                    isConfirmValid
                      ? "border-[#20B875]/75 focus:border-[#20B875] focus:ring-[#20B875]/20"
                      : confirmPassword.length > 0 || touched.confirmPassword
                      ? "border-rose-300 focus:border-rose-400 focus:ring-rose-300/20"
                      : "border-[#E1E8E2] focus:border-[#20B875] focus:ring-[#20B875]/20"
                  }`}
                />
                <button
                  type="button"
                  onClick={() => setShowConfirmPassword((prev) => !prev)}
                  aria-label={
                    showConfirmPassword
                      ? t("fields.hideConfirmPassword")
                      : t("fields.showConfirmPassword")
                  }
                  className="absolute top-1/2 right-3 -translate-y-1/2 rounded-md p-1 text-[#718278] transition-all duration-150 hover:scale-110 hover:text-[#145B37] focus:outline-none"
                >
                  {showConfirmPassword ? (
                    <EyeOff className="h-4 w-4" />
                  ) : (
                    <Eye className="h-4 w-4" />
                  )}
                </button>
              </div>
            </div>

            {/* Overall Form Feedback */}
            {formFeedback && (
              <div
                role={formFeedback.type === "error" ? "alert" : "status"}
                className={`rounded-xl border px-3.5 py-2 text-xs font-medium ${
                  formFeedback.type === "error"
                    ? "border-rose-300/70 bg-rose-950/75 text-rose-100"
                    : "border-[#20B875]/60 bg-[#DDF8E9]/95 text-[#145B37]"
                }`}
              >
                {renderFeedback(formFeedback)}
              </div>
            )}

            {/* Primary Action */}
            <div
              className="kn-reg-field-in pt-1"
              style={{ "--reg-delay": "490ms" } as React.CSSProperties}
            >
              <button
                type="submit"
                disabled={submitting}
                className="group flex h-10.5 w-full items-center justify-center gap-2 rounded-xl bg-[#16804A] px-5 text-sm font-semibold text-white shadow-[0_10px_24px_-6px_rgba(4,24,16,0.55)] transition-all duration-200 hover:-translate-y-0.5 hover:bg-[#11683B] hover:shadow-[0_14px_28px_-6px_rgba(4,24,16,0.65)] active:translate-y-0 active:scale-[0.99] focus:ring-3 focus:ring-[#A8F5C7]/45 focus:outline-none disabled:translate-y-0 disabled:cursor-not-allowed disabled:opacity-65 sm:h-11"
              >
                {submitting ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    {t("submit.creatingAccount")}
                  </>
                ) : (
                  <>
                    {t("submit.createAccount")}
                    <ArrowRight className="h-4 w-4 transition-transform duration-200 group-hover:translate-x-1" />
                  </>
                )}
              </button>
            </div>
          </form>

          <p
            className="kn-reg-field-in mt-2.5 text-center text-[13px] font-medium text-[#E1F2E7]"
            style={{ "--reg-delay": "530ms" } as React.CSSProperties}
          >
            {t("footer.alreadyHaveAccount")}{" "}
            <Link
              href="/login"
              className="font-semibold text-[#A8F5C7] underline-offset-2 transition-colors duration-200 hover:text-white hover:underline"
            >
              {t("footer.login")}
            </Link>
          </p>
        </section>

        {/* Mobile / Tablet Footer Copyright (< lg) */}
        <p className="pb-2 text-center text-xs font-medium text-emerald-100/75 lg:hidden">
          {t("copyright")}
        </p>
      </div>
    </main>
  );
}
