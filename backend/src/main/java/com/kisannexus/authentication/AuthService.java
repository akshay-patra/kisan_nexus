package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AuthMeResponse;
import com.kisannexus.authentication.dto.LoginRequest;
import com.kisannexus.authentication.dto.LoginResponse;
import com.kisannexus.authentication.dto.RefreshResponse;
import com.kisannexus.authentication.dto.SelectRoleRequest;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.security.AccountRecoveryProperties;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.security.AuthorityResolver;
import com.kisannexus.security.JwtService;
import com.kisannexus.security.JwtTokenType;
import com.kisannexus.security.RateLimitService;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Authenticates identities by email or mobile + password via Spring Security AuthenticationManager,
 * issues short-lived ACCESS or PRE_AUTH JWTs, and synchronizes persistent language preferences.
 */
@Service
public class AuthService {

    private static final String TOKEN_TYPE_BEARER = "Bearer";

    private final UserRepository userRepository;
    private final RoleAccountRepository roleAccountRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final AuthorityResolver authorityResolver;
    private final RateLimitService rateLimitService;
    private final AccountRecoveryProperties recoveryProperties;

    public record SessionLoginResult(
            LoginResponse response,
            RefreshTokenService.IssuedRefreshToken refreshToken
    ) {
    }

    public record SessionRefreshResult(
            RefreshResponse response,
            RefreshTokenService.IssuedRefreshToken refreshToken
    ) {
    }

    public AuthService(
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository,
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            AuthorityResolver authorityResolver,
            RateLimitService rateLimitService,
            AccountRecoveryProperties recoveryProperties
    ) {
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.authorityResolver = authorityResolver;
        this.rateLimitService = rateLimitService;
        this.recoveryProperties = recoveryProperties;
    }

    /**
     * Resolves the post-login language according to Phase 3 policy:
     * 1. Explicit saved account preference (never overwritten by default English).
     * 2. Otherwise valid browser locale cookie, persisted into the user profile.
     * 3. Otherwise default English ("en").
     */
    @Transactional
    public String resolveAndSynchronizeLanguageOnLogin(User user, String browserLocaleCookie) {
        String accountLang = LanguageSupport.normalizeOrDefault(user.getPreferredLanguage());
        boolean hasExplicitAccountPreference =
                Boolean.TRUE.equals(user.getLanguagePreferenceExplicit())
                        || !LanguageSupport.DEFAULT_LANGUAGE.equals(accountLang);

        if (hasExplicitAccountPreference) {
            if (!Boolean.TRUE.equals(user.getLanguagePreferenceExplicit())) {
                user.setLanguagePreferenceExplicit(true);
                user.setPreferredLanguage(accountLang);
                userRepository.save(user);
            }
            return accountLang;
        }

        String validCookie = LanguageSupport.normalizeOrNull(browserLocaleCookie);
        if (validCookie != null) {
            user.setPreferredLanguage(validCookie);
            user.setLanguagePreferenceExplicit(true);
            userRepository.save(user);
            return validCookie;
        }

        return LanguageSupport.DEFAULT_LANGUAGE;
    }

    @Transactional
    public String resolveAndSynchronizeLanguageOnLoginByUserId(Long userId, String browserLocaleCookie) {
        if (userId == null) {
            return LanguageSupport.DEFAULT_LANGUAGE;
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return LanguageSupport.DEFAULT_LANGUAGE;
        }
        return resolveAndSynchronizeLanguageOnLogin(user, browserLocaleCookie);
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        return executeLogin(request, false, null).response();
    }

    @Transactional
    public SessionLoginResult loginWithSession(LoginRequest request) {
        return executeLogin(request, true, null);
    }

    @Transactional
    public SessionLoginResult loginWithSession(LoginRequest request, String clientIp) {
        return executeLogin(request, true, clientIp);
    }

