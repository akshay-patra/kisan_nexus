package com.kisannexus.authentication.otp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Production transactional email HTTP API sender (Brevo v3 SMTP/Email API by
 * default,
 * with configurable provider type so the transport remains replaceable).
 * Fails safely when required provider environment variables are absent rather
 * than
 * falling back to a demo OTP.
 */
@Component
@Profile("!dev & !test")
public class TransactionalEmailOtpSender implements OtpSender {

    private static final Logger log = LoggerFactory.getLogger(TransactionalEmailOtpSender.class);

    private final EmailOtpProperties properties;
    private final RestClient restClient;

    @Autowired
    public TransactionalEmailOtpSender(EmailOtpProperties properties) {
        this(properties, createTimeoutBuilder(properties));
    }

    TransactionalEmailOtpSender(EmailOtpProperties properties, RestClient.Builder restClientBuilder) {
        this.properties = properties;
        this.restClient = restClientBuilder.build();
    }

    private static RestClient.Builder createTimeoutBuilder(EmailOtpProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getProviderTimeoutMs());
        requestFactory.setReadTimeout(properties.getProviderTimeoutMs());
        return RestClient.builder().requestFactory(requestFactory);
    }

    @Override
    public void sendOtp(String destination, String otp, OtpPurpose purpose) {
        if (!isConfigured()) {
            throw new OtpDeliveryException(
                    "Transactional email provider is not configured (APP_EMAIL_PROVIDER_URL, APP_EMAIL_PROVIDER_API_KEY, APP_EMAIL_FROM required)");
        }

        String subject = switch (purpose) {
            case EMAIL_VERIFICATION -> "Kisan Nexus — Verify your email address";
            case FORGOT_PASSWORD -> "Kisan Nexus — Password reset verification code";
            case ADD_ROLE -> "Kisan Nexus — Verify your email for role activation";
            default -> "Kisan Nexus — Verification code";
        };

        String textBody = "Your Kisan Nexus verification code is " + otp
                + ". It expires in " + properties.getExpiryMinutes()
                + " minutes. Do not share this code with anyone.";

        String htmlBody = "<div style=\"font-family:Arial,sans-serif;line-height:1.5;color:#17221a;\">"
                + "<h2 style=\"margin:0 0 12px;color:#176b3a;\">Kisan Nexus Verification</h2>"
                + "<p>Your one-time verification code is:</p>"
                + "<p style=\"font-size:24px;font-weight:bold;letter-spacing:4px;margin:16px 0;\">" + otp + "</p>"
                + "<p>This code expires in " + properties.getExpiryMinutes() + " minutes. "
                + "Do not share this code with anyone.</p>"
                + "</div>";

        String providerType = hasText(properties.getEmailProviderType())
                ? properties.getEmailProviderType().trim().toLowerCase(Locale.ROOT)
                : "brevo";

        try {
            if ("resend".equals(providerType)) {
                sendViaResend(destination, subject, textBody, htmlBody);
            } else {
                sendViaBrevo(destination, subject, textBody, htmlBody);
            }
        } catch (RestClientResponseException ex) {
            // Log only HTTP status code; never log API keys, request payloads, or OTP
            // values.
            log.error("Transactional email delivery failed with provider status {}", ex.getStatusCode().value());
            throw new OtpDeliveryException("Failed to deliver OTP email via configured provider", ex);
        } catch (RestClientException ex) {
            log.error("Transactional email delivery failed due to transport error: {}", ex.getClass().getSimpleName());
            throw new OtpDeliveryException("Failed to deliver OTP email via configured provider", ex);
        }
    }

    private void sendViaBrevo(String destination, String subject, String textBody, String htmlBody) {
        String senderName = hasText(properties.getEmailFromName())
                ? properties.getEmailFromName().trim()
                : "Kisan Nexus";
        Map<String, Object> payload = Map.of(
                "sender", Map.of(
                        "name", senderName,
                        "email", properties.getEmailFrom().trim()),
                "to", List.of(Map.of("email", destination)),
                "subject", subject,
                "textContent", textBody,
                "htmlContent", htmlBody);

        restClient.post()
                .uri(properties.getEmailProviderUrl().trim())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("api-key", properties.getEmailProviderApiKey().trim())
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }

    private void sendViaResend(String destination, String subject, String textBody, String htmlBody) {
        String fromHeader = hasText(properties.getEmailFromName())
                ? properties.getEmailFromName().trim() + " <" + properties.getEmailFrom().trim() + ">"
                : properties.getEmailFrom().trim();

        Map<String, Object> payload = Map.of(
                "from", fromHeader,
                "to", List.of(destination),
                "subject", subject,
                "text", textBody,
                "html", htmlBody);

        restClient.post()
                .uri(properties.getEmailProviderUrl().trim())
                .contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + properties.getEmailProviderApiKey().trim())
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }

    boolean isConfigured() {
        return hasText(properties.getEmailProviderUrl())
                && hasText(properties.getEmailProviderApiKey())
                && hasText(properties.getEmailFrom());
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
