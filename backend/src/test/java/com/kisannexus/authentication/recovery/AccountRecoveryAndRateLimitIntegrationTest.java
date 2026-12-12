package com.kisannexus.authentication.recovery;

import com.fasterxml.jackson.databind.ObjectMapper;

import com.kisannexus.audit.AuditLog;
import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.authentication.RefreshToken;
import com.kisannexus.authentication.RefreshTokenRepository;
import com.kisannexus.authentication.RefreshTokenService;
import com.kisannexus.authentication.otp.OtpPurpose;
import com.kisannexus.authentication.otp.OtpRepository;
import com.kisannexus.authentication.otp.OtpVerification;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.security.RateLimitBucket;
import com.kisannexus.security.RateLimitRepository;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class AccountRecoveryAndRateLimitIntegrationTest {

    private static final String DEMO_OTP = "123456";
    private static final String INITIAL_PASSWORD = "InitialStrongPass123";
    private static final String NEW_PASSWORD = "UpdatedPassphrase 2026!";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleAccountRepository roleAccountRepository;
    @Autowired
    private OtpRepository otpRepository;
    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private RefreshTokenService refreshTokenService;
    @Autowired
    private RateLimitRepository rateLimitRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicInteger counter = new AtomicInteger(1);
    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();
    }

    @Test
    void forgotPasswordReturnsUniformNonEnumeratingResponseForKnownUnknownAndInactiveAccounts() throws Exception {
        String email = uniqueEmail("uniform");
        createUserWithRoles(email, uniqueMobile(), IdentityStatus.ACTIVE, true, UserRole.FARMER);

        String suspendedEmail = uniqueEmail("suspended");
        createUserWithRoles(suspendedEmail, uniqueMobile(), IdentityStatus.SUSPENDED, true, UserRole.FARMER);

        String unknownEmail = uniqueEmail("unknown");
        String ip = uniqueIp();

        MvcResult knownRes = mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        MvcResult suspendedRes = mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + suspendedEmail + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        MvcResult unknownRes = mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + unknownEmail + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn();

        assertEquals(knownRes.getResponse().getContentAsString(), suspendedRes.getResponse().getContentAsString());
        assertEquals(knownRes.getResponse().getContentAsString(), unknownRes.getResponse().getContentAsString());

        assertTrue(otpRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc(email, OtpPurpose.FORGOT_PASSWORD).isPresent());
        assertTrue(otpRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc(suspendedEmail, OtpPurpose.FORGOT_PASSWORD).isEmpty());
        assertTrue(otpRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc(unknownEmail, OtpPurpose.FORGOT_PASSWORD).isEmpty());
    }

    @Test
    void forgotPasswordUsesAuthoritativeIdentityEmailNotRoleSpecificEmail() throws Exception {
        String identityEmail = uniqueEmail("identity");
        String roleSpecificEmail = uniqueEmail("roleonly");

        User user = createUserWithRoles(identityEmail, uniqueMobile(), IdentityStatus.ACTIVE, true, UserRole.FARMER);
        RoleAccount roleAccount = roleAccountRepository.findByUserId(user.getId()).get(0);
        roleAccount.setEmail(roleSpecificEmail);
        roleAccountRepository.save(roleAccount);

        mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + roleSpecificEmail + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertTrue(otpRepository.findTopByDestinationAndPurposeOrderByCreatedAtDesc(roleSpecificEmail, OtpPurpose.FORGOT_PASSWORD).isEmpty());
    }

    @Test
    void recoveryOtpEnforcesResendCooldownAttemptLimitExpiryPurposeAndIdentityIsolation() throws Exception {
        String email = uniqueEmail("otphardening");
        String otherEmail = uniqueEmail("other");
        createUserWithRoles(email, uniqueMobile(), IdentityStatus.ACTIVE, true, UserRole.FARMER);
        createUserWithRoles(otherEmail, uniqueMobile(), IdentityStatus.ACTIVE, true, UserRole.FARMER);
        String ip = uniqueIp();

        // Resend cooldown enforced
        mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));

        // Purpose separation: FORGOT_PASSWORD OTP rejected on generic /api/auth/otp/verify
        mockMvc.perform(post("/api/auth/otp/verify")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"destination\":\"" + email + "\",\"otp\":\"" + DEMO_OTP + "\",\"purpose\":\"FORGOT_PASSWORD\"}"))
                .andExpect(status().isBadRequest());

        // Cross-identity isolation: email OTP rejected for otherEmail
        mockMvc.perform(post("/api/auth/forgot-password/verify-otp")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + otherEmail + "\",\"otp\":\"" + DEMO_OTP + "\"}"))
                .andExpect(status().isBadRequest());

        // Registration OTP cannot pass forgot-password/verify-otp
        String regEmail = uniqueEmail("regonly");
        createUserWithRoles(regEmail, uniqueMobile(), IdentityStatus.ACTIVE, true, UserRole.FARMER);
        mockMvc.perform(post("/api/auth/otp/send")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"destination\":\"" + regEmail + "\",\"purpose\":\"EMAIL_VERIFICATION\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/forgot-password/verify-otp")
                        .header("X-Forwarded-For", ip)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + regEmail + "\",\"otp\":\"" + DEMO_OTP + "\"}"))
                .andExpect(status().isBadRequest());

        // 5 wrong attempts invalidate the recovery OTP even if 6th attempt is correct
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/forgot-password/verify-otp")
                            .header("X-Forwarded-For", uniqueIp())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\",\"otp\":\"999999\"}"))
                    .andExpect(status().isBadRequest());
        }
        mockMvc.perform(post("/api/auth/forgot-password/verify-otp")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + DEMO_OTP + "\"}"))
                .andExpect(status().isBadRequest());

        // Expired OTP rejected
        OtpVerification expiredOtp = new OtpVerification();
        expiredOtp.setDestination(otherEmail);
        expiredOtp.setPurpose(OtpPurpose.FORGOT_PASSWORD);
        expiredOtp.setOtpHash(passwordEncoder.encode(DEMO_OTP));
        expiredOtp.setExpiresAt(Instant.now().minusSeconds(10));
        expiredOtp.setAttempts(0);
        expiredOtp.setUsed(false);
        otpRepository.saveAndFlush(expiredOtp);

        mockMvc.perform(post("/api/auth/forgot-password/verify-otp")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + otherEmail + "\",\"otp\":\"" + DEMO_OTP + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void concurrentVerifyOtpAllowsOnlyOneWinnerAndPreventsReplay() throws Exception {
        String email = uniqueEmail("concurrentotp");
        createUserWithRoles(email, uniqueMobile(), IdentityStatus.ACTIVE, true, UserRole.FARMER);

        mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Callable<Integer> verifyCall = () -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/auth/forgot-password/verify-otp")
                                .header("X-Forwarded-For", uniqueIp())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"email\":\"" + email + "\",\"otp\":\"" + DEMO_OTP + "\"}"))
                        .andReturn().getResponse().getStatus();
            };

            Future<Integer> f1 = pool.submit(verifyCall);
            Future<Integer> f2 = pool.submit(verifyCall);
            ready.await();
            start.countDown();

            int s1 = f1.get();
            int s2 = f2.get();
            assertTrue((s1 == 200 && s2 == 400) || (s1 == 400 && s2 == 200),
                    "Expected exactly one 200 and one 400, got: " + s1 + ", " + s2);
        }

        // Replay must also fail
        mockMvc.perform(post("/api/auth/forgot-password/verify-otp")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + DEMO_OTP + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void fullResetFlowRevokesAllRoleSessionsIncrementsTokenVersionClearsCookieAndWritesAuditLog() throws Exception {
        String email = uniqueEmail("multirole");
        User user = createUserWithRoles(email, uniqueMobile(), IdentityStatus.ACTIVE, true,
                UserRole.FARMER, UserRole.BUYER);
        List<RoleAccount> roles = roleAccountRepository.findByUserId(user.getId());
        RoleAccount farmerRole = roles.stream().filter(r -> r.getRole() == UserRole.FARMER).findFirst().orElseThrow();
        RoleAccount buyerRole = roles.stream().filter(r -> r.getRole() == UserRole.BUYER).findFirst().orElseThrow();

        // Log into FARMER and BUYER separately to obtain two active sessions (ACCESS JWT + Refresh Cookie each)
        MvcResult preAuthResult = mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\",\"password\":\"" + INITIAL_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresRoleSelection").value(true))
                .andReturn();
        String preAuthJwt = objectMapper.readTree(preAuthResult.getResponse().getContentAsString())
                .path("preAuthToken").asText();

        MvcResult farmerSelect = mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + preAuthJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + farmerRole.getId() + "}"))
                .andExpect(status().isOk())
                .andReturn();
        String farmerJwt = objectMapper.readTree(farmerSelect.getResponse().getContentAsString()).path("accessToken").asText();
        String farmerRefreshRaw = extractRefreshCookieValue(farmerSelect);

        MvcResult buyerSelect = mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + preAuthJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + buyerRole.getId() + "}"))
                .andExpect(status().isOk())
                .andReturn();
        String buyerJwt = objectMapper.readTree(buyerSelect.getResponse().getContentAsString()).path("accessToken").asText();
        String buyerRefreshRaw = extractRefreshCookieValue(buyerSelect);

        // Confirm both JWTs work before reset
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + farmerJwt))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + buyerJwt))
                .andExpect(status().isOk());

        // Request & verify recovery OTP
        mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email.toUpperCase() + "\"}"))
                .andExpect(status().isOk());

        MvcResult verifyOtpRes = mockMvc.perform(post("/api/auth/forgot-password/verify-otp")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"otp\":\"" + DEMO_OTP + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.resetToken").isNotEmpty())
                .andReturn();
        String resetToken = objectMapper.readTree(verifyOtpRes.getResponse().getContentAsString())
                .path("resetToken").asText();

        // DB stores only SHA-256 hash, never raw resetToken
        PasswordResetToken storedReset = passwordResetTokenRepository
                .findWithUserByTokenHash(refreshTokenService.sha256Hex(resetToken))
                .orElseThrow();
        assertNotEquals(resetToken, storedReset.getTokenHash());
        assertEquals(64, storedReset.getTokenHash().length());

        // Reject invalid tokens (ACCESS JWT, PRE_AUTH JWT, Refresh Token) and policy/mismatch errors
        for (String badToken : List.of(farmerJwt, preAuthJwt, farmerRefreshRaw, "tampered-reset-token")) {
            mockMvc.perform(post("/api/auth/reset-password")
                            .header("X-Forwarded-For", uniqueIp())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"resetToken\":\"" + badToken + "\",\"newPassword\":\"" + NEW_PASSWORD + "\",\"confirmPassword\":\"" + NEW_PASSWORD + "\"}"))
                    .andExpect(status().isBadRequest());
        }

        // Password confirmation mismatch & weak password rejected
        mockMvc.perform(post("/api/auth/reset-password")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"" + resetToken + "\",\"newPassword\":\"" + NEW_PASSWORD + "\",\"confirmPassword\":\"DifferentPass123\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/reset-password")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"" + resetToken + "\",\"newPassword\":\"password1234\",\"confirmPassword\":\"password1234\"}"))
                .andExpect(status().isBadRequest());

        // Concurrent reset-password: only 1 succeeds, 1 fails
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        MvcResult winnerResult;
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Callable<MvcResult> resetCall = () -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/auth/reset-password")
                                .header("X-Forwarded-For", uniqueIp())
                                .cookie(new Cookie("KISAN_REFRESH_TOKEN", farmerRefreshRaw))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"resetToken\":\"" + resetToken + "\",\"newPassword\":\"" + NEW_PASSWORD + "\",\"confirmPassword\":\"" + NEW_PASSWORD + "\"}"))
                        .andReturn();
            };

            Future<MvcResult> f1 = pool.submit(resetCall);
            Future<MvcResult> f2 = pool.submit(resetCall);
            ready.await();
            start.countDown();

            MvcResult r1 = f1.get();
            MvcResult r2 = f2.get();
            int s1 = r1.getResponse().getStatus();
            int s2 = r2.getResponse().getStatus();
            assertTrue((s1 == 200 && s2 == 400) || (s1 == 400 && s2 == 200),
                    "Expected exactly one 200 and one 400 on concurrent reset-password, got: " + s1 + ", " + s2);
            winnerResult = (s1 == 200) ? r1 : r2;
        }

        // Winning response clears KISAN_REFRESH_TOKEN cookie
        String setCookie = winnerResult.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie);
        assertTrue(setCookie.contains("KISAN_REFRESH_TOKEN=") && setCookie.contains("Max-Age=0"));

        // Reset token replay fails
        mockMvc.perform(post("/api/auth/reset-password")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"" + resetToken + "\",\"newPassword\":\"" + NEW_PASSWORD + "\",\"confirmPassword\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isBadRequest());

        // Both old ACCESS JWTs immediately invalidated via tokenVersion increment
        User reloaded = userRepository.findById(user.getId()).orElseThrow();
        assertEquals(1L, reloaded.getTokenVersion());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + farmerJwt))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + buyerJwt))
                .andExpect(status().isUnauthorized());

        // Both role refresh tokens revoked with PASSWORD_RESET
        assertEquals(0L, refreshTokenRepository.countByUserIdAndRevokedAtIsNull(user.getId()));
        RefreshToken rtFarmer = refreshTokenRepository.findByTokenHash(refreshTokenService.sha256Hex(farmerRefreshRaw)).orElseThrow();
        RefreshToken rtBuyer = refreshTokenRepository.findByTokenHash(refreshTokenService.sha256Hex(buyerRefreshRaw)).orElseThrow();
        assertEquals(RefreshTokenService.REASON_PASSWORD_RESET, rtFarmer.getRevocationReason());
        assertEquals(RefreshTokenService.REASON_PASSWORD_RESET, rtBuyer.getRevocationReason());

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", "http://localhost:3000")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", farmerRefreshRaw)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", "http://localhost:3000")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", buyerRefreshRaw)))
                .andExpect(status().isUnauthorized());

        // Old password fails; new password logs in and new tokenVersion JWT succeeds
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\",\"password\":\"" + INITIAL_PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized());

        MvcResult newLogin = mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\",\"password\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String newPreAuth = objectMapper.readTree(newLogin.getResponse().getContentAsString()).path("preAuthToken").asText();
        MvcResult newSelect = mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + newPreAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + farmerRole.getId() + "}"))
                .andExpect(status().isOk())
                .andReturn();
        String newFarmerJwt = objectMapper.readTree(newSelect.getResponse().getContentAsString()).path("accessToken").asText();
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + newFarmerJwt))
                .andExpect(status().isOk());

        // AuditLog recorded without exposing resetToken or passwords
        List<AuditLog> audits = auditLogRepository.findAll().stream()
                .filter(a -> "PASSWORD_RESET_COMPLETED".equals(a.getAction())
                        && a.getActorUser() != null
                        && a.getActorUser().getId().equals(user.getId()))
                .toList();
        assertFalse(audits.isEmpty());
        assertFalse(audits.get(0).getMetadataJson().contains(resetToken));
    }

    @Test
    void expiredResetTokenIsRejected() throws Exception {
        String email = uniqueEmail("expiredreset");
        User user = createUserWithRoles(email, uniqueMobile(), IdentityStatus.ACTIVE, true, UserRole.FARMER);

        String rawToken = refreshTokenService.generateOpaqueToken();
        PasswordResetToken expired = new PasswordResetToken();
        expired.setUser(user);
        expired.setPurpose(OtpPurpose.FORGOT_PASSWORD);
        expired.setTokenHash(refreshTokenService.sha256Hex(rawToken));
        expired.setExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
        passwordResetTokenRepository.saveAndFlush(expired);

        mockMvc.perform(post("/api/auth/reset-password")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resetToken\":\"" + rawToken + "\",\"newPassword\":\"" + NEW_PASSWORD + "\",\"confirmPassword\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid or expired")));
    }

    @Test
    void forgotPasswordAndLoginFailureRateLimitsTriggerHttp429WithRetryAfterAndHashedBuckets() throws Exception {
        String email = uniqueEmail("ratelimit");
        createUserWithRoles(email, uniqueMobile(), IdentityStatus.ACTIVE, true, UserRole.FARMER);

        // Exceed forgot-password max per email per hour (default = 5)
        // Use synthetic unknown email to isolate per-email window from OTP 60s resend cooldown
        String floodEmail = uniqueEmail("flood");
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/forgot-password")
                            .header("X-Forwarded-For", uniqueIp())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + floodEmail + "\"}"))
                    .andExpect(status().isOk());
        }
        mockMvc.perform(post("/api/auth/forgot-password")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + floodEmail + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));

        // Exceed login max failures per identifier (default = 8)
        for (int i = 0; i < 8; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .header("X-Forwarded-For", uniqueIp())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"identifier\":\"" + email + "\",\"password\":\"WrongPassword123\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .header("X-Forwarded-For", uniqueIp())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\",\"password\":\"" + INITIAL_PASSWORD + "\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));

        // Confirm raw email is never stored in rate_limit_buckets
        List<RateLimitBucket> buckets = rateLimitRepository.findAll();
        assertFalse(buckets.isEmpty());
        for (RateLimitBucket b : buckets) {
            assertFalse(b.getBucketKey().contains(floodEmail));
            assertFalse(b.getBucketKey().contains(email));
        }
    }

    @Test
    void registrationAlsoEnforces12CharAnd72BytePasswordPolicy() throws Exception {
        String email = uniqueEmail("regpolicy");
        String mobile = uniqueMobile();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Policy Farmer\",\"mobileNumber\":\"" + mobile + "\",\"email\":\"" + email + "\",\"password\":\"ShortPass11\",\"role\":\"FARMER\"}"))
                .andExpect(status().isBadRequest());

        String seventyThreeBytes = "a".repeat(73);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Policy Farmer\",\"mobileNumber\":\"" + mobile + "\",\"email\":\"" + email + "\",\"password\":\"" + seventyThreeBytes + "\",\"role\":\"FARMER\"}"))
                .andExpect(status().isBadRequest());
    }

    private User createUserWithRoles(
            String email,
            String mobile,
            IdentityStatus status,
            boolean emailVerified,
            UserRole... roles
    ) {
        User user = new User();
        user.setFullName("Recovery Test User");
        user.setMobileNumber(mobile);
        user.setEmail(email);
        user.setEmailVerified(emailVerified);
        user.setMobileVerified(false);
        user.setPasswordHash(passwordEncoder.encode(INITIAL_PASSWORD));
        user.setIdentityStatus(status);
        user = userRepository.saveAndFlush(user);

        for (UserRole role : roles) {
            RoleAccount ra = new RoleAccount();
            ra.setUser(user);
            ra.setRole(role);
            ra.setRoleStatus(RoleStatus.ACTIVE);
            ra.setProfileCompleted(true);
            ra.setEmailVerified(emailVerified);
            roleAccountRepository.saveAndFlush(ra);
        }
        return user;
    }

    private String extractRefreshCookieValue(MvcResult result) {
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie);
        String prefix = "KISAN_REFRESH_TOKEN=";
        int start = setCookie.indexOf(prefix);
        assertTrue(start >= 0, "Refresh cookie missing in Set-Cookie: " + setCookie);
        int end = setCookie.indexOf(';', start);
        return end > start ? setCookie.substring(start + prefix.length(), end)
                : setCookie.substring(start + prefix.length());
    }

    private String uniqueEmail(String prefix) {
        return prefix + "_" + counter.getAndIncrement() + "_" + System.nanoTime() + "@example.com";
    }

    private String uniqueMobile() {
        long suffix = 9000000000L + (Math.abs(System.nanoTime()) % 900000000L);
        return "+91" + suffix;
    }

    private String uniqueIp() {
        int n = counter.getAndIncrement() % 200 + 10;
        return "198.51.100." + n;
    }
}
