package com.kisannexus.security;

import java.security.Principal;
import java.util.Collections;
import java.util.Set;

/**
 * Domain-agnostic authenticated principal populated from a verified JWT.
 */

public record AuthenticatedPrincipal(
        Long userId,
        Long roleAccountId,
        String activeRole,
        JwtTokenType tokenType,
        Set<String> authorities,
        Long tokenVersion
) implements Principal {

    public AuthenticatedPrincipal {
        authorities = authorities == null ? Set.of() : Collections.unmodifiableSet(authorities);
    }

    public AuthenticatedPrincipal(
            Long userId,
            Long roleAccountId,
            String activeRole,
            JwtTokenType tokenType,
            Set<String> authorities
    ) {
        this(userId, roleAccountId, activeRole, tokenType, authorities, null);
    }

    @Override
    public String getName() {
        return String.valueOf(userId);
    }
}
