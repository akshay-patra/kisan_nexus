package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AuthUserResponse;
import com.kisannexus.authentication.dto.LoginRequest;
import com.kisannexus.authentication.dto.LoginResponse;
import com.kisannexus.authentication.dto.SelectRoleRequest;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.security.SessionTokenService;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final SessionTokenService sessionTokenService;

    public AuthController(AuthService authService, SessionTokenService sessionTokenService) {
        this.authService = authService;
        this.sessionTokenService = sessionTokenService;
    }

    @PostMapping("/login")
    public ResponseEntity<AuthUserResponse> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        AuthService.AuthenticatedUser authenticated = authService.authenticateWithRole(request);
        User user = authenticated.user();
        RoleAccount primaryRole = authenticated.primaryRole();
        UserRole effectiveRole = primaryRole != null ? primaryRole.getRole() : UserRole.FARMER;

        String browserLocaleCookie = LanguageSupport.extractValidLocaleCookie(httpRequest);
        if (browserLocaleCookie == null) {
            browserLocaleCookie = LanguageSupport.normalizeOrNull(request.getBrowserLanguage());
        }

        String resolvedLanguage = authService.resolveAndSynchronizeLanguageOnLogin(user, browserLocaleCookie);
        boolean secure = LanguageSupport.isHttpsRequest(httpRequest);

        String token = sessionTokenService.createToken(user.getId(), effectiveRole);
        httpResponse.addHeader(
                HttpHeaders.SET_COOKIE,
                LanguageSupport.buildSessionCookie(token, secure).toString()
        );
        httpResponse.addHeader(
                HttpHeaders.SET_COOKIE,
                LanguageSupport.buildLocaleCookie(resolvedLanguage, secure).toString()
        );

        return ResponseEntity.ok(authService.toAuthUserResponse(user, primaryRole));
    }

    @PostMapping("/select-role")
    public ResponseEntity<LoginResponse.RoleAccountSummary> selectRole(
            @Valid @RequestBody SelectRoleRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        LoginResponse.RoleAccountSummary summary = authService.verifyAndSelectRole(request);
        boolean secure = LanguageSupport.isHttpsRequest(httpRequest);
        String token = sessionTokenService.createToken(request.getUserId(), summary.role());
        httpResponse.addHeader(
                HttpHeaders.SET_COOKIE,
                LanguageSupport.buildSessionCookie(token, secure).toString()
        );
        return ResponseEntity.ok(summary);
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        boolean secure = LanguageSupport.isHttpsRequest(httpRequest);
        // Only clear authentication session cookie; preserve NEXT_LOCALE cookie and DB preferredLanguage.
        httpResponse.addHeader(
                HttpHeaders.SET_COOKIE,
                LanguageSupport.clearSessionCookie(secure).toString()
        );
        return ResponseEntity.ok(Map.of("success", true, "message", "Logged out successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<AuthUserResponse> currentUser(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long userId)) {
            throw new AuthenticationFailedException("Not authenticated");
        }
        User user = authService.getAuthenticatedUser(userId);
        return ResponseEntity.ok(authService.toAuthUserResponse(user));
    }
}
