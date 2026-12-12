package com.kisannexus.users;

import com.kisannexus.authentication.AuthenticationFailedException;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.users.dto.UserLanguageRequest;
import com.kisannexus.users.dto.UserLanguageResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
public class UserLanguageController {

    private final UserRepository userRepository;

    public UserLanguageController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping("/language")
    public ResponseEntity<UserLanguageResponse> getPreferredLanguage(Authentication authentication) {
        User user = requireAuthenticatedUser(authentication);
        String current = LanguageSupport.normalizeOrDefault(user.getPreferredLanguage());
        return ResponseEntity.ok(new UserLanguageResponse(current, false));
    }

    @PutMapping("/language")
    @Transactional
    public ResponseEntity<UserLanguageResponse> updatePreferredLanguage(
            Authentication authentication,
            @Valid @RequestBody UserLanguageRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse
    ) {
        User user = requireAuthenticatedUser(authentication);
        String nextLanguage = LanguageSupport.normalizeOrNull(request.getPreferredLanguage());
        if (nextLanguage == null) {
            throw new IllegalArgumentException("Invalid language preference. Supported values: en, hi, mr");
        }

        String currentLanguage = LanguageSupport.normalizeOrDefault(user.getPreferredLanguage());
        boolean alreadyExplicit = Boolean.TRUE.equals(user.getLanguagePreferenceExplicit());

        boolean changed = !nextLanguage.equals(currentLanguage) || !alreadyExplicit;
        if (changed) {
            user.setPreferredLanguage(nextLanguage);
            user.setLanguagePreferenceExplicit(true);
            userRepository.save(user);
        }

        boolean secure = LanguageSupport.isHttpsRequest(httpRequest);
        httpResponse.addHeader(
                HttpHeaders.SET_COOKIE,
                LanguageSupport.buildLocaleCookie(nextLanguage, secure).toString()
        );

        return ResponseEntity.ok(new UserLanguageResponse(nextLanguage, changed));
    }

    private User requireAuthenticatedUser(Authentication authentication) {
        Long userId = null;
        Object principal = authentication != null ? authentication.getPrincipal() : null;
        if (principal instanceof AuthenticatedPrincipal ap) {
            userId = ap.userId();
        } else if (principal instanceof Long id) {
            userId = id;
        }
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
}
