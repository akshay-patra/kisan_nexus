package com.kisannexus.finance;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Safe placeholder when credentials exist but no provider-specific integration is installed.
 */
@Component
public class UnconfiguredPaymentGatewayProvider implements PaymentGatewayProvider {

    private final String provider;
    private final String apiKey;
    private final String webhookSecret;

    public UnconfiguredPaymentGatewayProvider(
            @Value("${app.payment.provider:UNCONFIGURED}") String provider,
            @Value("${app.payment.api-key:}") String apiKey,
            @Value("${app.payment.webhook-secret:}") String webhookSecret
    ) {
        this.provider = provider == null || provider.isBlank() ? "UNCONFIGURED" : provider.trim().toUpperCase();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.webhookSecret = webhookSecret == null ? "" : webhookSecret.trim();
    }

    @Override
    public String providerName() {
        return isConfigured() ? provider : "UNCONFIGURED";
    }

    @Override
    public boolean isConfigured() {
        return !"UNCONFIGURED".equalsIgnoreCase(provider) && !apiKey.isEmpty() && !webhookSecret.isEmpty();
    }

    @Override
    public String configurationMessage() {
        if (isConfigured()) {
            return "Credentials were found for " + provider
                    + ", but no provider checkout, webhook-verification, refund, or payout adapter is integrated.";
        }
        return "Payment processing is unavailable because no payment gateway adapter is integrated. "
                + "Adding credentials alone will not enable payments.";
    }

    @Override
    public boolean verifyWebhookSignature(String rawPayload, String signatureHeader) {
        if (webhookSecret.isEmpty() || rawPayload == null || signatureHeader == null || signatureHeader.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expectedBytes = mac.doFinal(rawPayload.getBytes(StandardCharsets.UTF_8));
            String expectedHex = HexFormat.of().formatHex(expectedBytes);
            return MessageDigest.isEqual(
                    expectedHex.getBytes(StandardCharsets.UTF_8),
                    signatureHeader.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            return false;
        }
    }
}
