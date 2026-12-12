package com.kisannexus.authentication.otp;

/**
 * Thrown when OTP delivery fails or the production email provider is unconfigured.
 */
public class OtpDeliveryException extends RuntimeException {

    public OtpDeliveryException(String message) {
        super(message);
    }

    public OtpDeliveryException(String message, Throwable cause) {
        super(message, cause);
    }
}
