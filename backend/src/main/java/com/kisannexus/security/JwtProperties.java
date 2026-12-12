package com.kisannexus.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.security.jwt")
public class JwtProperties {

    private String secret;
    private long accessExpirationMs = 900_000L;
    private long preAuthExpirationMs = 300_000L;
    private String issuer = "kisan-nexus";

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getAccessExpirationMs() {
        return accessExpirationMs;
    }

    public void setAccessExpirationMs(long accessExpirationMs) {
        this.accessExpirationMs = accessExpirationMs;
    }

    public long getPreAuthExpirationMs() {
        return preAuthExpirationMs;
    }

    public void setPreAuthExpirationMs(long preAuthExpirationMs) {
        this.preAuthExpirationMs = preAuthExpirationMs;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }
}
