package com.kisannexus.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Configuration properties for password recovery tokens and PostgreSQL-backed rate limits.
 */
@Component
@ConfigurationProperties(prefix = "app.security.recovery")
public class AccountRecoveryProperties {

    private long resetTokenExpirationMs = 600_000L; // 10 minutes
    private int forgotPasswordMaxPerEmailPerHour = 5;
    private int forgotPasswordMaxPerIpPerHour = 25;
    private int forgotPasswordVerifyMaxAttemptsPerWindow = 10;
    private int resetPasswordMaxFailuresPerWindow = 10;
    private int loginMaxFailuresPerIdentifier = 8;
    private int loginMaxFailuresPerIp = 25;
    private long loginFailureWindowSeconds = 900L; // 15 minutes
    private int otpSendMaxPerIpPerHour = 25;

    public long getResetTokenExpirationMs() {
        return resetTokenExpirationMs;
    }

    public void setResetTokenExpirationMs(long resetTokenExpirationMs) {
        this.resetTokenExpirationMs = resetTokenExpirationMs;
    }

    public int getForgotPasswordMaxPerEmailPerHour() {
        return forgotPasswordMaxPerEmailPerHour;
    }

    public void setForgotPasswordMaxPerEmailPerHour(int forgotPasswordMaxPerEmailPerHour) {
        this.forgotPasswordMaxPerEmailPerHour = forgotPasswordMaxPerEmailPerHour;
    }

    public int getForgotPasswordMaxPerIpPerHour() {
        return forgotPasswordMaxPerIpPerHour;
    }

    public void setForgotPasswordMaxPerIpPerHour(int forgotPasswordMaxPerIpPerHour) {
        this.forgotPasswordMaxPerIpPerHour = forgotPasswordMaxPerIpPerHour;
    }

    public int getForgotPasswordVerifyMaxAttemptsPerWindow() {
        return forgotPasswordVerifyMaxAttemptsPerWindow;
    }

    public void setForgotPasswordVerifyMaxAttemptsPerWindow(int forgotPasswordVerifyMaxAttemptsPerWindow) {
        this.forgotPasswordVerifyMaxAttemptsPerWindow = forgotPasswordVerifyMaxAttemptsPerWindow;
    }

    public int getResetPasswordMaxFailuresPerWindow() {
        return resetPasswordMaxFailuresPerWindow;
    }

    public void setResetPasswordMaxFailuresPerWindow(int resetPasswordMaxFailuresPerWindow) {
        this.resetPasswordMaxFailuresPerWindow = resetPasswordMaxFailuresPerWindow;
    }

    public int getLoginMaxFailuresPerIdentifier() {
        return loginMaxFailuresPerIdentifier;
    }

    public void setLoginMaxFailuresPerIdentifier(int loginMaxFailuresPerIdentifier) {
        this.loginMaxFailuresPerIdentifier = loginMaxFailuresPerIdentifier;
    }

    public int getLoginMaxFailuresPerIp() {
        return loginMaxFailuresPerIp;
    }

    public void setLoginMaxFailuresPerIp(int loginMaxFailuresPerIp) {
        this.loginMaxFailuresPerIp = loginMaxFailuresPerIp;
    }

    public long getLoginFailureWindowSeconds() {
        return loginFailureWindowSeconds;
    }

    public void setLoginFailureWindowSeconds(long loginFailureWindowSeconds) {
        this.loginFailureWindowSeconds = loginFailureWindowSeconds;
    }

    public int getOtpSendMaxPerIpPerHour() {
        return otpSendMaxPerIpPerHour;
    }

    public void setOtpSendMaxPerIpPerHour(int otpSendMaxPerIpPerHour) {
        this.otpSendMaxPerIpPerHour = otpSendMaxPerIpPerHour;
    }
}
