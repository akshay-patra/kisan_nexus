package com.kisannexus.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * Builds and clears HttpOnly refresh-token cookies and extracts cookie values cleanly.
 * Never logs raw cookie/token values.
 */
@Service
public class RefreshCookieService {

    private static final int MAX_TOKEN_LENGTH = 256;

    private final RefreshProperties properties;

    public RefreshCookieService(RefreshProperties properties) {
        this.properties = properties;
    }

    public ResponseCookie createRefreshCookie(String rawToken, long maxAgeSeconds) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new IllegalArgumentException("Refresh token must not be blank when creating cookie");
        }
        return ResponseCookie.from(properties.getCookieName(), rawToken)
                .httpOnly(true)
                .secure(properties.isCookieSecure())
                .sameSite(properties.getCookieSameSite())
                .path(properties.getCookiePath())
                .maxAge(Duration.ofSeconds(Math.max(0L, maxAgeSeconds)))
                .build();
    }

    public ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(properties.getCookieName(), "")
                .httpOnly(true)
                .secure(properties.isCookieSecure())
                .sameSite(properties.getCookieSameSite())
                .path(properties.getCookiePath())
                .maxAge(Duration.ZERO)
                .build();
    }

    public Optional<String> extractRefreshToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null || cookies.length == 0) {
            return Optional.empty();
        }
        String targetName = properties.getCookieName();
        for (Cookie cookie : cookies) {
            if (targetName.equals(cookie.getName())) {
                String value = cookie.getValue();
                if (value == null) {
                    return Optional.empty();
                }
                String trimmed = value.trim();
                if (trimmed.isEmpty() || trimmed.length() > MAX_TOKEN_LENGTH) {
                    return Optional.empty();
                }
                return Optional.of(trimmed);
            }
        }
        return Optional.empty();
    }
}
