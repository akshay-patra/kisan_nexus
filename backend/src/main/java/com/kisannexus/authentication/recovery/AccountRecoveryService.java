package com.kisannexus.authentication.recovery;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authentication.RefreshTokenService;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpService;
import com.kisannexus.authentication.otp.OtpVerification;
import com.kisannexus.authentication.recovery.dto.ForgotPasswordResponse;
import com.kisannexus.authentication.recovery.dto.ForgotPasswordVerifyOtpResponse;
import com.kisannexus.authentication.recovery.dto.ResetPasswordRequest;
import com.kisannexus.authentication.recovery.dto.ResetPasswordResponse;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.security.AccountRecoveryProperties;
import com.kisannexus.security.PasswordPolicyValidator;
import com.kisannexus.security.RateLimitService;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;

/**
 * Coordinates email OTP account recovery, single-use reset authorization tokens,
 * atomic password updates, tokenVersion increment, and cross-role session revocation.
 */
@Service
public class AccountRecoveryService {

    private static final Logger log = LoggerFactory.getLogger(AccountRecoveryService.class);
    private static final String GENERIC_RECOVERY_MESSAGE =
            "If the account is eligible, recovery instructions will be sent to the registered email address.";

    private final UserRepository userRepository;
    private final OtpService otpService;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final RefreshTokenService refreshTokenService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicyValidator passwordPolicyValidator;
    private final RateLimitService rateLimitService;
    private final AccountRecoveryProperties recoveryProperties;
    private final AuditLogRepository auditLogRepository;
    private final TransactionTemplate transactionTemplate;

