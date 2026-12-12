"use client";

import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";
import {
  DEFAULT_LOCALE,
  INTL_LOCALES,
  isValidLocale,
  Locale,
  MESSAGES,
  normalizeLocale,
  persistLocaleCookieViaApi,
  TranslationDictionary,
} from "./config";
import { apiClient } from "@/lib/api/apiClient";
import { useAuth } from "@/lib/auth/AuthContext";

export interface AuthUser {
  id: number;
  fullName: string;
  mobileNumber: string;
  email?: string | null;
  location?: string | null;
  role: "FARMER" | "FPO" | "BUYER" | "ADMIN";
  preferredLanguage: Locale;
  languagePreferenceExplicit: boolean;
}

type Primitive = string | number;
export type TranslationVars = Record<string, Primitive>;

interface I18nContextValue {
  locale: Locale;
  setLocale: (next: Locale) => void;
  authUser: AuthUser | null;
  authLoading: boolean;
  isAuthenticated: boolean;
  languageSyncStatus: "idle" | "syncing" | "synced" | "error";
  syncAfterLogin: (user: AuthUser) => void;
  logout: () => Promise<void>;
  t: (fullKey: string, vars?: TranslationVars) => string;
  formatNumber: (value: number) => string;
  formatDate: (isoDate: string) => string;
  formatQuantity: (text: string) => string;
  formatCurrencyUnit: (text: string) => string;
  translateStatus: (status: string) => string;
  translateProduce: (produce: string) => string;
  translateQuality: (quality: string) => string;
  translateCategory: (category: string) => string;
  translateApiMessage: (rawMessage: string, fallbackKey: string) => string;
}

const I18nContext = createContext<I18nContextValue | null>(null);
const warnedMissingKeys = new Set<string>();

function lookupPath(obj: unknown, dotPath: string): string | undefined {
  const parts = dotPath.split(".");
  let cursor: unknown = obj;
  for (const part of parts) {
    if (!cursor || typeof cursor !== "object") {
      return undefined;
    }
    cursor = (cursor as Record<string, unknown>)[part];
  }
  return typeof cursor === "string" ? cursor : undefined;
}

function interpolate(template: string, vars?: TranslationVars): string {
  if (!vars) return template;
  return template.replace(/\{(\w+)\}/g, (match, key) => {
    if (Object.prototype.hasOwnProperty.call(vars, key)) {
      return String(vars[key]);
    }
    return match;
  });
}

function resolveKey(
  locale: Locale,
  fullKey: string,
  vars?: TranslationVars
): string {
  const dict: TranslationDictionary = MESSAGES[locale] ?? MESSAGES[DEFAULT_LOCALE];
  const localized = lookupPath(dict, fullKey);
  if (localized !== undefined && localized.trim() !== "") {
    return interpolate(localized, vars);
  }

  if (process.env.NODE_ENV === "development") {
    const warnId = `${locale}:${fullKey}`;
    if (!warnedMissingKeys.has(warnId)) {
      warnedMissingKeys.add(warnId);
      console.warn(
        `[i18n] Missing translation key "${fullKey}" for locale "${locale}". Falling back to English.`
      );
    }
  }

  const fallback = lookupPath(MESSAGES[DEFAULT_LOCALE], fullKey);
  if (fallback !== undefined) {
    return interpolate(fallback, vars);
  }

  return fullKey;
}

