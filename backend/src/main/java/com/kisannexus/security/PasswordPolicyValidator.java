package com.kisannexus.security;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Consistent password policy applied identically to registration and password reset.
 * Enforces >= 12 characters, <= 72 UTF-8 bytes (matching BCrypt without silent truncation),
 * allows spaces and passphrases, and blocks common/repeated weak patterns.
 */
@Component
public class PasswordPolicyValidator {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_BCRYPT_BYTES = 72;

    private static final Set<String> WEAK_PASSWORDS = Set.of(
            "password1234",
            "password12345",
            "password@123",
            "123456789012",
            "1234567890123",
            "qwertyuiop12",
            "letmein12345",
            "admin1234567",
            "kisannexus12",
            "kisannexus123",
            "welcome12345"
    );

    public void validate(String rawPassword) {
        if (rawPassword == null || rawPassword.isBlank()) {
            throw new IllegalArgumentException("Password is required");
        }
        if (rawPassword.length() < MIN_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_LENGTH + " characters long");
        }
        int utf8Bytes = rawPassword.getBytes(StandardCharsets.UTF_8).length;
        if (utf8Bytes > MAX_BCRYPT_BYTES) {
            throw new IllegalArgumentException("Password must not exceed " + MAX_BCRYPT_BYTES + " bytes");
        }
        if (isAllSameCharacter(rawPassword)) {
            throw new IllegalArgumentException("Password is too weak");
        }
        String normalizedLower = rawPassword.trim().toLowerCase(Locale.ROOT);
        if (WEAK_PASSWORDS.contains(normalizedLower)) {
            throw new IllegalArgumentException("Password is too common; choose a stronger password");
        }
    }

    private boolean isAllSameCharacter(String s) {
        char first = s.charAt(0);
        for (int i = 1; i < s.length(); i++) {
            if (s.charAt(i) != first) {
                return false;
            }
        }
        return true;
    }
}
