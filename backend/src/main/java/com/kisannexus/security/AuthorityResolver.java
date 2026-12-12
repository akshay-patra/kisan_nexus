package com.kisannexus.security;

import java.util.Set;

/**
 * Domain-agnostic SPI resolving trusted backend permission authorities for an active role string.
 * Implementations live outside com.kisannexus.security so security infrastructure stays extractable.
 */
public interface AuthorityResolver {

    Set<String> resolveAuthorities(String activeRole);
}
