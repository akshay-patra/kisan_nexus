package com.kisannexus.authentication;

import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves Kisan Nexus User identities by normalized email address or E.164 mobile number
 * for Spring Security AuthenticationManager.
 */
@Service
public class KisanUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final RoleAccountRepository roleAccountRepository;

    public KisanUserDetailsService(
            UserRepository userRepository,
            RoleAccountRepository roleAccountRepository
    ) {
        this.userRepository = userRepository;
        this.roleAccountRepository = roleAccountRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String rawIdentifier) throws UsernameNotFoundException {
        if (rawIdentifier == null || rawIdentifier.isBlank()) {
            throw new UsernameNotFoundException("Invalid credentials");
        }

        String trimmed = rawIdentifier.trim();
        User user;
        if (trimmed.contains("@")) {
            String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(trimmed);
            if (normalizedEmail == null) {
                throw new UsernameNotFoundException("Invalid credentials");
            }
            user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                    .or(() -> roleAccountRepository.findByEmailIgnoreCase(normalizedEmail)
                            .map(roleAccount -> roleAccount.getUser()))
                    .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        } else {
            String normalizedMobile;
            try {
                normalizedMobile = MobileNumberNormalizer.normalizeToE164(trimmed);
            } catch (IllegalArgumentException ex) {
                throw new UsernameNotFoundException("Invalid credentials", ex);
            }
            user = userRepository.findByMobileNumber(normalizedMobile)
                    .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        }

        return new KisanUserDetails(
                user.getId(),
                user.getMobileNumber(),
                user.getPasswordHash(),
                user.getIdentityStatus()
        );
    }
}
