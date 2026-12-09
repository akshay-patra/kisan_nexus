package com.kisannexus.common.i18n;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.util.Set;

public final class LanguageSupport {

    public static final String DEFAULT_LANGUAGE = "en";
    public static final Set<String> SUPPORTED_LANGUAGES = Set.of("en", "hi", "mr");
    public static final String LOCALE_COOKIE_NAME = "NEXT_LOCALE";
    public static final String LEGACY_LOCALE_COOKIE_NAME = "kisan_nexus_locale";
    public static final String SESSION_COOKIE_NAME = "KN_SESSION";
    public static final Duration LOCALE_COOKIE_MAX_AGE = Duration.ofDays(365);
    public static final Duration SESSION_COOKIE_MAX_AGE = Duration.ofDays(7);

    private LanguageSupport() {
    }

    public static boolean isSupported(String value) {
        return value != null && SUPPORTED_LANGUAGES.contains(value.trim());
    }

    public static String normalizeOrNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return SUPPORTED_LANGUAGES.contains(trimmed) ? trimmed : null;
    }

    public static String normalizeOrDefault(String value) {
        String normalized = normalizeOrNull(value);
        return normalized != null ? normalized : DEFAULT_LANGUAGE;
    }

    public static boolean isHttpsRequest(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        if (request.isSecure()) {
            return true;
        }
        String forwardedProto = request.getHeader("X-Forwarded-Proto");
        return forwardedProto != null && "https".equalsIgnoreCase(forwardedProto.trim());
    }

    public static String extractCookieValue(HttpServletRequest request, String name) {
        if (request == null || request.getCookies() == null || name == null) {
            return null;
        }
        for (Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    public static String extractValidLocaleCookie(HttpServletRequest request) {
        String primary = normalizeOrNull(extractCookieValue(request, LOCALE_COOKIE_NAME));
        if (primary != null) {
            return primary;
        }
        return normalizeOrNull(extractCookieValue(request, LEGACY_LOCALE_COOKIE_NAME));
    }

    public static ResponseCookie buildLocaleCookie(String locale, boolean secure) {
        String safeLocale = normalizeOrDefault(locale);
        return ResponseCookie.from(LOCALE_COOKIE_NAME, safeLocale)
                .path("/")
                .maxAge(LOCALE_COOKIE_MAX_AGE)
                .sameSite("Lax")
                .secure(secure)
                .httpOnly(false)
                .build();
    }

    public static ResponseCookie buildSessionCookie(String token, boolean secure) {
        return ResponseCookie.from(SESSION_COOKIE_NAME, token)
                .path("/")
                .maxAge(SESSION_COOKIE_MAX_AGE)
                .sameSite("Lax")
                .secure(secure)
                .httpOnly(true)
                .build();
    }

    public static ResponseCookie clearSessionCookie(boolean secure) {
        return ResponseCookie.from(SESSION_COOKIE_NAME, "")
                .path("/")
                .maxAge(0)
                .sameSite("Lax")
                .secure(secure)
                .httpOnly(true)
                .build();
    }
}