export function I18nProvider({
  initialLocale = DEFAULT_LOCALE,
  children,
}: {
  initialLocale?: Locale;
  children: React.ReactNode;
}) {
  const safeInitialLocale = normalizeLocale(initialLocale);
  const auth = useAuth();
  const [locale, setLocaleState] = useState<Locale>(safeInitialLocale);
  const [syncedPreferredLang, setSyncedPreferredLang] = useState<{
    userId: number | null;
    preferredLanguage: Locale;
    explicit: boolean;
  }>({
    userId: null,
    preferredLanguage: DEFAULT_LOCALE,
    explicit: false,
  });
  const [languageSyncStatus, setLanguageSyncStatus] = useState<
    "idle" | "syncing" | "synced" | "error"
  >("idle");
  const lastSyncedDbLocaleRef = useRef<Locale | null>(null);
  const authUserRef = useRef<AuthUser | null>(null);

  const authLoading = auth.isLoading;
  const authUser: AuthUser | null = useMemo(() => {
    if (!auth.isAuthenticated || !auth.user) return null;
    const langMatch = syncedPreferredLang.userId === auth.user.userId;
    return {
      id: auth.user.userId,
      fullName: auth.user.fullName,
      mobileNumber: auth.user.mobileNumber,
      email: auth.user.email,
      role: auth.activeRole ?? "FARMER",
      preferredLanguage: langMatch ? syncedPreferredLang.preferredLanguage : locale,
      languagePreferenceExplicit: langMatch ? syncedPreferredLang.explicit : false,
    };
  }, [auth.isAuthenticated, auth.user, auth.activeRole, syncedPreferredLang, locale]);

  const localeRef = useRef<Locale>(safeInitialLocale);

  useEffect(() => {
    localeRef.current = locale;
  }, [locale]);

  const persistLocalPreference = useCallback((next: Locale) => {
    const safeNext = normalizeLocale(next);
    localeRef.current = safeNext;
    setLocaleState(safeNext);
    void persistLocaleCookieViaApi(safeNext);
  }, []);

  const syncLanguageToDatabase = useCallback(async (next: Locale, userId?: number | null) => {
    setLanguageSyncStatus("syncing");
    try {
      await apiClient.request<{ preferredLanguage: string; updated: boolean }>(
        "/api/user/language",
        {
          method: "PUT",
          body: { preferredLanguage: next },
        }
      );
      lastSyncedDbLocaleRef.current = next;
      setLanguageSyncStatus("synced");
      if (userId) {
        setSyncedPreferredLang({
          userId,
          preferredLanguage: next,
          explicit: true,
        });
      }
    } catch {
      // Preserve current valid browser NEXT_LOCALE preference gracefully if DB/API is temporarily unavailable.
      setLanguageSyncStatus("error");
    }
  }, []);

  useEffect(() => {
    authUserRef.current = authUser;
  }, [authUser]);

  useEffect(() => {
    if (!auth.isAuthenticated || !auth.user) return;
    const userId = auth.user.userId;
    let active = true;

    void Promise.resolve().then(async () => {
      try {
        const data = await apiClient.request<{
          preferredLanguage?: string;
        }>("/api/user/language", { method: "GET" });
        if (!active || !data) return;

        const dbLocale = normalizeLocale(data.preferredLanguage);
        const explicit = dbLocale !== DEFAULT_LOCALE;
        lastSyncedDbLocaleRef.current = dbLocale;
        setSyncedPreferredLang({
          userId,
          preferredLanguage: dbLocale,
          explicit,
        });

        const currentCookieLocale = localeRef.current;
        if (explicit) {
          if (currentCookieLocale !== dbLocale) {
            persistLocalPreference(dbLocale);
          }
        } else if (currentCookieLocale !== DEFAULT_LOCALE) {
          await syncLanguageToDatabase(currentCookieLocale, userId);
        }
      } catch {
        // Keep browser NEXT_LOCALE preference untouched if backend request fails.
      }
    });

    return () => {
      active = false;
    };
  }, [auth.isAuthenticated, auth.user, persistLocalPreference, syncLanguageToDatabase]);

  useEffect(() => {
    document.documentElement.lang = locale;
    const title = resolveKey(locale, "metadata.title");
    if (title && title !== "metadata.title") {
      document.title = title;
    }
  }, [locale]);

  const setLocale = useCallback(
    (next: Locale) => {
      if (!isValidLocale(next)) {
        if (process.env.NODE_ENV === "development") {
          console.warn(
            `[i18n] Rejected invalid locale "${String(next)}". Falling back to "${locale}".`
          );
        }
        return;
      }

      const safeNext = normalizeLocale(next);
      persistLocalPreference(safeNext);

      const currentUser = authUserRef.current;
      if (
        currentUser &&
        (lastSyncedDbLocaleRef.current !== safeNext ||
          !currentUser.languagePreferenceExplicit)
      ) {
        void syncLanguageToDatabase(safeNext, currentUser.id);
      }
    },
    [locale, persistLocalPreference, syncLanguageToDatabase]
  );

  const syncAfterLogin = useCallback(
    (user: AuthUser) => {
      const resolved = normalizeLocale(user.preferredLanguage);
      setSyncedPreferredLang({
        userId: user.id,
        preferredLanguage: resolved,
        explicit: Boolean(user.languagePreferenceExplicit),
      });
      lastSyncedDbLocaleRef.current = resolved;
      setLanguageSyncStatus("synced");
      persistLocalPreference(resolved);
    },
    [persistLocalPreference]
  );

  const logout = useCallback(async () => {
    try {
      await auth.logout();
    } finally {
      // Only clear authentication state; NEXT_LOCALE cookie and DB preferredLanguage remain preserved.
      setSyncedPreferredLang({
        userId: null,
        preferredLanguage: DEFAULT_LOCALE,
        explicit: false,
      });
      setLanguageSyncStatus("idle");
      lastSyncedDbLocaleRef.current = null;
    }
  }, [auth]);

  const t = useCallback(
    (fullKey: string, vars?: TranslationVars) => resolveKey(locale, fullKey, vars),
    [locale]
  );

  const formatNumber = useCallback(
    (value: number) =>
      new Intl.NumberFormat(INTL_LOCALES[locale]).format(value),
    [locale]
  );

  const formatDate = useCallback(
    (isoDate: string) => {
      const parsed = new Date(isoDate);
      if (Number.isNaN(parsed.getTime())) return isoDate;
      return new Intl.DateTimeFormat(INTL_LOCALES[locale], {
        day: "2-digit",
        month: "short",
        year: "numeric",
      }).format(parsed);
    },
    [locale]
  );

  const formatQuantity = useCallback(
    (text: string) => {
      const kgUnit = resolveKey(locale, "common.units.kg");
      const tonnesShort = resolveKey(locale, "common.units.tonnesShort");
      return text
        .replace(/\bkg\b/g, kgUnit)
        .replace(/(\d+(?:\.\d+)?)T\b/g, `$1 ${tonnesShort}`);
    },
    [locale]
  );

  const formatCurrencyUnit = useCallback(
    (text: string) => {
      const perKg = resolveKey(locale, "common.units.perKg");
      const lakh = resolveKey(locale, "common.units.lakh");
      return text.replace(/\/kg\b/g, perKg).replace(/(\d+(?:\.\d+)?)L\b/g, `$1${lakh}`);
    },
    [locale]
  );

  const translateStatus = useCallback(
    (status: string) => {
      const statusMap: Record<string, string> = {
        Active: "common.statuses.active",
        Fulfilled: "common.statuses.fulfilled",
        Matched: "common.statuses.matched",
        Available: "common.statuses.available",
        Pending: "common.statuses.pending",
        Confirmed: "common.statuses.confirmed",
        Delivered: "common.statuses.delivered",
        "In Transit": "common.statuses.inTransit",
        Planned: "common.statuses.planned",
        Ready: "common.statuses.ready",
        Partial: "common.statuses.partial",
        Published: "common.statuses.published",
        Draft: "common.statuses.draft",
        Verified: "common.statuses.verified",
        PENDING: "common.statuses.orderPending",
        CONFIRMED: "common.statuses.orderConfirmed",
        AGGREGATING: "common.statuses.orderAggregating",
        DISPATCHED: "common.statuses.orderDispatched",
        DELIVERED: "common.statuses.orderDelivered",
        "READY FOR MATCH": "common.statuses.readyForMatch",
      };
      const key = statusMap[status];
      return key ? resolveKey(locale, key) : status;
    },
    [locale]
  );

  const translateProduce = useCallback(
    (produce: string) => {
      const produceMap: Record<string, string> = {
        Tomato: "common.produce.tomato",
        Tomatoes: "common.produce.tomatoes",
        "Fresh Tomatoes": "common.produce.freshTomatoes",
        Onion: "common.produce.onion",
        Onions: "common.produce.onions",
        Potato: "common.produce.potato",
        Potatoes: "common.produce.potatoes",
        "Green Chilli": "common.produce.greenChilli",
        Wheat: "common.produce.wheat",
        Rice: "common.produce.rice",
        Cauliflower: "common.produce.cauliflower",
        Other: "common.produce.other",
      };
      const key = produceMap[produce];
      return key ? resolveKey(locale, key) : produce;
    },
    [locale]
  );

  const translateQuality = useCallback(
    (quality: string) => {
      const qualityMap: Record<string, string> = {
        Premium: "common.quality.premium",
        "Grade A": "common.quality.gradeA",
        "Grade B": "common.quality.gradeB",
        "Grade C": "common.quality.gradeC",
      };
      const key = qualityMap[quality];
      return key ? resolveKey(locale, key) : quality;
    },
    [locale]
  );

  const translateCategory = useCallback(
    (category: string) => {
      const categoryMap: Record<string, string> = {
        All: "common.categories.all",
        Vegetables: "common.categories.vegetables",
        Grains: "common.categories.grains",
        Fruits: "common.categories.fruits",
        "Multiple Categories": "common.categories.multiple",
      };
      const key = categoryMap[category];
      return key ? resolveKey(locale, key) : category;
    },
    [locale]
  );

  const translateApiMessage = useCallback(
    (rawMessage: string, fallbackKey: string) => {
      const trimmed = rawMessage.trim();
      if (!trimmed) return resolveKey(locale, fallbackKey);
      if (locale === "en") return trimmed;

      const lower = trimmed.toLowerCase();
      if (lower.includes("otp sent")) {
        return resolveKey(locale, "auth.register.apiMessages.otpSent");
      }
      if (lower.includes("otp resent")) {
        return resolveKey(locale, "auth.register.apiMessages.otpResent");
      }
      if (lower.includes("otp verified")) {
        return resolveKey(locale, "auth.register.apiMessages.otpVerified");
      }
      if (lower.includes("invalid or expired otp")) {
        return resolveKey(locale, "auth.register.apiMessages.otpInvalid");
      }
      if (lower.includes("registration successful")) {
        return resolveKey(locale, "auth.register.apiMessages.registrationSuccess");
      }
      if (lower.includes("mobile") && lower.includes("already")) {
        return resolveKey(
          locale,
          "auth.register.apiMessages.mobileAlreadyRegistered"
        );
      }
      if (lower.includes("email") && lower.includes("already")) {
        return resolveKey(
          locale,
          "auth.register.apiMessages.emailAlreadyRegistered"
        );
      }
      if (lower.includes("otp") && lower.includes("verified")) {
        return resolveKey(locale, "auth.register.apiMessages.otpNotVerified");
      }
      return trimmed;
    },
    [locale]
  );

  const value = useMemo<I18nContextValue>(
    () => ({
      locale,
      setLocale,
      authUser,
      authLoading,
      isAuthenticated: authUser !== null,
      languageSyncStatus,
      syncAfterLogin,
      logout,
      t,
      formatNumber,
      formatDate,
      formatQuantity,
      formatCurrencyUnit,
      translateStatus,
      translateProduce,
      translateQuality,
      translateCategory,
      translateApiMessage,
    }),
    [
      locale,
      setLocale,
      authUser,
      authLoading,
      languageSyncStatus,
      syncAfterLogin,
      logout,
      t,
      formatNumber,
      formatDate,
      formatQuantity,
      formatCurrencyUnit,
      translateStatus,
      translateProduce,
      translateQuality,
      translateCategory,
      translateApiMessage,
    ]
  );

  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

export function useI18n(): I18nContextValue {
  const ctx = useContext(I18nContext);
  if (!ctx) {
    throw new Error("useI18n must be used inside an I18nProvider");
  }
  return ctx;
}

export function useTranslations(namespace?: string) {
  const { t } = useI18n();
  return useCallback(
    (key: string, vars?: TranslationVars) =>
      t(namespace ? `${namespace}.${key}` : key, vars),
    [t, namespace]
  );
}
