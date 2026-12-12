package com.kisannexus.authentication.otp;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;

/**
 * Production OTP service active whenever neither "dev" nor "test" profile is enabled.
 * Uses SecureRandom 6-digit codes and delegates delivery to OtpSender (TransactionalEmailOtpSender).
 */
@Service
@Profile("!dev & !test")
public class ProductionOtpService extends AbstractHardenedOtpService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public ProductionOtpService(
            OtpRepository otpRepository,
            PasswordEncoder passwordEncoder,
            OtpSender otpSender,
            EmailOtpProperties properties
    ) {
        super(otpRepository, passwordEncoder, otpSender, properties);
    }

    @Override
    protected String generateOtpCode() {
        int code = SECURE_RANDOM.nextInt(1_000_000);
        return String.format("%06d", code);
    }
}
