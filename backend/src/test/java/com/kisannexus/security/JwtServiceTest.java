package com.kisannexus.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private static final String TEST_SECRET = "kisan-nexus-unit-test-hmac-sha256-secret-key-min-32-bytes";

    private JwtProperties defaultProperties() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(TEST_SECRET);
        properties.setAccessExpirationMs(900_000L);
        properties.setPreAuthExpirationMs(300_000L);
        properties.setIssuer("kisan-nexus");
        return properties;
    }

    @Test
    void constructorRejectsMissingOrShortSecret() {
        JwtProperties emptyProps = new JwtProperties();
        assertThrows(IllegalStateException.class, () -> new JwtService(emptyProps));

        JwtProperties shortProps = new JwtProperties();
        shortProps.setSecret("too-short-secret");
        assertThrows(IllegalStateException.class, () -> new JwtService(shortProps));
    }

    @Test
    void generateAndParseAccessTokenSucceeds() {
        JwtService jwtService = new JwtService(defaultProperties());

        String token = jwtService.generateAccessToken(42L, 108L, "FARMER", List.of("ROLE_FARMER"));
        AuthenticatedPrincipal principal = jwtService.parseAndValidate(token);

        assertEquals(42L, principal.userId());
        assertEquals(108L, principal.roleAccountId());
        assertEquals("FARMER", principal.activeRole());
        assertEquals(JwtTokenType.ACCESS, principal.tokenType());
        assertEquals(Set.of("ROLE_FARMER"), principal.authorities());
        assertEquals("42", principal.getName());
    }

    @Test
    void generateAndParsePreAuthTokenSucceeds() {
        JwtService jwtService = new JwtService(defaultProperties());

        String token = jwtService.generatePreAuthToken(77L);
        AuthenticatedPrincipal principal = jwtService.parseAndValidate(token);

        assertEquals(77L, principal.userId());
        assertNull(principal.roleAccountId());
        assertNull(principal.activeRole());
        assertEquals(JwtTokenType.PRE_AUTH, principal.tokenType());
        assertEquals(Set.of("PRE_AUTH"), principal.authorities());
    }

    @Test
    void parseRejectsExpiredToken() {
        JwtProperties props = defaultProperties();
        props.setAccessExpirationMs(-5_000L);
        JwtService jwtService = new JwtService(props);

        String expired = jwtService.generateAccessToken(1L, 2L, "BUYER", List.of("ROLE_BUYER"));

        assertThrows(JwtAuthenticationException.class, () -> jwtService.parseAndValidate(expired));
    }

    @Test
    void parseRejectsTamperedToken() {
        JwtService jwtService = new JwtService(defaultProperties());
        String token = jwtService.generateAccessToken(1L, 2L, "FARMER", List.of("ROLE_FARMER"));

        String[] parts = token.split("\\.");
        assertEquals(3, parts.length);
        char firstSigChar = parts[2].charAt(0);
        char flipped = firstSigChar == 'a' ? 'b' : 'a';
        String tampered = parts[0] + "." + parts[1] + "." + flipped + parts[2].substring(1);

        assertThrows(JwtAuthenticationException.class, () -> jwtService.parseAndValidate(tampered));
    }

    @Test
    void parseRejectsInvalidTokenTypeClaim() {
        JwtService jwtService = new JwtService(defaultProperties());
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();

        String badTypeJwt = Jwts.builder()
                .issuer("kisan-nexus")
                .subject("1")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(60)))
                .claim("userId", 1L)
                .claim("roleAccountId", 2L)
                .claim("activeRole", "FARMER")
                .claim("tokenType", "REFRESH")
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertThrows(JwtAuthenticationException.class, () -> jwtService.parseAndValidate(badTypeJwt));
    }

    @Test
    void parseRejectsPreAuthTokenContainingRoleAccountId() {
        JwtService jwtService = new JwtService(defaultProperties());
        SecretKey key = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();

        String malformedPreAuth = Jwts.builder()
                .issuer("kisan-nexus")
                .subject("1")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(60)))
                .claim("userId", 1L)
                .claim("roleAccountId", 99L)
                .claim("tokenType", "PRE_AUTH")
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        assertThrows(JwtAuthenticationException.class, () -> jwtService.parseAndValidate(malformedPreAuth));
    }
}
