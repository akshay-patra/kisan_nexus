package com.kisannexus.authentication.otp;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class DemoOtpServiceTest {

    @Autowired
    private DemoOtpService otpService;

    @Autowired
    private OtpRepository otpRepository;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldSendAndVerifyEmailOtpWithConsistentNormalization() {

        String rawEmail = "  Farmer.One@Example.COM ";
        String normalizedEmail = "farmer.one@example.com";

        otpService.sendOtp(rawEmail, OtpPurpose.EMAIL_VERIFICATION);

        boolean result = otpService.verifyOtp(normalizedEmail, "123456", OtpPurpose.EMAIL_VERIFICATION);
        assertTrue(result);
    }

    @Test
    void shouldNormalizeAndVerifyForgotPasswordUsingEmail() {
        String email = "  Reset.User@Example.COM ";
        otpService.sendOtp(email, OtpPurpose.FORGOT_PASSWORD);

        assertTrue(otpService.verifyOtp("reset.user@example.com", "123456", OtpPurpose.FORGOT_PASSWORD));
        OtpVerification consumed = otpService.consumeVerifiedOtp("RESET.USER@example.com", OtpPurpose.FORGOT_PASSWORD);
        assertNotNull(consumed.getConsumedAt());

        assertThrows(
                IllegalArgumentException.class,
                () -> otpService.consumeVerifiedOtp("reset.user@example.com", OtpPurpose.FORGOT_PASSWORD)
        );
    }

    @Test
    @SuppressWarnings("deprecation")
    void shouldRejectUnsupportedOtpPurposesAndInvalidEmail() {
        assertThrows(
                IllegalArgumentException.class,
                () -> otpService.sendOtp("9876543210", OtpPurpose.MOBILE_REGISTRATION)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> otpService.sendOtp("9876543210", OtpPurpose.LOGIN)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> otpService.sendOtp("not-an-email", OtpPurpose.EMAIL_VERIFICATION)
        );
    }

    @Test
    void shouldRejectWrongOtp() {

        String email = "wrongotp@example.com";

        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);

        boolean result = otpService.verifyOtp(email, "999999", OtpPurpose.EMAIL_VERIFICATION);

        assertFalse(result);
    }

    @Test
    void shouldNotAllowOtpReuse() {

        String email = "reuse@example.com";

        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);

        boolean firstAttempt = otpService.verifyOtp(email, "123456", OtpPurpose.EMAIL_VERIFICATION);
        boolean secondAttempt = otpService.verifyOtp(email, "123456", OtpPurpose.EMAIL_VERIFICATION);

        assertTrue(firstAttempt);
        assertFalse(secondAttempt);
    }

    @Test
    void shouldRejectExpiredOtp() {

        String email = "expired@example.com";

        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);

        OtpVerification verification = otpRepository
                .findTopByDestinationAndPurposeAndUsedFalseOrderByCreatedAtDesc(email, OtpPurpose.EMAIL_VERIFICATION)
                .orElseThrow();

        verification.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        otpRepository.save(verification);

        boolean result = otpService.verifyOtp(email, "123456", OtpPurpose.EMAIL_VERIFICATION);

        assertFalse(result);
    }

    @Test
    void shouldRejectOtpAfterMaximumAttempts() {

        String email = "maxattempts@example.com";

        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);

        for (int i = 0; i < 5; i++) {
            boolean result = otpService.verifyOtp(email, "999999", OtpPurpose.EMAIL_VERIFICATION);
            assertFalse(result);
        }

        boolean sixthAttempt = otpService.verifyOtp(email, "123456", OtpPurpose.EMAIL_VERIFICATION);

        assertFalse(sixthAttempt);
    }

    @Test
    void shouldEnforceMaxAttemptsSafelyUnderConcurrentVerification() throws Exception {
        String email = "concurrent.attempts@example.com";
        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);

        OtpVerification issued = otpRepository
                .findTopByDestinationAndPurposeAndUsedFalseOrderByCreatedAtDesc(email, OtpPurpose.EMAIL_VERIFICATION)
                .orElseThrow();

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return otpService.verifyOtp(email, "999999", OtpPurpose.EMAIL_VERIFICATION);
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        for (Future<Boolean> future : futures) {
            assertFalse(future.get(10, TimeUnit.SECONDS));
        }
        pool.shutdown();

        OtpVerification reloaded = otpRepository.findById(issued.getId()).orElseThrow();
        assertEquals(5, reloaded.getAttempts());
        assertFalse(otpService.verifyOtp(email, "123456", OtpPurpose.EMAIL_VERIFICATION));
    }

    @Test
    void shouldAllowAtMostOneSuccessUnderConcurrentCorrectOtpVerification() throws Exception {
        String email = "concurrent.valid@example.com";
        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);

        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return otpService.verifyOtp(email, "123456", OtpPurpose.EMAIL_VERIFICATION);
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        int successes = 0;
        for (Future<Boolean> future : futures) {
            if (Boolean.TRUE.equals(future.get(10, TimeUnit.SECONDS))) {
                successes++;
            }
        }
        pool.shutdown();

        assertEquals(1, successes);
    }

    @Test
    void shouldEnforceResendCooldownAndInvalidatePreviousOtpOnReissue() {
        String email = "cooldown@example.com";
        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);

        assertThrows(OtpRateLimitException.class, () -> otpService.resendOtp(email, OtpPurpose.EMAIL_VERIFICATION));

        OtpVerification first = otpRepository
                .findTopByDestinationAndPurposeAndUsedFalseOrderByCreatedAtDesc(email, OtpPurpose.EMAIL_VERIFICATION)
                .orElseThrow();
        // Simulate cooldown elapsed by setting createdAt to 2 minutes ago via a fresh entity replacement
        otpRepository.delete(first);
        OtpVerification older = new OtpVerification();
        older.setDestination(email);
        older.setPurpose(OtpPurpose.EMAIL_VERIFICATION);
        older.setOtpHash(passwordEncoder.encode("654321"));
        older.setExpiresAt(Instant.now().plus(5, ChronoUnit.MINUTES));
        older.setAttempts(0);
        older.setUsed(false);
        older = otpRepository.save(older);

        // Simulate cooldown elapsed (> 60s) via SQL timestamp update, then reissue
        jdbcTemplate.update(
                "UPDATE otp_verifications SET created_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(120)),
                older.getId()
        );

        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);
        assertTrue(otpRepository.findById(older.getId()).orElseThrow().getUsed());
        assertTrue(otpService.verifyOtp(email, "123456", OtpPurpose.EMAIL_VERIFICATION));
    }

    @Test
    void shouldStoreOtpAsHash() {

        String email = "hashed@example.com";

        otpService.sendOtp(email, OtpPurpose.EMAIL_VERIFICATION);

        OtpVerification verification = otpRepository
                .findTopByDestinationAndPurposeAndUsedFalseOrderByCreatedAtDesc(email, OtpPurpose.EMAIL_VERIFICATION)
                .orElseThrow();

        assertNotEquals("123456", verification.getOtpHash());
        assertTrue(passwordEncoder.matches("123456", verification.getOtpHash()));
    }
}