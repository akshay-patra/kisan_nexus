package com.kisannexus.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyValidatorTest {

    private final PasswordPolicyValidator validator = new PasswordPolicyValidator();

    @Test
    void acceptsValidLongPassphraseWithSpaces() {
        assertDoesNotThrow(() -> validator.validate("correct horse battery staple"));
        assertDoesNotThrow(() -> validator.validate("StrongPass12"));
        assertDoesNotThrow(() -> validator.validate("abcd1234".repeat(9))); // 72 varied bytes
    }

    @Test
    void rejectsNullBlankOrTooShortPasswords() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate(null));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("   "));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("Short123456")); // 11 chars
    }

    @Test
    void rejectsPasswordsExceeding72Utf8BytesWithoutTruncation() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate("a".repeat(73)));
        // 25 3-byte UTF-8 characters = 75 bytes even though char length is only 25
        String multiByte = "\u0915".repeat(25);
        assertEquals(25, multiByte.length());
        assertThrows(IllegalArgumentException.class, () -> validator.validate(multiByte));
    }

    @Test
    void rejectsCommonOrRepeatedWeakPasswords() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate("aaaaaaaaaaaa"));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("password1234"));
        assertThrows(IllegalArgumentException.class, () -> validator.validate("KisanNexus123"));
    }
}
