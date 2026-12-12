package com.kisannexus.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Enforces Origin/Referer allowlisting and custom CSRF header presence on
 * cookie-authenticated state-changing endpoints (/api/auth/refresh and /api/auth/logout).
 */
@Component
public class CookieCsrfOriginFilter extends OncePerRequestFilter {

    private static final Set<String> PROTECTED_PATHS = Set.of(
            "/api/auth/refresh",
            "/api/auth/logout"
    );

    private final RefreshProperties refreshProperties;
    private final RestAccessDeniedHandler accessDeniedHandler;

    public CookieCsrfOriginFilter(
            RefreshProperties refreshProperties,
            RestAccessDeniedHandler accessDeniedHandler
    ) {
        this.refreshProperties = refreshProperties;
        this.accessDeniedHandler = accessDeniedHandler;
        
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        return !PROTECTED_PATHS.contains(resolveRequestPath(request));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String requestOrigin = resolveEffectiveOrigin(request);
        if (requestOrigin == null || !isTrustedOrigin(requestOrigin)) {
            accessDeniedHandler.handle(
                    request,
                    response,
                    new AccessDeniedException("Untrusted or missing request origin")
            );
            return;
        }

        if (refreshProperties.isRequireCustomCsrfHeader()) {
            String csrfHeader = request.getHeader(refreshProperties.getCsrfHeaderName());
            if (csrfHeader == null || csrfHeader.isBlank()) {
                accessDeniedHandler.handle(
                        request,
                        response,
                        new AccessDeniedException("Missing required CSRF protection header")
                );
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private String resolveEffectiveOrigin(HttpServletRequest request) {
        String originHeader = request.getHeader("Origin");
        if (originHeader != null && !originHeader.isBlank()) {
            return normalizeOrigin(originHeader);
        }
        String refererHeader = request.getHeader("Referer");
        if (refererHeader != null && !refererHeader.isBlank()) {
            return normalizeOrigin(refererHeader);
        }
        return null;
    }

    private boolean isTrustedOrigin(String normalizedRequestOrigin) {
        List<String> allowed = refreshProperties.getAllowedOrigins();
        if (allowed == null || allowed.isEmpty()) {
            return false;
        }
        for (String candidate : allowed) {
            String normalizedCandidate = normalizeOrigin(candidate);
            if (normalizedCandidate != null && normalizedCandidate.equals(normalizedRequestOrigin)) {
                return true;
            }
        }
        return false;
    }

    private String normalizeOrigin(String raw) {
        if (raw == null || raw.isBlank() || "*".equals(raw.trim())) {
            return null;
        }
        try {
            URI uri = URI.create(raw.trim());
            if (uri.getScheme() == null || uri.getHost() == null) {
                return null;
            }
            String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
            String host = uri.getHost().toLowerCase(Locale.ROOT);
            int port = uri.getPort();
            return port == -1 ? scheme + "://" + host : scheme + "://" + host + ":" + port;
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String resolveRequestPath(HttpServletRequest request) {
        String servletPath = request.getServletPath();
        if (servletPath != null && !servletPath.isEmpty()) {
            return servletPath;
        }
        return request.getRequestURI();
    }
}
