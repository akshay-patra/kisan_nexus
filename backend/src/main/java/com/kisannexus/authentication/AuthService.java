package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AuthUserResponse;
import com.kisannexus.authentication.dto.LoginRequest;
import com.kisannexus.authentication.dto.LoginResponse;
import com.kisannexus.authentication.dto.SelectRoleRequest;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Authenticates identities, resolves active RoleAccounts, and synchronizes persistent language preferences.
 */
@Service
public class AuthService {

    public record AuthenticatedUser(User user, RoleAccount primaryRole) {
    }

    private final UserRepository userRepository;
    private final RoleAccountRepository roleAccountRepository;
    private final OtpRepository otpRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository,
            OtpRepository otpRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public AuthenticatedUser authenticateWithRole(LoginRequest request) {
        String rawIdentifier = request.getIdentifier() != null && !request.getIdentifier().isBlank()
                ? request.getIdentifier().trim()
                : (request.getMobileNumber() != null ? request.getMobileNumber().trim() : "");
        if (rawIdentifier.isEmpty() || request.getPassword() == null || request.getPassword().isBlank()) {
            throw new AuthenticationFailedException("Invalid credentials");
        }

        String method = request.getLoginMethod() != null ? request.getLoginMethod().trim().toLowerCase() : "";
        User user;
        RoleAccount matchedRole = null;

        if ("email".equals(method) || (method.isEmpty() && rawIdentifier.contains("@"))) {
            RoleAccount roleAccount = roleAccountRepository.findByEmailIgnoreCase(rawIdentifier)
                    .orElseThrow(() -> new AuthenticationFailedException("Invalid credentials"));
            if (roleAccount.getRoleStatus() != RoleStatus.ACTIVE) {
                throw new AuthenticationFailedException("Account is inactive");
            }
            matchedRole = roleAccount;
            user = roleAccount.getUser();
        } else {
            String compactMobile = rawIdentifier.replaceAll("\\s+", "");
            Optional<User> candidate = Optional.empty();
            try {
                String normalizedMobile = MobileNumberNormalizer.normalizeToE164(compactMobile);
                candidate = userRepository.findByMobileNumber(normalizedMobile);
            } catch (IllegalArgumentException ignored) {
                // Fall back to exact compact lookup for legacy records if present
            }
            if (candidate.isEmpty()) {
                candidate = userRepository.findByMobileNumber(compactMobile);
            }
            user = candidate.orElseThrow(() -> new AuthenticationFailedException("Invalid credentials"));
        }

        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new AuthenticationFailedException("Account is inactive");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new AuthenticationFailedException("Invalid credentials");
        }

        if (matchedRole == null) {
            matchedRole = resolvePrimaryRole(user.getId());
        }

        return new AuthenticatedUser(user, matchedRole);
    }

    @Transactional(readOnly = true)
    public User authenticate(LoginRequest request) {
        return authenticateWithRole(request).user();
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

    @Transactional(readOnly = true)
    public User getAuthenticatedUser(Long userId) {
        if (userId == null) {
            throw new AuthenticationFailedException("Not authenticated");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthenticationFailedException("Not authenticated"));
        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new AuthenticationFailedException("Account is inactive");
        }
        return user;
    }

    @Transactional(readOnly = true)
    public RoleAccount resolvePrimaryRole(Long userId) {
        List<RoleAccount> activeRoles = roleAccountRepository.findByUserIdAndRoleStatus(userId, RoleStatus.ACTIVE);
        if (!activeRoles.isEmpty()) {
            return activeRoles.get(0);
        }
        List<RoleAccount> allRoles = roleAccountRepository.findByUserId(userId);
        return allRoles.isEmpty() ? null : allRoles.get(0);
    }

    public AuthUserResponse toAuthUserResponse(User user) {
        return toAuthUserResponse(user, resolvePrimaryRole(user.getId()));
    }

    public AuthUserResponse toAuthUserResponse(User user, RoleAccount primaryRole) {
        String email = primaryRole != null ? primaryRole.getEmail() : null;
        UserRole role = primaryRole != null ? primaryRole.getRole() : null;
        return new AuthUserResponse(
                user.getId(),
                user.getFullName(),
                user.getMobileNumber(),
                email,
                null,
                role,
                LanguageSupport.normalizeOrDefault(user.getPreferredLanguage()),
                Boolean.TRUE.equals(user.getLanguagePreferenceExplicit())
        );
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        String rawMobile = request.getMobileNumber() != null && !request.getMobileNumber().isBlank()
                ? request.getMobileNumber()
                : request.getIdentifier();
        String normalizedMobile = MobileNumberNormalizer.normalizeToE164(rawMobile);
        User user = userRepository.findByMobileNumber(normalizedMobile)
                .orElseThrow(() -> new IllegalArgumentException("Invalid mobile number or credentials"));

        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new IllegalArgumentException("User identity is not active");
        }
        if (!Boolean.TRUE.equals(user.getMobileVerified())) {
            throw new IllegalArgumentException("Mobile number has not been verified");
        }

        boolean passwordValid = request.getPassword() != null
                && !request.getPassword().isBlank()
                && passwordEncoder.matches(request.getPassword(), user.getPasswordHash());
        boolean otpValid = otpRepository
                .findTopByDestinationAndPurposeAndUsedTrueAndVerifiedAtIsNotNullOrderByCreatedAtDesc(
                        normalizedMobile,
                        OtpPurpose.LOGIN
                )
                .isPresent();

        if (!passwordValid && !otpValid) {
            throw new IllegalArgumentException("Invalid credentials or unverified login OTP");
        }

        List<LoginResponse.RoleAccountSummary> activeRoles = roleAccountRepository
                .findByUserIdAndRoleStatus(user.getId(), RoleStatus.ACTIVE)
                .stream()
                .map(this::toSummary)
                .toList();

        if (activeRoles.isEmpty()) {
            return new LoginResponse(
                    user.getId(),
                    user.getFullName(),
                    user.getMobileNumber(),
                    false,
                    true,
                    null,
                    List.of(),
                    "No active role accounts found; create or reactivate a role"
            );
        }

        if (activeRoles.size() == 1) {
            return new LoginResponse(
                    user.getId(),
                    user.getFullName(),
                    user.getMobileNumber(),
                    false,
                    false,
                    activeRoles.get(0),
                    activeRoles,
                    "Login successful"
            );
        }

        return new LoginResponse(
                user.getId(),
                user.getFullName(),
                user.getMobileNumber(),
                true,
                false,
                null,
                activeRoles,
                "Select an active role to continue"
        );
    }

    @Transactional(readOnly = true)
    public LoginResponse.RoleAccountSummary verifyAndSelectRole(SelectRoleRequest request) {
        User user = userRepository.findById(request.getUserId())
                .orElseThrow(() -> new IllegalArgumentException("User identity not found"));
        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new IllegalArgumentException("User identity is not active");
        }

        RoleAccount roleAccount = roleAccountRepository.findByUserIdAndRole(user.getId(), request.getRole())
                .orElseThrow(() -> new IllegalArgumentException("Role account does not exist for this user"));
        if (roleAccount.getRoleStatus() != RoleStatus.ACTIVE) {
            throw new IllegalArgumentException("Selected role account is not active");
        }

        return toSummary(roleAccount);
    }

    private LoginResponse.RoleAccountSummary toSummary(RoleAccount ra) {
        return new LoginResponse.RoleAccountSummary(
                ra.getId(),
                ra.getRole(),
                ra.getEmail(),
                Boolean.TRUE.equals(ra.getEmailVerified()),
                Boolean.TRUE.equals(ra.getProfileCompleted())
        );
    }
}
