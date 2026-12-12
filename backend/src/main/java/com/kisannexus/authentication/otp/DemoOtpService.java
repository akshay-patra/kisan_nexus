package com.kisannexus.authentication.otp;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Demo OTP service strictly limited to explicitly enabled "dev" and "test" profiles.
 * Reuses hardened validation, cooldown, atomic attempt tracking, and consumption logic.
 */
@Service
@Profile({"dev", "test"})
public class DemoOtpService extends AbstractHardenedOtpService {

    public DemoOtpService(
            OtpRepository otpRepository,
            PasswordEncoder passwordEncoder,
            OtpSender otpSender,
            EmailOtpProperties properties
    ) {
        super(otpRepository, passwordEncoder, otpSender, properties);
    }

    @Override
    protected String generateOtpCode() {
        return "123456";
    }
}