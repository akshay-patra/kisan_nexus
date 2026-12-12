package com.kisannexus.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Stateless HMAC-SHA256 JWT generation and validation service.
 * Generic security component with zero dependency on business-domain entities.
 */
@Service
public class JwtService {

    private static final int MIN_SECRET_BYTES = 32;
    private static final String CLAIM_USER_ID = "userId";
    private static final String CLAIM_ROLE_ACCOUNT_ID = "roleAccountId";
    private static final String CLAIM_ACTIVE_ROLE = "activeRole";
    private static final String CLAIM_TOKEN_TYPE = "tokenType";
    private static final String CLAIM_AUTHORITIES = "authorities";
    private static final String CLAIM_TOKEN_VERSION = "tokenVersion";

    private final JwtProperties properties;
    private final SecretKey signingKey;
    private final JwtParser jwtParser;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        String rawSecret = properties.getSecret();
        if (rawSecret == null || rawSecret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET (app.security.jwt.secret) must be configured");
        }
        byte[] keyBytes = rawSecret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET must be at least 32 bytes for HS256 (found " + keyBytes.length + " bytes)"
            );
        }
        this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        this.jwtParser = Jwts.parser()
                .verifyWith(this.signingKey)
                .requireIssuer(properties.getIssuer())
                .build();
    }

    public String generateAccessToken(
            Long userId,
            Long roleAccountId,
            String activeRole,
            Collection<String> authorities
    ) {
        return generateAccessToken(userId, roleAccountId, activeRole, 0L, authorities);
    }

    public String generateAccessToken(
            Long userId,
            Long roleAccountId,
            String activeRole,
            Long tokenVersion,
            Collection<String> authorities
    ) {
        if (userId == null || roleAccountId == null || activeRole == null || activeRole.isBlank()) {
            throw new IllegalArgumentException("userId, roleAccountId, and activeRole are required for ACCESS token");
        }
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(properties.getAccessExpirationMs());
        List<String> authorityList = authorities == null ? List.of() : List.copyOf(authorities);
        long safeTokenVersion = tokenVersion != null ? tokenVersion : 0L;

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.getIssuer())
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_ROLE_ACCOUNT_ID, roleAccountId)
                .claim(CLAIM_ACTIVE_ROLE, activeRole)
                .claim(CLAIM_TOKEN_TYPE, JwtTokenType.ACCESS.name())
                .claim(CLAIM_TOKEN_VERSION, safeTokenVersion)
                .claim(CLAIM_AUTHORITIES, authorityList)
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public String generatePreAuthToken(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required for PRE_AUTH token");
        }
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(properties.getPreAuthExpirationMs());

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .issuer(properties.getIssuer())
                .subject(String.valueOf(userId))
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_TOKEN_TYPE, JwtTokenType.PRE_AUTH.name())
                .claim(CLAIM_AUTHORITIES, List.of(JwtTokenType.PRE_AUTH.name()))
                .signWith(signingKey, Jwts.SIG.HS256)
                .compact();
    }

    public AuthenticatedPrincipal parseAndValidate(String token) {
        if (token == null || token.isBlank()) {
            throw new JwtAuthenticationException("Missing JWT token");
        }
        try {
            Claims claims = jwtParser.parseSignedClaims(token).getPayload();

            String tokenTypeRaw = claims.get(CLAIM_TOKEN_TYPE, String.class);
            if (tokenTypeRaw == null || tokenTypeRaw.isBlank()) {
                throw new JwtAuthenticationException("Missing tokenType claim");
            }
            JwtTokenType tokenType;
            try {
                tokenType = JwtTokenType.valueOf(tokenTypeRaw);
            } catch (IllegalArgumentException ex) {
                throw new JwtAuthenticationException("Unsupported tokenType claim", ex);
            }

            Number userIdNum = claims.get(CLAIM_USER_ID, Number.class);
            if (userIdNum == null || claims.getSubject() == null) {
                throw new JwtAuthenticationException("Missing user identity claims");
            }
            Long userId = userIdNum.longValue();
            if (!String.valueOf(userId).equals(claims.getSubject())) {
                throw new JwtAuthenticationException("Mismatched subject and userId claims");
            }

            Number roleAccountIdNum = claims.get(CLAIM_ROLE_ACCOUNT_ID, Number.class);
            Long roleAccountId = roleAccountIdNum == null ? null : roleAccountIdNum.longValue();
            String activeRole = claims.get(CLAIM_ACTIVE_ROLE, String.class);

            if (tokenType == JwtTokenType.ACCESS) {
                if (roleAccountId == null || activeRole == null || activeRole.isBlank()) {
                    throw new JwtAuthenticationException("ACCESS token missing roleAccountId or activeRole");
                }
            } else if (tokenType == JwtTokenType.PRE_AUTH) {
                if (roleAccountId != null) {
                    throw new JwtAuthenticationException("PRE_AUTH token must not carry roleAccountId");
                }
            }

            Number tokenVerNum = claims.get(CLAIM_TOKEN_VERSION, Number.class);
            Long tokenVersion = tokenVerNum == null ? null : tokenVerNum.longValue();

            Set<String> authorities = extractAuthorities(claims.get(CLAIM_AUTHORITIES));
            return new AuthenticatedPrincipal(userId, roleAccountId, activeRole, tokenType, authorities, tokenVersion);
        } catch (JwtAuthenticationException ex) {
            throw ex;
        } catch (JwtException | IllegalArgumentException ex) {
            throw new JwtAuthenticationException("Invalid or expired JWT token", ex);
        }
    }

    public long getAccessExpirationSeconds() {
        return properties.getAccessExpirationMs() / 1000L;
    }

    public long getPreAuthExpirationSeconds() {
        return properties.getPreAuthExpirationMs() / 1000L;
    }

    private Set<String> extractAuthorities(Object raw) {
        if (!(raw instanceof Collection<?> items)) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (Object item : items) {
            if (item != null) {
                String val = item.toString().trim();
                if (!val.isEmpty()) {
                    result.add(val);
                }
            }
        }
        return result;
    }
}
