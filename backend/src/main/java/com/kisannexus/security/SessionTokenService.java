package com.kisannexus.security;

import com.kisannexus.common.enums.UserRole;
import com.kisannexus.common.i18n.LanguageSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

@Service
public class SessionTokenService {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private final byte[] secretBytes;

    public SessionTokenService(
            @Value("${auth.session.secret:${AUTH_TOKEN_SECRET:kisan-nexus-dev-session-secret-change-in-production}}") String secret
    ) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
    }

    public record SessionClaims(Long userId, UserRole role, long expiresAtMillis) {
    }

    public String createToken(Long userId, UserRole role) {
        if (userId == null || role == null) {
            throw new IllegalArgumentException("User ID and role are required for session token");
        }
        long expiresAt = System.currentTimeMillis() + LanguageSupport.SESSION_COOKIE_MAX_AGE.toMillis();
        String payload = userId + ":" + role.name() + ":" + expiresAt;
        String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String signature = sign(encodedPayload);
        return encodedPayload + "." + signature;
    }

    public SessionClaims parseAndValidate(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 2) {
            return null;
        }

        String encodedPayload = parts[0];
        String providedSig = parts[1];
        String expectedSig = sign(encodedPayload);

        if (!MessageDigest.isEqual(
                providedSig.getBytes(StandardCharsets.UTF_8),
                expectedSig.getBytes(StandardCharsets.UTF_8))) {
            return null;
        }

        try {
            String decoded = new String(Base64.getUrlDecoder().decode(encodedPayload), StandardCharsets.UTF_8);
            String[] fields = decoded.split(":");
            if (fields.length != 3) {
                return null;
            }
            Long userId = Long.parseLong(fields[0]);
            UserRole role = UserRole.valueOf(fields[1]);
            long expiresAt = Long.parseLong(fields[2]);
            if (expiresAt < System.currentTimeMillis()) {
                return null;
            }
            return new SessionClaims(userId, role, expiresAt);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALGORITHM));
            byte[] rawSig = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(rawSig);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to sign session token", ex);
        }
    }
}
