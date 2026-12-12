package com.kisannexus.authentication;

import org.springframework.security.core.AuthenticationException;

/**
 * Generic authentication failure raised during refresh-token validation or reuse detection.
 * Intentionally carries no token hashes, raw tokens, or internal family identifiers.
 */
public class RefreshTokenException extends AuthenticationException {

    public RefreshTokenException(String msg) {
        super(msg);
    }
}
