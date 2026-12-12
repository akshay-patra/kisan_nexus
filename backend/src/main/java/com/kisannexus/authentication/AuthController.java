package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AuthMeResponse;
import com.kisannexus.authentication.dto.LoginRequest;
import com.kisannexus.authentication.dto.LoginResponse;
import com.kisannexus.authentication.dto.LogoutResponse;
import com.kisannexus.authentication.dto.RefreshResponse;
import com.kisannexus.authentication.dto.SelectRoleRequest;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.security.ClientIpResolver;
import com.kisannexus.security.RefreshCookieService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final RefreshCookieService refreshCookieService;
    private final ClientIpResolver clientIpResolver;

    public AuthController(
            AuthService authService,
            RefreshTokenService refreshTokenService,
            RefreshCookieService refreshCookieService,
            ClientIpResolver clientIpResolver
    ) {
        this.authService = authService;
        this.refreshTokenService = refreshTokenService;
        this.refreshCookieService = refreshCookieService;
        this.clientIpResolver = clientIpResolver;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        AuthService.SessionLoginResult result = authService.loginWithSession(
                request,
                clientIpResolver.resolveClientIp(httpRequest)
        );
        if (result.refreshToken() != null) {
            ResponseCookie cookie = refreshCookieService.createRefreshCookie(
                    result.refreshToken().rawToken(),
                    result.refreshToken().maxAgeSeconds()
            );
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

            String browserLocaleCookie = LanguageSupport.extractValidLocaleCookie(httpRequest);
            if (browserLocaleCookie == null) {
                browserLocaleCookie = LanguageSupport.normalizeOrNull(request.getBrowserLanguage());
            }
            String resolvedLanguage = authService.resolveAndSynchronizeLanguageOnLoginByUserId(
                    result.response().getUserId(),
                    browserLocaleCookie
            );
            boolean secure = LanguageSupport.isHttpsRequest(httpRequest);
            httpResponse.addHeader(
                    HttpHeaders.SET_COOKIE,
                    LanguageSupport.buildLocaleCookie(resolvedLanguage, secure).toString()
            );
        }

        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/role/select")
    public ResponseEntity<LoginResponse> selectRole(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            @Valid @RequestBody SelectRoleRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        AuthService.SessionLoginResult result = authService.selectRoleWithSession(principal, request);
        if (result.refreshToken() != null) {
            ResponseCookie cookie = refreshCookieService.createRefreshCookie(
                    result.refreshToken().rawToken(),
                    result.refreshToken().maxAgeSeconds()
            );
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

            String browserLocaleCookie = LanguageSupport.extractValidLocaleCookie(httpRequest);
            String resolvedLanguage = authService.resolveAndSynchronizeLanguageOnLoginByUserId(
                    result.response().getUserId(),
                    browserLocaleCookie
            );
            boolean secure = LanguageSupport.isHttpsRequest(httpRequest);
            httpResponse.addHeader(
                    HttpHeaders.SET_COOKIE,
                    LanguageSupport.buildLocaleCookie(resolvedLanguage, secure).toString()
            );
        }
        return ResponseEntity.ok(result.response());
    }

    @PostMapping("/refresh")
    public ResponseEntity<RefreshResponse> refresh(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String rawRefreshToken = refreshCookieService.extractRefreshToken(httpRequest).orElse(null);
        if (rawRefreshToken == null) {
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookieService.clearRefreshCookie().toString());
            throw new RefreshTokenException("Refresh token missing");
        }

        try {
            AuthService.SessionRefreshResult result = authService.refreshSession(rawRefreshToken);
            ResponseCookie rotatedCookie = refreshCookieService.createRefreshCookie(
                    result.refreshToken().rawToken(),
                    result.refreshToken().maxAgeSeconds()
            );
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, rotatedCookie.toString());
            return ResponseEntity.ok(result.response());
        } catch (RefreshTokenException | DisabledException | AccessDeniedException ex) {
            httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookieService.clearRefreshCookie().toString());
            throw ex;
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<LogoutResponse> logout(
            @AuthenticationPrincipal AuthenticatedPrincipal principal,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        String rawRefreshToken = refreshCookieService.extractRefreshToken(httpRequest).orElse(null);
        refreshTokenService.logoutByRawToken(rawRefreshToken, principal);
        // Preserve NEXT_LOCALE cookie on logout; only clear the auth refresh cookie.
        httpResponse.addHeader(HttpHeaders.SET_COOKIE, refreshCookieService.clearRefreshCookie().toString());
        return ResponseEntity.ok(new LogoutResponse("Logged out successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthMeResponse> me(
            @AuthenticationPrincipal AuthenticatedPrincipal principal
    ) {
        return ResponseEntity.ok(authService.getCurrentUser(principal));
    }
}
