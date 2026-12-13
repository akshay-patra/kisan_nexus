"use client";

import { AlertTriangle, ChevronDown, Globe } from "lucide-react";
import { Locale, SUPPORTED_LOCALES } from "@/i18n/config";
import { useI18n, useTranslations } from "@/i18n/I18nProvider";

export function LanguageSwitcher({
  variant = "light",
  className = "",
}: {
  variant?: "light" | "glass";
  className?: string;
}) {
  const { locale, setLocale, languageSyncStatus } = useI18n();
  const t = useTranslations("common.language");

  const isGlass = variant === "glass";

  // Commented by agent, reason: Use canonical Tailwind v4 spacing class min-w-24 instead of min-w-[96px]
  // className={`h-9 min-w-[96px] cursor-pointer ...`}
  // End commented by agent
  return (
    <div className={`relative inline-flex items-center gap-1.5 ${className}`}>
      <div className="relative inline-flex items-center">
        <Globe
          aria-hidden="true"
          className={`pointer-events-none absolute left-2.5 h-3.5 w-3.5 ${
            isGlass ? "text-emerald-200" : "text-[#176b3a]"
          }`}
        />
        <select
          aria-label={t("selectAriaLabel")}
          value={locale}
          onChange={(e) => setLocale(e.target.value as Locale)}
          className={`h-9 min-w-24 cursor-pointer appearance-none rounded-xl border pr-7 pl-8 text-xs font-semibold transition focus:outline-none focus-visible:ring-2 ${
            isGlass
              ? "border-white/25 bg-[#09271A]/55 text-white backdrop-blur-md hover:bg-[#09271A]/75 focus-visible:ring-emerald-300/60 [&>option]:bg-[#0E3524] [&>option]:text-white"
              : "border-[#dce7dc] bg-white text-[#24502f] shadow-2xs hover:bg-[#eaf2e9] focus-visible:ring-[#176b3a]/40"
          }`}
        >
          {SUPPORTED_LOCALES.map((code) => (
            <option key={code} value={code} lang={code}>
              {t(code)}
            </option>
          ))}
        </select>
        <ChevronDown
          aria-hidden="true"
          className={`pointer-events-none absolute right-2 h-3.5 w-3.5 ${
            isGlass ? "text-emerald-200" : "text-[#59735d]"
          }`}
        />
      </div>

      {languageSyncStatus === "error" && (
        <span
          role="status"
          aria-live="polite"
          title={t("syncError")}
          aria-label={t("syncError")}
          className={`inline-flex h-6 w-6 items-center justify-center rounded-full ${
            isGlass
              ? "bg-amber-400/20 text-amber-200"
              : "bg-amber-50 text-amber-700"
          }`}
        >
          <AlertTriangle className="h-3.5 w-3.5" aria-hidden="true" />
        </span>
      )}
    </div>
  );
}
