package com.kisannexus.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Configuration properties for opaque refresh tokens, HttpOnly cookie attributes,
 * trusted CORS origins, and CSRF header enforcement.
 */
@Component
@ConfigurationProperties(prefix = "app.security.refresh")
public class RefreshProperties {

    private long rollingExpirationMs = 1_209_600_000L; // 14 days
    private long absoluteExpirationMs = 2_592_000_000L; // 30 days
    private String cookieName = "KISAN_REFRESH_TOKEN";
    private String cookiePath = "/api/auth";
    private boolean cookieSecure = true;
    private String cookieSameSite = "Lax";
    private List<String> allowedOrigins = List.of("http://localhost:3000");
    private boolean requireCustomCsrfHeader = true;
    private String csrfHeaderName = "X-Requested-With";

    public long getRollingExpirationMs() {
        return rollingExpirationMs;
    }

    public void setRollingExpirationMs(long rollingExpirationMs) {
        this.rollingExpirationMs = rollingExpirationMs;
    }

    public long getAbsoluteExpirationMs() {
        return absoluteExpirationMs;
    }

    public void setAbsoluteExpirationMs(long absoluteExpirationMs) {
        this.absoluteExpirationMs = absoluteExpirationMs;
    }

    public String getCookieName() {
        return cookieName;
    }

    public void setCookieName(String cookieName) {
        this.cookieName = cookieName;
    }

    public String getCookiePath() {
        return cookiePath;
    }

    public void setCookiePath(String cookiePath) {
        this.cookiePath = cookiePath;
    }

    public boolean isCookieSecure() {
        return cookieSecure;
    }

    public void setCookieSecure(boolean cookieSecure) {
        this.cookieSecure = cookieSecure;
    }

    public String getCookieSameSite() {
        return cookieSameSite;
    }

    public void setCookieSameSite(String cookieSameSite) {
        this.cookieSameSite = cookieSameSite;
    }

    public List<String> getAllowedOrigins() {
        return allowedOrigins;
    }

    public void setAllowedOrigins(List<String> allowedOrigins) {
        this.allowedOrigins = allowedOrigins;
    }

    public boolean isRequireCustomCsrfHeader() {
        return requireCustomCsrfHeader;
    }

    public void setRequireCustomCsrfHeader(boolean requireCustomCsrfHeader) {
        this.requireCustomCsrfHeader = requireCustomCsrfHeader;
    }

    public String getCsrfHeaderName() {
        return csrfHeaderName;
    }

    public void setCsrfHeaderName(String csrfHeaderName) {
        this.csrfHeaderName = csrfHeaderName;
    }
}
