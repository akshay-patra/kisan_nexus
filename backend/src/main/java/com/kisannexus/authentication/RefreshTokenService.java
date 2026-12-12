package com.kisannexus.authentication;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.security.AuthenticatedPrincipal;
import com.kisannexus.security.RefreshProperties;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Manages cryptographically secure opaque refresh tokens, SHA-256 hash persistence,
 * rolling + absolute session lifetimes, atomic single-use rotation, reuse detection, and logout revocation.
 * Raw tokens are returned ONLY in memory to the caller for HttpOnly cookie attachment and are never persisted or logged.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final int TOKEN_RANDOM_BYTES = 32; // 256 bits
    private static final Base64.Encoder BASE64_URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Pattern VALID_OPAQUE_TOKEN_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{32,128}$");

    public static final String REASON_ROTATED = "ROTATED";
    public static final String REASON_REUSE_DETECTED = "REUSE_DETECTED";
    public static final String REASON_LOGOUT = "LOGOUT";
    public static final String REASON_PASSWORD_RESET = "PASSWORD_RESET";
    public static final String REASON_ACCOUNT_INACTIVE = "ACCOUNT_INACTIVE";
    public static final String REASON_ROLE_INACTIVE = "ROLE_INACTIVE";

    private final SecureRandom secureRandom = new SecureRandom();
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;
    private final RefreshProperties refreshProperties;
    private final TransactionTemplate requiresNewTransactionTemplate;

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            AuditLogRepository auditLogRepository,
            UserRepository userRepository,
            RefreshProperties refreshProperties,
            PlatformTransactionManager transactionManager
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditLogRepository = auditLogRepository;
        this.userRepository = userRepository;
        this.refreshProperties = refreshProperties;
        this.requiresNewTransactionTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTransactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public record IssuedRefreshToken(
            String rawToken,
            Instant expiresAt,
            Instant absoluteExpiresAt,
            UUID tokenFamilyId,
            long maxAgeSeconds
    ) {
    }

    public record RotationResult(
            User user,
            RoleAccount roleAccount,
            IssuedRefreshToken issuedToken
    ) {
    }

    @Transactional
    public IssuedRefreshToken issueSessionToken(User user, RoleAccount roleAccount) {
        if (user == null || user.getId() == null || user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            throw new DisabledException("Account is not active");
        }
        if (roleAccount == null
                || roleAccount.getId() == null
                || roleAccount.getRoleStatus() != RoleStatus.ACTIVE
                || !roleAccount.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("Role account is not active for user");
        }

        Instant now = Instant.now();
        Instant absoluteExpiresAt = now.plusMillis(refreshProperties.getAbsoluteExpirationMs());
        Instant effectiveExpiresAt = computeEffectiveRollingExpiry(now, absoluteExpiresAt);
        UUID familyId = UUID.randomUUID();

        return persistNewToken(user, roleAccount, familyId, now, effectiveExpiresAt, absoluteExpiresAt);
    }

    @Transactional
    public RotationResult rotateToken(String rawToken) {
        if (!isWellFormedOpaqueToken(rawToken)) {
            throw new RefreshTokenException("Invalid refresh session");
        }

        String presentedHash = sha256Hex(rawToken);
        RefreshToken current = refreshTokenRepository.findWithUserAndRoleByTokenHash(presentedHash)
                .orElseThrow(() -> new RefreshTokenException("Invalid refresh session"));

        if (!MessageDigest.isEqual(
                current.getTokenHash().getBytes(StandardCharsets.UTF_8),
                presentedHash.getBytes(StandardCharsets.UTF_8))) {
            throw new RefreshTokenException("Invalid refresh session");
        }

        if (current.getRevokedAt() != null) {
            String reason = current.getRevocationReason();
            if (REASON_ROTATED.equals(reason) || REASON_REUSE_DETECTED.equals(reason)) {
                revokeFamilyAndAuditInNewTx(
                        current.getTokenFamilyId(),
                        current.getUser().getId(),
                        "REFRESH_TOKEN_REUSE_DETECTED"
                );
            }
            throw new RefreshTokenException("Invalid refresh session");
        }

        Instant now = Instant.now();
        if (!current.getExpiresAt().isAfter(now) || !current.getAbsoluteExpiresAt().isAfter(now)) {
            throw new RefreshTokenException("Refresh session expired");
        }

        User user = current.getUser();
        RoleAccount roleAccount = current.getRoleAccount();

        if (user.getIdentityStatus() != IdentityStatus.ACTIVE) {
            revokeFamilyInNewTx(current.getTokenFamilyId(), REASON_ACCOUNT_INACTIVE);
            throw new DisabledException("Account is not active");
        }
        if (roleAccount.getRoleStatus() != RoleStatus.ACTIVE
                || !roleAccount.getUser().getId().equals(user.getId())) {
            revokeFamilyInNewTx(current.getTokenFamilyId(), REASON_ROLE_INACTIVE);
            throw new DisabledException("Account is not active");
        }

        int consumed = refreshTokenRepository.consumeIfActive(current.getId(), now, REASON_ROTATED);
        if (consumed != 1) {
            revokeFamilyAndAuditInNewTx(
                    current.getTokenFamilyId(),
                    user.getId(),
                    "CONCURRENT_REFRESH_OR_REPLAY_DETECTED"
            );
            throw new RefreshTokenException("Invalid refresh session");
        }

        Instant nextExpiresAt = computeEffectiveRollingExpiry(now, current.getAbsoluteExpiresAt());
        if (!nextExpiresAt.isAfter(now)) {
            throw new RefreshTokenException("Refresh session expired");
        }

        String newRawToken = generateOpaqueToken();
        String newTokenHash = sha256Hex(newRawToken);

        RefreshToken replacement = new RefreshToken();
        replacement.setUser(user);
        replacement.setRoleAccount(roleAccount);
        replacement.setTokenFamilyId(current.getTokenFamilyId());
        replacement.setTokenHash(newTokenHash);
        replacement.setExpiresAt(nextExpiresAt);
        replacement.setAbsoluteExpiresAt(current.getAbsoluteExpiresAt());
        replacement.setLastUsedAt(now);
        replacement = refreshTokenRepository.saveAndFlush(replacement);

        refreshTokenRepository.linkReplacement(current.getId(), replacement);

        long maxAgeSeconds = Math.max(1L, ChronoUnit.SECONDS.between(now, nextExpiresAt));
        IssuedRefreshToken issued = new IssuedRefreshToken(
                newRawToken,
                nextExpiresAt,
                current.getAbsoluteExpiresAt(),
                current.getTokenFamilyId(),
                maxAgeSeconds
        );
        return new RotationResult(user, roleAccount, issued);
    }

    @Transactional
    public void logoutByRawToken(String rawToken, AuthenticatedPrincipal optionalPrincipal) {
        if (!isWellFormedOpaqueToken(rawToken)) {
            return;
        }
        Optional<RefreshToken> found = refreshTokenRepository.findWithUserAndRoleByTokenHash(sha256Hex(rawToken));
        if (found.isEmpty()) {
            return;
        }
        RefreshToken token = found.get();
        if (optionalPrincipal != null
                && optionalPrincipal.userId() != null
                && !token.getUser().getId().equals(optionalPrincipal.userId())) {
            throw new AccessDeniedException("Cannot revoke another user's session");
        }

        int revoked = refreshTokenRepository.revokeActiveByFamilyId(
                token.getTokenFamilyId(),
                Instant.now(),
                REASON_LOGOUT
        );
        if (revoked > 0) {
            log.info("Security session logged out: familyId={}", token.getTokenFamilyId());
        }
    }

    @Transactional
    public int revokeAllUserSessions(Long userId, String reason) {
        if (userId == null) {
            return 0;
        }
        int revoked = refreshTokenRepository.revokeActiveByUserId(userId, Instant.now(), reason);
        if (revoked > 0) {
            log.info("Revoked {} active refresh sessions for userId={} reason={}", revoked, userId, reason);
        }
        return revoked;
    }

    public String generateOpaqueToken() {
        byte[] randomBytes = new byte[TOKEN_RANDOM_BYTES];
        secureRandom.nextBytes(randomBytes);
        return BASE64_URL_ENCODER.encodeToString(randomBytes);
    }

    public String sha256Hex(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    public boolean isWellFormedOpaqueToken(String rawToken) {
        return rawToken != null && VALID_OPAQUE_TOKEN_PATTERN.matcher(rawToken.trim()).matches();
    }

    private IssuedRefreshToken persistNewToken(
            User user,
            RoleAccount roleAccount,
            UUID familyId,
            Instant now,
            Instant effectiveExpiresAt,
            Instant absoluteExpiresAt
    ) {
        String rawToken = generateOpaqueToken();
        RefreshToken entity = new RefreshToken();
        entity.setUser(user);
        entity.setRoleAccount(roleAccount);
        entity.setTokenFamilyId(familyId);
        entity.setTokenHash(sha256Hex(rawToken));
        entity.setExpiresAt(effectiveExpiresAt);
        entity.setAbsoluteExpiresAt(absoluteExpiresAt);
        entity.setLastUsedAt(now);
        refreshTokenRepository.saveAndFlush(entity);

        long maxAgeSeconds = Math.max(1L, ChronoUnit.SECONDS.between(now, effectiveExpiresAt));
        return new IssuedRefreshToken(rawToken, effectiveExpiresAt, absoluteExpiresAt, familyId, maxAgeSeconds);
    }

    private Instant computeEffectiveRollingExpiry(Instant now, Instant absoluteExpiresAt) {
        Instant rollingExpiry = now.plusMillis(refreshProperties.getRollingExpirationMs());
        return rollingExpiry.isBefore(absoluteExpiresAt) ? rollingExpiry : absoluteExpiresAt;
    }

    private void revokeFamilyInNewTx(UUID familyId, String reason) {
        requiresNewTransactionTemplate.executeWithoutResult(status ->
                refreshTokenRepository.revokeActiveByFamilyId(familyId, Instant.now(), reason)
        );
    }

    private void revokeFamilyAndAuditInNewTx(UUID familyId, Long userId, String auditAction) {
        requiresNewTransactionTemplate.executeWithoutResult(status -> {
            Instant now = Instant.now();
            refreshTokenRepository.revokeActiveByFamilyId(familyId, now, REASON_REUSE_DETECTED);

            AuditLog auditLog = new AuditLog();
            userRepository.findById(userId).ifPresent(auditLog::setActorUser);
            auditLog.setAction(auditAction);
            auditLog.setEntityType("REFRESH_TOKEN_FAMILY");
            auditLog.setMetadataJson("{\"tokenFamilyId\":\"" + familyId + "\"}");
            auditLogRepository.save(auditLog);

            log.warn("Security event {} committed: familyId={}", auditAction, familyId);
        });
    }
}
