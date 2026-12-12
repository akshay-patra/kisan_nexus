import en from "../../messages/en.json";
import hi from "../../messages/hi.json";
import mr from "../../messages/mr.json";

export const SUPPORTED_LOCALES = ["en", "hi", "mr"] as const;
export type Locale = (typeof SUPPORTED_LOCALES)[number];

export const DEFAULT_LOCALE: Locale = "en";
export const LOCALE_COOKIE_NAME = "NEXT_LOCALE";
export const LEGACY_LOCALE_COOKIE_NAME = "kisan_nexus_locale";
export const LOCALE_COOKIE_MAX_AGE_SECONDS = 31536000; // 365 days (~1 year)

export type TranslationDictionary = typeof en;

export const MESSAGES: Record<Locale, TranslationDictionary> = {
  en,
  hi,
  mr,
};

export const INTL_LOCALES: Record<Locale, string> = {
  en: "en-IN",
  hi: "hi-IN",
  mr: "mr-IN",
};

export function isValidLocale(value: unknown): value is Locale {
  return (
    typeof value === "string" &&
    (SUPPORTED_LOCALES as readonly string[]).includes(value.trim())
  );
}

export function normalizeLocale(value: unknown): Locale {
  if (typeof value === "string") {
    const trimmed = value.trim();
    if ((SUPPORTED_LOCALES as readonly string[]).includes(trimmed)) {
      return trimmed as Locale;
    }
  }
  return DEFAULT_LOCALE;
}

export function resolveLocaleCookie(
  primaryValue?: string | null,
  legacyValue?: string | null
): Locale {
  if (isValidLocale(primaryValue)) {
    return primaryValue.trim() as Locale;
  }
  if (isValidLocale(legacyValue)) {
    return legacyValue.trim() as Locale;
  }
  return DEFAULT_LOCALE;
}

export function getMessages(locale: Locale): TranslationDictionary {
  return MESSAGES[locale] ?? MESSAGES[DEFAULT_LOCALE];
}

export async function persistLocaleCookieViaApi(locale: Locale): Promise<void> {
  if (!isValidLocale(locale)) return;
  try {
    await fetch("/api/i18n/locale", {
      method: "POST",
      credentials: "include",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ locale: normalizeLocale(locale) }),
    });
  } catch {
    // Ignore transient network failures when updating locale cookie
  }
}
