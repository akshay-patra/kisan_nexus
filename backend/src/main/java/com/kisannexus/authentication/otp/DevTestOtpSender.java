package com.kisannexus.authentication.otp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Development and test OTP sender. Explicitly restricted to "dev" and "test" Spring profiles
 * so demo codes can never activate in production or default environments.
 */
@Component
@Profile({"dev", "test"})
public class DevTestOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(DevTestOtpSender.class);

    @Override
    public void sendOtp(String destination, String otp, OtpPurpose purpose) {
        log.info("[DEV/TEST OTP] Destination: {} | Purpose: {} | OTP: {}", destination, purpose, otp);
    }
}
