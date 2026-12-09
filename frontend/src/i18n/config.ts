import en from "../../messages/en.json";
import hi from "../../messages/hi.json";
import mr from "../../messages/mr.json";

export const SUPPORTED_LOCALES = ["en", "hi", "mr"] as const;
export type Locale = (typeof SUPPORTED_LOCALES)[number];

export const DEFAULT_LOCALE: Locale = "en";
export const LOCALE_COOKIE_NAME = "NEXT_LOCALE";
export const LEGACY_LOCALE_COOKIE_NAME = "kisan_nexus_locale";
export const LOCALE_STORAGE_KEY = "NEXT_LOCALE";
export const LEGACY_LOCALE_STORAGE_KEY = "kisan_nexus_locale";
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

function readRawCookie(name: string): string | null {
  if (typeof document === "undefined") return null;
  const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const match = document.cookie.match(new RegExp(`(?:^|;\\s*)${escaped}=([^;]*)`));
  if (!match) return null;
  try {
    return decodeURIComponent(match[1]);
  } catch {
    return match[1];
  }
}

export function readBrowserLocaleCookie(): Locale | null {
  const primary = readRawCookie(LOCALE_COOKIE_NAME);
  if (isValidLocale(primary)) {
    return primary.trim() as Locale;
  }
  const legacy = readRawCookie(LEGACY_LOCALE_COOKIE_NAME);
  if (isValidLocale(legacy)) {
    return legacy.trim() as Locale;
  }
  return null;
}

export function writePersistentLocaleCookie(locale: Locale): void {
  if (!isValidLocale(locale) || typeof document === "undefined") return;
  const safeLocale = normalizeLocale(locale);
  const isHttps =
    typeof window !== "undefined" && window.location.protocol === "https:";
  const secureFlag = isHttps ? "; Secure" : "";

  document.cookie = `${LOCALE_COOKIE_NAME}=${safeLocale}; Path=/; Max-Age=${LOCALE_COOKIE_MAX_AGE_SECONDS}; SameSite=Lax${secureFlag}`;

  // Clean up legacy Phase 2 cookie name if present so only NEXT_LOCALE remains authoritative.
  if (readRawCookie(LEGACY_LOCALE_COOKIE_NAME) !== null) {
    document.cookie = `${LEGACY_LOCALE_COOKIE_NAME}=; Path=/; Max-Age=0; SameSite=Lax${secureFlag}`;
  }
}