    public AccountRecoveryService(
            UserRepository userRepository,
            OtpService otpService,
            PasswordResetTokenRepository passwordResetTokenRepository,
            RefreshTokenService refreshTokenService,
            PasswordEncoder passwordEncoder,
            PasswordPolicyValidator passwordPolicyValidator,
            RateLimitService rateLimitService,
            AccountRecoveryProperties recoveryProperties,
            AuditLogRepository auditLogRepository,
            PlatformTransactionManager transactionManager
    ) {
        this.userRepository = userRepository;
        this.otpService = otpService;
        this.passwordResetTokenRepository = passwordResetTokenRepository;
        this.refreshTokenService = refreshTokenService;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicyValidator = passwordPolicyValidator;
        this.rateLimitService = rateLimitService;
        this.recoveryProperties = recoveryProperties;
        this.auditLogRepository = auditLogRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Transactional
    public ForgotPasswordResponse requestForgotPassword(String rawEmail, String clientIp) {
        rateLimitService.checkAndConsumeAttempt(
                "FORGOT_PASSWORD_IP",
                clientIp,
                recoveryProperties.getForgotPasswordMaxPerIpPerHour(),
                3600L
        );

        String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(rawEmail);
        if (normalizedEmail == null) {
            throw new IllegalArgumentException("Valid email address is required");
        }

        rateLimitService.checkAndConsumeAttempt(
                "FORGOT_PASSWORD_EMAIL",
                normalizedEmail,
                recoveryProperties.getForgotPasswordMaxPerEmailPerHour(),
                3600L
        );

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        if (isEligibleForRecovery(user)) {
            otpService.sendOtp(normalizedEmail, OtpPurpose.FORGOT_PASSWORD);
        }

        return new ForgotPasswordResponse(true, GENERIC_RECOVERY_MESSAGE);
    }

    public ForgotPasswordVerifyOtpResponse verifyRecoveryOtp(String rawEmail, String rawOtp, String clientIp) {
        rateLimitService.checkAndConsumeAttempt(
                "FORGOT_PWD_VERIFY_IP",
                clientIp,
                recoveryProperties.getForgotPasswordVerifyMaxAttemptsPerWindow(),
                900L
        );

        String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(rawEmail);
        if (normalizedEmail == null) {
            throw new IllegalArgumentException("Valid email address is required");
        }

        rateLimitService.checkAndConsumeAttempt(
                "FORGOT_PWD_VERIFY_EMAIL",
                normalizedEmail,
                recoveryProperties.getForgotPasswordVerifyMaxAttemptsPerWindow(),
                900L
        );

        OtpVerification consumedOtp = otpService.verifyAndConsumeOtp(
                normalizedEmail,
                rawOtp,
                OtpPurpose.FORGOT_PASSWORD
        );
        if (consumedOtp == null || consumedOtp.getPurpose() != OtpPurpose.FORGOT_PASSWORD) {
            throw new IllegalArgumentException("Invalid or expired OTP");
        }

        ForgotPasswordVerifyOtpResponse issued = transactionTemplate.execute(status -> {
            User user = userRepository.findByEmailIgnoreCase(normalizedEmail).orElse(null);
            if (!isEligibleForRecovery(user) || !normalizedEmail.equalsIgnoreCase(consumedOtp.getDestination())) {
                throw new IllegalArgumentException("Invalid or expired OTP");
            }

            Instant now = Instant.now();
            passwordResetTokenRepository.revokeActiveByUserIdAndPurpose(
                    user.getId(),
                    OtpPurpose.FORGOT_PASSWORD,
                    now
            );

            String rawResetToken = refreshTokenService.generateOpaqueToken();
            String tokenHash = refreshTokenService.sha256Hex(rawResetToken);
            long expirationMs = Math.max(60_000L, recoveryProperties.getResetTokenExpirationMs());
            Instant expiresAt = now.plusMillis(expirationMs);

            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUser(user);
            resetToken.setPurpose(OtpPurpose.FORGOT_PASSWORD);
            resetToken.setTokenHash(tokenHash);
            resetToken.setExpiresAt(expiresAt);
            passwordResetTokenRepository.saveAndFlush(resetToken);

            return new ForgotPasswordVerifyOtpResponse(
                    true,
                    rawResetToken,
                    expirationMs / 1000L,
                    "OTP verified successfully. Proceed to reset your password."
            );
        });
        return issued;
    }

    @Transactional
    public ResetPasswordResponse resetPassword(ResetPasswordRequest request, String clientIp) {
        rateLimitService.assertNotBlocked("RESET_PASSWORD_IP", clientIp);

        if (request.getNewPassword() == null || !request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new IllegalArgumentException("New password and confirmation do not match");
        }
        passwordPolicyValidator.validate(request.getNewPassword());

        String rawToken = request.getResetToken() == null ? "" : request.getResetToken().trim();
        if (!refreshTokenService.isWellFormedOpaqueToken(rawToken)) {
            recordResetFailure(clientIp);
            throw new IllegalArgumentException("Invalid or expired password reset token");
        }

        String presentedHash = refreshTokenService.sha256Hex(rawToken);
        PasswordResetToken tokenRecord = passwordResetTokenRepository.findWithUserByTokenHash(presentedHash)
                .orElse(null);

        if (tokenRecord == null || !constantTimeEquals(presentedHash, tokenRecord.getTokenHash())) {
            recordResetFailure(clientIp);
            throw new IllegalArgumentException("Invalid or expired password reset token");
        }

        Instant now = Instant.now();
        if (tokenRecord.getPurpose() != OtpPurpose.FORGOT_PASSWORD
                || tokenRecord.getConsumedAt() != null
                || tokenRecord.getRevokedAt() != null
                || !tokenRecord.getExpiresAt().isAfter(now)) {
            recordResetFailure(clientIp);
            throw new IllegalArgumentException("Invalid or expired password reset token");
        }

        User user = tokenRecord.getUser();
        if (!isEligibleForRecovery(user)) {
            recordResetFailure(clientIp);
            throw new IllegalArgumentException("Invalid or expired password reset token");
        }

        int consumed = passwordResetTokenRepository.consumeIfValid(
                tokenRecord.getId(),
                OtpPurpose.FORGOT_PASSWORD,
                now
        );
        if (consumed != 1) {
            recordResetFailure(clientIp);
            throw new IllegalArgumentException("Invalid or expired password reset token");
        }

        String encodedPassword = passwordEncoder.encode(request.getNewPassword());
        int updatedUsers = userRepository.updatePasswordAndIncrementTokenVersion(
                user.getId(),
                encodedPassword,
                now
        );
        if (updatedUsers != 1) {
            throw new IllegalStateException("Failed to update account password");
        }

        int revokedSessions = refreshTokenService.revokeAllUserSessions(
                user.getId(),
                RefreshTokenService.REASON_PASSWORD_RESET
        );

        AuditLog audit = new AuditLog();
        audit.setActorUser(user);
        audit.setAction("PASSWORD_RESET_COMPLETED");
        audit.setEntityType("USER");
        audit.setEntityId(user.getId());
        audit.setMetadataJson("{\"sessionsRevoked\":" + revokedSessions + "}");
        auditLogRepository.save(audit);

        rateLimitService.resetBucket("RESET_PASSWORD_IP", clientIp);
        if (user.getEmail() != null) {
            rateLimitService.resetBucket("LOGIN_ID", user.getEmail());
        }
        if (user.getMobileNumber() != null) {
            rateLimitService.resetBucket("LOGIN_ID", user.getMobileNumber());
        }

        log.info("Password reset completed for userId={} revokedSessions={}", user.getId(), revokedSessions);
        return new ResetPasswordResponse(true, "Password has been reset successfully. Please log in again.");
    }

    private boolean isEligibleForRecovery(User user) {
        return user != null
                && user.getIdentityStatus() == IdentityStatus.ACTIVE
                && Boolean.TRUE.equals(user.getEmailVerified());
    }

    private void recordResetFailure(String clientIp) {
        rateLimitService.recordFailure(
                "RESET_PASSWORD_IP",
                clientIp,
                recoveryProperties.getResetPasswordMaxFailuresPerWindow(),
                900L
        );
    }

    private boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
