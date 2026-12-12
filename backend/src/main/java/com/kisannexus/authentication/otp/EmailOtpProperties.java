package com.kisannexus.authentication.otp;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.otp")
public class EmailOtpProperties {

    private int expiryMinutes = 5;
    private int maxAttempts = 5;
    private long resendCooldownSeconds = 60;
    private long maxSendsPerHour = 5;
    private int verifiedConsumptionWindowMinutes = 15;
    private String emailProviderType = "brevo";
    private String emailProviderUrl = "https://api.brevo.com/v3/smtp/email";
    private String emailProviderApiKey;
    private String emailFrom;
    private String emailFromName = "Kisan Nexus";
    private int providerTimeoutMs = 5000;

    public int getExpiryMinutes() {
        return expiryMinutes;
    }

    public void setExpiryMinutes(int expiryMinutes) {
        this.expiryMinutes = expiryMinutes;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    public long getResendCooldownSeconds() {
        return resendCooldownSeconds;
    }

    public void setResendCooldownSeconds(long resendCooldownSeconds) {
        this.resendCooldownSeconds = resendCooldownSeconds;
    }

    public long getMaxSendsPerHour() {
        return maxSendsPerHour;
    }

    public void setMaxSendsPerHour(long maxSendsPerHour) {
        this.maxSendsPerHour = maxSendsPerHour;
    }

    public int getVerifiedConsumptionWindowMinutes() {
        return verifiedConsumptionWindowMinutes;
    }

    public void setVerifiedConsumptionWindowMinutes(int verifiedConsumptionWindowMinutes) {
        this.verifiedConsumptionWindowMinutes = verifiedConsumptionWindowMinutes;
    }

    public String getEmailProviderType() {
        return emailProviderType;
    }

    public void setEmailProviderType(String emailProviderType) {
        this.emailProviderType = emailProviderType;
    }

    public String getEmailProviderUrl() {
        return emailProviderUrl;
    }

    public void setEmailProviderUrl(String emailProviderUrl) {
        this.emailProviderUrl = emailProviderUrl;
    }

    public String getEmailProviderApiKey() {
        return emailProviderApiKey;
    }

    public void setEmailProviderApiKey(String emailProviderApiKey) {
        this.emailProviderApiKey = emailProviderApiKey;
    }

    public String getEmailFrom() {
        return emailFrom;
    }

    public void setEmailFrom(String emailFrom) {
        this.emailFrom = emailFrom;
    }

    public String getEmailFromName() {
        return emailFromName;
    }

    public void setEmailFromName(String emailFromName) {
        this.emailFromName = emailFromName;
    }

    public int getProviderTimeoutMs() {
        return providerTimeoutMs;
    }

    public void setProviderTimeoutMs(int providerTimeoutMs) {
        this.providerTimeoutMs = providerTimeoutMs;
    }
}