    private SessionLoginResult executeLogin(LoginRequest request, boolean issueRefreshToken, String clientIp) {
        String identifierKey = normalizeLoginIdentifierKey(request.getIdentifier());
        rateLimitService.assertNotBlocked("LOGIN_ID", identifierKey);
        if (clientIp != null && !clientIp.isBlank()) {
            rateLimitService.assertNotBlocked("LOGIN_IP", clientIp);
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getIdentifier(), request.getPassword())
            );
        } catch (AuthenticationException ex) {
            rateLimitService.recordFailure(
                    "LOGIN_ID",
                    identifierKey,
                    recoveryProperties.getLoginMaxFailuresPerIdentifier(),
                    recoveryProperties.getLoginFailureWindowSeconds()
            );
            if (clientIp != null && !clientIp.isBlank()) {
                rateLimitService.recordFailure(
                        "LOGIN_IP",
                        clientIp,
                        recoveryProperties.getLoginMaxFailuresPerIp(),
                        recoveryProperties.getLoginFailureWindowSeconds()
                );
            }
            throw ex;
        }
        rateLimitService.resetBucket("LOGIN_ID", identifierKey);

        KisanUserDetails userDetails = (KisanUserDetails) authentication.getPrincipal();
        User user = userRepository.findById(userDetails.getUserId())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));

        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new DisabledException("User identity is not active");
        }

        List<RoleAccount> activeRoleAccounts = roleAccountRepository
                .findByUserIdAndRoleStatus(user.getId(), RoleStatus.ACTIVE);
        List<LoginResponse.RoleAccountSummary> activeRoles = activeRoleAccounts.stream()
                .map(this::toSummary)
                .toList();

        if (activeRoles.isEmpty()) {
            return new SessionLoginResult(
                    new LoginResponse(
                            user.getId(),
                            user.getFullName(),
                            user.getMobileNumber(),
                            user.getEmail(),
                            null,
                            null,
                            null,
                            null,
                            false,
                            true,
                            null,
                            List.of(),
                            "No active role accounts found; create or reactivate a role"
                    ),
                    null
            );
        }

        if (activeRoles.size() == 1) {
            RoleAccount singleRole = activeRoleAccounts.get(0);
            String accessToken = issueRoleAccessToken(user, singleRole);
            RefreshTokenService.IssuedRefreshToken issuedRefresh = issueRefreshToken
                    ? refreshTokenService.issueSessionToken(user, singleRole)
                    : null;
            return new SessionLoginResult(
                    new LoginResponse(
                            user.getId(),
                            user.getFullName(),
                            user.getMobileNumber(),
                            user.getEmail(),
                            accessToken,
                            null,
                            TOKEN_TYPE_BEARER,
                            jwtService.getAccessExpirationSeconds(),
                            false,
                            false,
                            activeRoles.get(0),
                            activeRoles,
                            "Login successful"
                    ),
                    issuedRefresh
            );
        }

        String preAuthToken = jwtService.generatePreAuthToken(user.getId());
        return new SessionLoginResult(
                new LoginResponse(
                        user.getId(),
                        user.getFullName(),
                        user.getMobileNumber(),
                        user.getEmail(),
                        null,
                        preAuthToken,
                        TOKEN_TYPE_BEARER,
                        jwtService.getPreAuthExpirationSeconds(),
                        true,
                        false,
                        null,
                        activeRoles,
                        "Select an active role to continue"
                ),
                null
        );
    }

    @Transactional
    public LoginResponse selectRole(AuthenticatedPrincipal principal, SelectRoleRequest request) {
        return executeSelectRole(principal, request, false).response();
    }

    @Transactional
    public SessionLoginResult selectRoleWithSession(AuthenticatedPrincipal principal, SelectRoleRequest request) {
        return executeSelectRole(principal, request, true);
    }

    private SessionLoginResult executeSelectRole(
            AuthenticatedPrincipal principal,
            SelectRoleRequest request,
            boolean issueRefreshToken
    ) {
        if (principal == null || principal.tokenType() != JwtTokenType.PRE_AUTH || principal.userId() == null) {
            throw new AccessDeniedException("Valid PRE_AUTH token is required for role selection");
        }

        User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new AccessDeniedException("User identity not found"));
        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new DisabledException("User identity is not active");
        }

        RoleAccount roleAccount = roleAccountRepository.findById(request.getRoleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Selected role account is not accessible"));

        if (!roleAccount.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Selected role account does not belong to authenticated user");
        }
        if (roleAccount.getRoleStatus() != RoleStatus.ACTIVE) {
            throw new AccessDeniedException("Selected role account is not active");
        }

        List<LoginResponse.RoleAccountSummary> activeRoles = roleAccountRepository
                .findByUserIdAndRoleStatus(user.getId(), RoleStatus.ACTIVE)
                .stream()
                .map(this::toSummary)
                .toList();

        String accessToken = issueRoleAccessToken(user, roleAccount);
        RefreshTokenService.IssuedRefreshToken issuedRefresh = issueRefreshToken
                ? refreshTokenService.issueSessionToken(user, roleAccount)
                : null;
        return new SessionLoginResult(
                new LoginResponse(
                        user.getId(),
                        user.getFullName(),
                        user.getMobileNumber(),
                        user.getEmail(),
                        accessToken,
                        null,
                        TOKEN_TYPE_BEARER,
                        jwtService.getAccessExpirationSeconds(),
                        false,
                        false,
                        toSummary(roleAccount),
                        activeRoles,
                        "Role selected successfully"
                ),
                issuedRefresh
        );
    }

    @Transactional
    public SessionRefreshResult refreshSession(String rawRefreshToken) {
        RefreshTokenService.RotationResult rotation = refreshTokenService.rotateToken(rawRefreshToken);
        String newAccessToken = issueRoleAccessToken(rotation.user(), rotation.roleAccount());
        RefreshResponse response = new RefreshResponse(
                newAccessToken,
                TOKEN_TYPE_BEARER,
                jwtService.getAccessExpirationSeconds(),
                toSummary(rotation.roleAccount()),
                "Session refreshed successfully"
        );
        return new SessionRefreshResult(response, rotation.issuedToken());
    }

    @Transactional(readOnly = true)
    public AuthMeResponse getCurrentUser(AuthenticatedPrincipal principal) {
        if (principal == null
                || principal.tokenType() != JwtTokenType.ACCESS
                || principal.userId() == null
                || principal.roleAccountId() == null) {
            throw new AccessDeniedException("Valid ACCESS token is required");
        }

        User user = userRepository.findById(principal.userId())
                .orElseThrow(() -> new AccessDeniedException("User identity not found"));
        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new DisabledException("User identity is not active");
        }

        RoleAccount activeRoleAccount = roleAccountRepository.findById(principal.roleAccountId())
                .orElseThrow(() -> new AccessDeniedException("Role account not found"));
        if (!activeRoleAccount.getUser().getId().equals(user.getId())
                || activeRoleAccount.getRoleStatus() != RoleStatus.ACTIVE) {
            throw new AccessDeniedException("Active role account is no longer eligible");
        }

        List<LoginResponse.RoleAccountSummary> availableRoles = roleAccountRepository
                .findByUserIdAndRoleStatus(user.getId(), RoleStatus.ACTIVE)
                .stream()
                .map(this::toSummary)
                .toList();

        return new AuthMeResponse(
                user.getId(),
                user.getFullName(),
                user.getMobileNumber(),
                user.getEmail(),
                Boolean.TRUE.equals(user.getEmailVerified()),
                Boolean.TRUE.equals(user.getMobileVerified()),
                user.getIdentityStatus(),
                toSummary(activeRoleAccount),
                availableRoles,
                principal.authorities()
        );
    }

    private String normalizeLoginIdentifierKey(String rawIdentifier) {
        if (rawIdentifier == null || rawIdentifier.isBlank()) {
            return "unknown";
        }
        String trimmed = rawIdentifier.trim();
        if (trimmed.contains("@")) {
            String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(trimmed);
            return normalizedEmail != null ? normalizedEmail : trimmed.toLowerCase();
        }
        try {
            return MobileNumberNormalizer.normalizeToE164(trimmed);
        } catch (IllegalArgumentException ex) {
            return trimmed.toLowerCase();
        }
    }

    private String issueRoleAccessToken(User user, RoleAccount roleAccount) {
        String roleName = roleAccount.getRole().name();
        long tokenVersion = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        return jwtService.generateAccessToken(
                user.getId(),
                roleAccount.getId(),
                roleName,
                tokenVersion,
                authorityResolver.resolveAuthorities(roleName)
        );
    }

    private LoginResponse.RoleAccountSummary toSummary(RoleAccount ra) {
        String effectiveEmail = ra.getEmail() != null ? ra.getEmail() : ra.getUser().getEmail();
        boolean effectiveEmailVerified = Boolean.TRUE.equals(ra.getUser().getEmailVerified())
                || Boolean.TRUE.equals(ra.getEmailVerified());
        return new LoginResponse.RoleAccountSummary(
                ra.getId(),
                ra.getRole(),
                effectiveEmail,
                effectiveEmailVerified,
                Boolean.TRUE.equals(ra.getProfileCompleted())
        );
    }
}
