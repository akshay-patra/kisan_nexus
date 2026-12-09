package com.kisannexus.authentication;

import com.kisannexus.authentication.dto.AuthUserResponse;
import com.kisannexus.authentication.dto.LoginRequest;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public User authenticate(LoginRequest request) {
        String rawIdentifier = request.getIdentifier() != null ? request.getIdentifier().trim() : "";
        if (rawIdentifier.isEmpty()) {
            throw new AuthenticationFailedException("Invalid credentials");
        }

        Optional<User> candidate;
        String method = request.getLoginMethod() != null ? request.getLoginMethod().trim().toLowerCase() : "";

        if ("email".equals(method) || (method.isEmpty() && rawIdentifier.contains("@"))) {
            candidate = userRepository.findByEmail(rawIdentifier.toLowerCase());
            if (candidate.isEmpty()) {
                candidate = userRepository.findByEmail(rawIdentifier);
            }
        } else {
            String normalizedMobile = rawIdentifier.replaceAll("\\s+", "");
            candidate = userRepository.findByMobileNumber(normalizedMobile);
        }

        User user = candidate.orElseThrow(() -> new AuthenticationFailedException("Invalid credentials"));

        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new AuthenticationFailedException("Account is inactive");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new AuthenticationFailedException("Invalid credentials");
        }

        return user;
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

    public User getAuthenticatedUser(Long userId) {
        if (userId == null) {
            throw new AuthenticationFailedException("Not authenticated");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AuthenticationFailedException("Not authenticated"));
        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new AuthenticationFailedException("Account is inactive");
        }
        return user;
    }

    public AuthUserResponse toAuthUserResponse(User user) {
        return new AuthUserResponse(
                user.getId(),
                user.getFullName(),
                user.getMobileNumber(),
                user.getEmail(),
                user.getLocation(),
                user.getRole(),
                LanguageSupport.normalizeOrDefault(user.getPreferredLanguage()),
                Boolean.TRUE.equals(user.getLanguagePreferenceExplicit())
        );
    }
}
