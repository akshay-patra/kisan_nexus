package com.kisannexus.common.util;

import java.util.regex.Pattern;

/**
 * Normalizes mobile numbers to E.164 format (e.g. +919876543210).
 */
public final class MobileNumberNormalizer {

    private static final Pattern E164_PATTERN = Pattern.compile("^\\+[1-9]\\d{7,14}$");
    private static final Pattern TEN_DIGIT_IN_PATTERN = Pattern.compile("^[6-9]\\d{9}$");
    private static final Pattern TEN_DIGIT_GENERIC_PATTERN = Pattern.compile("^\\d{10}$");

    private MobileNumberNormalizer() {
    }

    /**
     * Normalizes a raw mobile number into E.164 format.
     * Supports already-prefixed E.164 numbers as well as 10-digit Indian numbers (defaulting +91).
     */
    public static String normalizeToE164(String rawMobile) {
        if (rawMobile == null || rawMobile.isBlank()) {
            throw new IllegalArgumentException("Mobile number is required");
        }

        String cleaned = rawMobile.trim().replaceAll("[\\s\\-().]", "");
        if (cleaned.startsWith("00")) {
            cleaned = "+" + cleaned.substring(2);
        }

        if (!cleaned.startsWith("+")) {
            if (cleaned.startsWith("0") && cleaned.length() == 11) {
                cleaned = cleaned.substring(1);
            }
            if (TEN_DIGIT_IN_PATTERN.matcher(cleaned).matches() || TEN_DIGIT_GENERIC_PATTERN.matcher(cleaned).matches()) {
                cleaned = "+91" + cleaned;
            } else if (cleaned.startsWith("91") && cleaned.length() == 12) {
                cleaned = "+" + cleaned;
            } else {
                throw new IllegalArgumentException("Invalid mobile number format; expected E.164 or 10-digit number");
            }
        }

        if (!E164_PATTERN.matcher(cleaned).matches()) {
            throw new IllegalArgumentException("Mobile number must be valid E.164 format");
        }

        return cleaned;
    }

    /**
     * Normalizes and lowercases an optional email address, returning null when blank.
     */
    public static String normalizeOptionalEmail(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            return null;
        }
        return rawEmail.trim().toLowerCase();
    }
}
