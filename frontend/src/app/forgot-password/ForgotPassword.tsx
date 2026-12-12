"use client";

import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import {
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  Eye,
  EyeOff,
  KeyRound,
  Loader2,
  LockKeyhole,
  Mail,
  ShieldCheck,
} from "lucide-react";
import { FormEvent, useEffect, useState } from "react";
import { ApiError } from "@/lib/api/apiError";
import { useAuth } from "@/lib/auth/AuthContext";
import { authApi } from "@/lib/auth/authApi";
import {
  getDashboardRouteForRole,
  maskEmail,
  validatePasswordPolicyClient,
} from "@/lib/auth/authRoutes";

type RecoveryStep = "request" | "verify-otp" | "reset" | "done";

export default function ForgotPassword() {
  const router = useRouter();
  const { status, activeRole, clearAuthState } = useAuth();

  const [step, setStep] = useState<RecoveryStep>("request");
  const [email, setEmail] = useState("");
  const [otp, setOtp] = useState("");
  // Keep resetToken in component memory only; never persist to storage or URLs.
  const [resetToken, setResetToken] = useState<string | null>(null);
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showNewPassword, setShowNewPassword] = useState(false);
  const [showConfirmPassword, setShowConfirmPassword] = useState(false);

  const [cooldownSeconds, setCooldownSeconds] = useState(0);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{
    type: "error" | "success" | "info";
    text: string;
  } | null>(null);

  useEffect(() => {
    if (status === "authenticated" && activeRole && step !== "done") {
      router.replace(getDashboardRouteForRole(activeRole));
    }
  }, [status, activeRole, router, step]);

  useEffect(() => {
    if (cooldownSeconds <= 0) return;
    const timer = setInterval(() => {
      setCooldownSeconds((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 1000);
    return () => clearInterval(timer);
  }, [cooldownSeconds]);

  const normalizedEmail = email.trim().toLowerCase();

  const handleRequestOtp = async (e?: FormEvent<HTMLFormElement>) => {
    if (e) e.preventDefault();
    if (submitting) return;
    setFeedback(null);

    if (
      !normalizedEmail ||
      !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail)
    ) {
      setFeedback({
        type: "error",
        text: "Please enter a valid registered email address.",
      });
      return;
    }

    setSubmitting(true);
    try {
      const response = await authApi.forgotPassword({ email: normalizedEmail });
      setStep("verify-otp");
      setOtp("");
      setCooldownSeconds(60);
      setFeedback({
        type: "info",
        text: response.message,
      });
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.status === 429 && err.retryAfterSeconds) {
          setCooldownSeconds(err.retryAfterSeconds);
        }
        setFeedback({ type: "error", text: err.message });
      } else {
        setFeedback({
          type: "error",
          text: "Unable to send recovery code right now. Please try again.",
        });
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleVerifyOtp = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (submitting) return;
    setFeedback(null);

    const cleanOtp = otp.trim();
    if (!/^\d{6}$/.test(cleanOtp)) {
      setFeedback({
        type: "error",
        text: "Please enter the 6-digit verification code sent to your email.",
      });
      return;
    }

    setSubmitting(true);
    try {
      const response = await authApi.verifyForgotPasswordOtp({
        email: normalizedEmail,
        otp: cleanOtp,
      });
      if (!response.verified || !response.resetToken) {
        setFeedback({
          type: "error",
          text: response.message || "Invalid or expired OTP.",
        });
        return;
      }

      setResetToken(response.resetToken);
      setOtp("");
      setStep("reset");
      setFeedback({
        type: "success",
        text: "Email verified. Enter your new password below.",
      });
    } catch (err) {
      if (err instanceof ApiError) {
        setFeedback({ type: "error", text: err.message });
      } else {
        setFeedback({
          type: "error",
          text: "Unable to verify recovery code. Please try again.",
        });
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleResetPassword = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (submitting) return;
    setFeedback(null);

    if (!resetToken) {
      setStep("request");
      setFeedback({
        type: "error",
        text: "Your password reset session expired. Please request a new code.",
      });
      return;
    }

    const policyError = validatePasswordPolicyClient(newPassword);
    if (policyError) {
      setFeedback({ type: "error", text: policyError });
      return;
    }

    if (newPassword !== confirmPassword) {
      setFeedback({
        type: "error",
        text: "New password and confirmation do not match.",
      });
      return;
    }

    setSubmitting(true);
    try {
      const response = await authApi.resetPassword({
        resetToken,
        newPassword,
        confirmPassword,
      });

      setResetToken(null);
      setNewPassword("");
      setConfirmPassword("");
      clearAuthState();
      setStep("done");
      setFeedback({
        type: "success",
        text:
          response.message ||
          "Your password has been reset. Please log in with your new password.",
      });
    } catch (err) {
      if (err instanceof ApiError) {
        setFeedback({ type: "error", text: err.message });
      } else {
        setFeedback({
          type: "error",
          text: "Unable to reset your password right now. Please try again.",
        });
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="relative min-h-screen w-screen max-w-full overflow-x-hidden bg-[#12372A] text-slate-900">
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
          className="absolute inset-0"
          style={{
            background:
              "linear-gradient(180deg, rgba(12, 46, 32, 0.34) 0%, rgba(16, 56, 39, 0.28) 48%, rgba(9, 34, 24, 0.52) 100%)",
          }}
        />
      </div>

      <div className="relative z-10 flex min-h-screen w-full items-center justify-center px-4 py-8 sm:px-6">
        <section
          aria-label="Password recovery"
          className="kn-login-card-in w-full max-w-116 rounded-[28px] border border-white/65 bg-white/70 p-6 shadow-[0_30px_80px_-16px_rgba(6,28,18,0.48)] ring-1 ring-[#123D2B]/10 backdrop-blur-md sm:p-8"
        >
          <div className="mb-6 border-b border-[#123D2B]/12 pb-5">
            <Link
              href="/"
              className="group inline-flex items-center gap-3 transition-opacity hover:opacity-95"
            >
              <Image
                src="/kisan_nexus_logo_white_bg.png"
                alt="Kisan Nexus Logo"
                width={44}
                height={44}
                priority
                className="h-11 w-11 rounded-xl border border-[#123D2B]/10 object-contain shadow-xs"
              />
              <div>
                <div className="text-lg font-bold leading-tight tracking-tight text-[#123D2B]">
                  Kisan Nexus
                </div>
                <div className="text-xs font-medium text-[#40594B]">
                  Account Recovery
                </div>
              </div>
            </Link>
          </div>

          {step === "request" && (
            <>
              <div className="mb-5">
                <h1 className="text-2xl font-bold tracking-tight text-[#123D2B]">
                  Forgot your password?
                </h1>
                <p className="mt-1.5 text-sm text-[#40594B]">
                  Enter your registered email address and we will send a 6-digit
                  verification code.
                </p>
              </div>

              <form onSubmit={handleRequestOtp} className="space-y-4" noValidate>
                <div>
                  <label
                    htmlFor="recovery-email"
                    className="mb-1.5 block text-sm font-medium text-[#243D31]"
                  >
                    Registered email address
                  </label>
                  <div className="relative">
                    <Mail className="pointer-events-none absolute top-1/2 left-3.5 h-4.5 w-4.5 -translate-y-1/2 text-[#89948C]" />
                    <input
                      id="recovery-email"
                      type="email"
                      autoComplete="email"
                      value={email}
                      onChange={(e) => {
                        setEmail(e.target.value);
                        if (feedback) setFeedback(null);
                      }}
                      placeholder="you@example.com"
                      className="h-11.5 w-full rounded-xl border border-[#123D2B]/15 bg-white/95 pr-4 pl-10.5 text-sm text-[#24332C] shadow-xs placeholder:text-[#89948C] focus:border-[#087A50] focus:ring-4 focus:ring-[#087A50]/15 focus:outline-none"
                    />
                  </div>
                </div>

                {feedback && (
                  <div
                    role={feedback.type === "error" ? "alert" : "status"}
                    className={`rounded-xl border px-3.5 py-2.5 text-xs font-medium ${
                      feedback.type === "error"
                        ? "border-red-300 bg-red-50/95 text-red-700"
                        : "border-[#087A50]/25 bg-emerald-50/95 text-[#123D2B]"
                    }`}
                  >
                    {feedback.text}
                  </div>
                )}

                <button
                  type="submit"
                  disabled={submitting}
                  className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-[#12372A] text-sm font-semibold text-white shadow-md transition hover:bg-[#176b3a] disabled:cursor-not-allowed disabled:opacity-65"
                >
                  {submitting ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" />
                      Sending verification code...
                    </>
                  ) : (
                    <>
                      Send recovery OTP
                      <ArrowRight className="h-4 w-4" />
                    </>
                  )}
                </button>
              </form>
            </>
          )}

          {step === "verify-otp" && (
            <>
              <div className="mb-5">
                <h1 className="text-2xl font-bold tracking-tight text-[#123D2B]">
                  Verify your email
                </h1>
                <p className="mt-1.5 text-sm text-[#40594B]">
                  Enter the 6-digit OTP sent to{" "}
                  <span className="font-semibold text-[#123D2B]">
                    {maskEmail(normalizedEmail)}
                  </span>
                  .
                </p>
              </div>

              <form onSubmit={handleVerifyOtp} className="space-y-4" noValidate>
                <div>
                  <div className="mb-1.5 flex items-center justify-between">
                    <label
                      htmlFor="recovery-otp"
                      className="text-sm font-medium text-[#243D31]"
                    >
                      Verification code
                    </label>
                    <button
                      type="button"
                      disabled={submitting || cooldownSeconds > 0}
                      onClick={() => handleRequestOtp()}
                      className="text-xs font-semibold text-[#087A50] hover:underline disabled:cursor-not-allowed disabled:no-underline disabled:opacity-60"
                    >
                      {cooldownSeconds > 0
                        ? `Resend in ${cooldownSeconds}s`
                        : "Resend OTP"}
                    </button>
                  </div>
                  <div className="relative">
                    <ShieldCheck className="pointer-events-none absolute top-1/2 left-3.5 h-4.5 w-4.5 -translate-y-1/2 text-[#89948C]" />
                    <input
                      id="recovery-otp"
                      type="text"
                      inputMode="numeric"
                      maxLength={6}
                      value={otp}
                      onChange={(e) => {
                        setOtp(e.target.value.replace(/\D/g, "").slice(0, 6));
                        if (feedback) setFeedback(null);
                      }}
                      placeholder="Enter 6-digit code"
                      className="h-11.5 w-full rounded-xl border border-[#123D2B]/15 bg-white/95 pr-4 pl-10.5 text-sm tracking-widest text-[#24332C] shadow-xs placeholder:tracking-normal placeholder:text-[#89948C] focus:border-[#087A50] focus:ring-4 focus:ring-[#087A50]/15 focus:outline-none"
                    />
                  </div>
                </div>

                {feedback && (
                  <div
                    role={feedback.type === "error" ? "alert" : "status"}
                    className={`rounded-xl border px-3.5 py-2.5 text-xs font-medium ${
                      feedback.type === "error"
                        ? "border-red-300 bg-red-50/95 text-red-700"
                        : "border-[#087A50]/25 bg-emerald-50/95 text-[#123D2B]"
                    }`}
                  >
                    {feedback.text}
                  </div>
                )}

                <button
                  type="submit"
                  disabled={submitting}
                  className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-[#12372A] text-sm font-semibold text-white shadow-md transition hover:bg-[#176b3a] disabled:cursor-not-allowed disabled:opacity-65"
                >
                  {submitting ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" />
                      Verifying code...
                    </>
                  ) : (
                    <>
                      Verify OTP
                      <ArrowRight className="h-4 w-4" />
                    </>
                  )}
                </button>

                <button
                  type="button"
                  onClick={() => {
                    setStep("request");
                    setOtp("");
                    setFeedback(null);
                  }}
                  className="flex w-full items-center justify-center gap-1.5 text-xs font-semibold text-[#40594B] hover:text-[#123D2B]"
                >
                  <ArrowLeft className="h-3.5 w-3.5" />
                  Use a different email
                </button>
              </form>
            </>
          )}

          {step === "reset" && (
            <>
              <div className="mb-5">
                <h1 className="text-2xl font-bold tracking-tight text-[#123D2B]">
                  Set a new password
                </h1>
                <p className="mt-1.5 text-sm text-[#40594B]">
                  Choose a strong password (minimum 12 characters, up to 72
                  bytes). All active sessions will be signed out.
                </p>
              </div>

              <form
                onSubmit={handleResetPassword}
                className="space-y-4"
                noValidate
              >
                <div>
                  <label
                    htmlFor="recovery-new-password"
                    className="mb-1.5 block text-sm font-medium text-[#243D31]"
                  >
                    New password
                  </label>
                  <div className="relative">
                    <LockKeyhole className="pointer-events-none absolute top-1/2 left-3.5 h-4.5 w-4.5 -translate-y-1/2 text-[#89948C]" />
                    <input
                      id="recovery-new-password"
                      type={showNewPassword ? "text" : "password"}
                      autoComplete="new-password"
                      value={newPassword}
                      onChange={(e) => {
                        setNewPassword(e.target.value);
                        if (feedback) setFeedback(null);
                      }}
                      placeholder="Minimum 12 characters"
                      className="h-11.5 w-full rounded-xl border border-[#123D2B]/15 bg-white/95 pr-11 pl-10.5 text-sm text-[#24332C] shadow-xs placeholder:text-[#89948C] focus:border-[#087A50] focus:ring-4 focus:ring-[#087A50]/15 focus:outline-none"
                    />
                    <button
                      type="button"
                      onClick={() => setShowNewPassword((p) => !p)}
                      aria-label={
                        showNewPassword ? "Hide password" : "Show password"
                      }
                      className="absolute top-1/2 right-3 -translate-y-1/2 rounded-md p-1 text-[#40594B] hover:text-[#123D2B]"
                    >
                      {showNewPassword ? (
                        <EyeOff className="h-4 w-4" />
                      ) : (
                        <Eye className="h-4 w-4" />
                      )}
                    </button>
                  </div>
                </div>

                <div>
                  <label
                    htmlFor="recovery-confirm-password"
                    className="mb-1.5 block text-sm font-medium text-[#243D31]"
                  >
                    Confirm new password
                  </label>
                  <div className="relative">
                    <KeyRound className="pointer-events-none absolute top-1/2 left-3.5 h-4.5 w-4.5 -translate-y-1/2 text-[#89948C]" />
                    <input
                      id="recovery-confirm-password"
                      type={showConfirmPassword ? "text" : "password"}
                      autoComplete="new-password"
                      value={confirmPassword}
                      onChange={(e) => {
                        setConfirmPassword(e.target.value);
                        if (feedback) setFeedback(null);
                      }}
                      placeholder="Re-enter your new password"
                      className="h-11.5 w-full rounded-xl border border-[#123D2B]/15 bg-white/95 pr-11 pl-10.5 text-sm text-[#24332C] shadow-xs placeholder:text-[#89948C] focus:border-[#087A50] focus:ring-4 focus:ring-[#087A50]/15 focus:outline-none"
                    />
                    <button
                      type="button"
                      onClick={() => setShowConfirmPassword((p) => !p)}
                      aria-label={
                        showConfirmPassword ? "Hide password" : "Show password"
                      }
                      className="absolute top-1/2 right-3 -translate-y-1/2 rounded-md p-1 text-[#40594B] hover:text-[#123D2B]"
                    >
                      {showConfirmPassword ? (
                        <EyeOff className="h-4 w-4" />
                      ) : (
                        <Eye className="h-4 w-4" />
                      )}
                    </button>
                  </div>
                </div>

                {feedback && (
                  <div
                    role={feedback.type === "error" ? "alert" : "status"}
                    className={`rounded-xl border px-3.5 py-2.5 text-xs font-medium ${
                      feedback.type === "error"
                        ? "border-red-300 bg-red-50/95 text-red-700"
                        : "border-[#087A50]/25 bg-emerald-50/95 text-[#123D2B]"
                    }`}
                  >
                    {feedback.text}
                  </div>
                )}

                <button
                  type="submit"
                  disabled={submitting}
                  className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-[#12372A] text-sm font-semibold text-white shadow-md transition hover:bg-[#176b3a] disabled:cursor-not-allowed disabled:opacity-65"
                >
                  {submitting ? (
                    <>
                      <Loader2 className="h-4 w-4 animate-spin" />
                      Resetting password...
                    </>
                  ) : (
                    <>
                      Update password
                      <ArrowRight className="h-4 w-4" />
                    </>
                  )}
                </button>
              </form>
            </>
          )}

          {step === "done" && (
            <div className="space-y-4 text-center">
              <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-full bg-emerald-100 text-[#16804A]">
                <CheckCircle2 className="h-6 w-6" />
              </div>
              <h1 className="text-2xl font-bold text-[#123D2B]">
                Password reset complete
              </h1>
              <p className="text-sm text-[#40594B]">
                {feedback?.text ||
                  "Your password has been updated successfully. Log in again with your new password."}
              </p>
              <Link
                href="/login?reset=success"
                className="flex h-12 w-full items-center justify-center gap-2 rounded-xl bg-[#12372A] text-sm font-semibold text-white shadow-md transition hover:bg-[#176b3a]"
              >
                Continue to login
                <ArrowRight className="h-4 w-4" />
              </Link>
            </div>
          )}

          <div className="mt-6 border-t border-[#123D2B]/12 pt-4 text-center text-sm text-[#40594B]">
            Remembered your password?{" "}
            <Link
              href="/login"
              className="font-semibold text-[#087A50] hover:text-[#123D2B] hover:underline"
            >
              Back to login
            </Link>
          </div>
        </section>
      </div>
    </main>
  );
}
