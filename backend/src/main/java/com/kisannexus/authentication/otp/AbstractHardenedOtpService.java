package com.kisannexus.authentication.otp;

import com.kisannexus.common.util.MobileNumberNormalizer;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Shared hardened OTP lifecycle implementation enforcing email normalization,
 * resend cooldowns, hourly rate limits, single-active-OTP invalidation, atomic
 * attempt tracking, expiry checks, and one-time consumption.
 */
public abstract class AbstractHardenedOtpService implements OtpService {

    private static final Set<OtpPurpose> SUPPORTED_EMAIL_PURPOSES = EnumSet.of(
            OtpPurpose.EMAIL_VERIFICATION,
            OtpPurpose.FORGOT_PASSWORD,
            OtpPurpose.ADD_ROLE
    );

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    protected final OtpRepository otpRepository;
    protected final PasswordEncoder passwordEncoder;
    protected final OtpSender otpSender;
    protected final EmailOtpProperties properties;

    protected AbstractHardenedOtpService(
            OtpRepository otpRepository,
            PasswordEncoder passwordEncoder,
            OtpSender otpSender,
            EmailOtpProperties properties
    ) {
        this.otpRepository = otpRepository;
        this.passwordEncoder = passwordEncoder;
        this.otpSender = otpSender;
        this.properties = properties;
    }

    protected abstract String generateOtpCode();

    @Override
    @Transactional
    public void sendOtp(String destination, OtpPurpose purpose) {
        String normalizedDestination = normalizeAndValidateDestination(destination, purpose);
        Instant now = Instant.now();

        enforceCooldownAndRateLimits(normalizedDestination, purpose, now);
        otpRepository.invalidatePendingOtps(normalizedDestination, purpose);

        String otp = generateOtpCode();

        OtpVerification verification = new OtpVerification();
        verification.setDestination(normalizedDestination);
        verification.setPurpose(purpose);
        verification.setOtpHash(passwordEncoder.encode(otp));
        verification.setExpiresAt(now.plus(properties.getExpiryMinutes(), ChronoUnit.MINUTES));
        verification.setAttempts(0);
        verification.setUsed(false);

        otpRepository.save(verification);
        otpSender.sendOtp(normalizedDestination, otp, purpose);
    }

    @Override
    @Transactional
    public boolean verifyOtp(String destination, String otp, OtpPurpose purpose) {
        Instant now = Instant.now();
        OtpVerification matched = verifyCandidateOtp(destination, otp, purpose, now);
        if (matched == null) {
            return false;
        }
        return otpRepository.markVerifiedIfUnused(matched.getId(), now) == 1;
    }

    @Override
    @Transactional
    public OtpVerification verifyAndConsumeOtp(String destination, String otp, OtpPurpose purpose) {
        Instant now = Instant.now();
        OtpVerification matched = verifyCandidateOtp(destination, otp, purpose, now);
        if (matched == null) {
            return null;
        }
        int marked = otpRepository.markVerifiedAndConsumedIfUnused(matched.getId(), now);
        if (marked != 1) {
            return null;
        }
        matched.setUsed(true);
        matched.setVerifiedAt(now);
        matched.setConsumedAt(now);
        return matched;
    }

    private OtpVerification verifyCandidateOtp(
            String destination,
            String otp,
            OtpPurpose purpose,
            Instant now
    ) {
        String normalizedDestination = normalizeAndValidateDestination(destination, purpose);
        if (otp == null || otp.isBlank()) {
            return null;
        }

        OtpVerification verification = otpRepository
                .findTopByDestinationAndPurposeAndUsedFalseOrderByCreatedAtDesc(normalizedDestination, purpose)
                .orElse(null);
        if (verification == null) {
            return null;
        }

        int updated = otpRepository.incrementAttemptsIfEligible(
                verification.getId(),
                properties.getMaxAttempts(),
                now
        );
        if (updated == 0) {
            return null;
        }

        if (!passwordEncoder.matches(otp.trim(), verification.getOtpHash())) {
            return null;
        }
        return verification;
    }

    @Override
    @Transactional
    public void resendOtp(String destination, OtpPurpose purpose) {
        sendOtp(destination, purpose);
    }

    @Override
    @Transactional
    public OtpVerification consumeVerifiedOtp(String destination, OtpPurpose purpose) {
        String normalizedDestination = normalizeAndValidateDestination(destination, purpose);
        OtpVerification verification = otpRepository
                .findTopByDestinationAndPurposeAndUsedTrueAndVerifiedAtIsNotNullAndConsumedAtIsNullOrderByVerifiedAtDesc(
                        normalizedDestination,
                        purpose
                )
                .orElseThrow(() -> new IllegalArgumentException("Email address has not been verified"));

        Instant windowStart = Instant.now()
                .minus(properties.getVerifiedConsumptionWindowMinutes(), ChronoUnit.MINUTES);
        if (verification.getVerifiedAt() == null || verification.getVerifiedAt().isBefore(windowStart)) {
            throw new IllegalArgumentException("Email verification has expired; please request a new OTP");
        }

        Instant now = Instant.now();
        int consumed = otpRepository.markConsumedIfUnconsumed(verification.getId(), now);
        if (consumed != 1) {
            throw new IllegalArgumentException("Email verification OTP has already been used");
        }

        verification.setConsumedAt(now);
        return verification;
    }

    protected String normalizeAndValidateDestination(String destination, OtpPurpose purpose) {
        if (purpose == null || !SUPPORTED_EMAIL_PURPOSES.contains(purpose)) {
            throw new IllegalArgumentException("Unsupported OTP purpose: " + purpose);
        }

        String normalizedEmail = MobileNumberNormalizer.normalizeOptionalEmail(destination);
        if (normalizedEmail == null || !EMAIL_PATTERN.matcher(normalizedEmail).matches()) {
            throw new IllegalArgumentException("Valid email address is required");
        }
        return normalizedEmail;
    }

    private void enforceCooldownAndRateLimits(String normalizedDestination, OtpPurpose purpose, Instant now) {
        long cooldownSeconds = properties.getResendCooldownSeconds();
        if (cooldownSeconds > 0) {
            otpRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc(normalizedDestination, purpose)
                    .ifPresent(latest -> {
                        if (latest.getCreatedAt() != null
                                && latest.getCreatedAt().isAfter(now.minusSeconds(cooldownSeconds))) {
                            long remaining = Math.max(
                                    1L,
                                    ChronoUnit.SECONDS.between(now, latest.getCreatedAt().plusSeconds(cooldownSeconds))
                            );
                            throw new OtpRateLimitException(
                                    "Please wait " + cooldownSeconds + " seconds before requesting another OTP",
                                    remaining
                            );
                        }
                    });
        }

        long maxPerHour = properties.getMaxSendsPerHour();
        if (maxPerHour > 0) {
            long sentLastHour = otpRepository.countByDestinationAndPurposeAndCreatedAtAfter(
                    normalizedDestination,
                    purpose,
                    now.minus(1, ChronoUnit.HOURS)
            );
            if (sentLastHour >= maxPerHour) {
                throw new OtpRateLimitException("Too many OTP requests; please try again later");
            }
        }
    }
}
