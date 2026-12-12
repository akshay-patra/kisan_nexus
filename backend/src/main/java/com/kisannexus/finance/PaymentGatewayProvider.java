package com.kisannexus.finance;

/**
 * Provider-independent payment gateway abstraction.
 * Live providers (e.g. Razorpay, Cashfree, PayU) implement this contract using environment secrets.
 */
public interface PaymentGatewayProvider {
    String providerName();
    boolean isConfigured();
    String configurationMessage();
    boolean verifyWebhookSignature(String rawPayload, String signatureHeader);
}
