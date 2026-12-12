package com.kisannexus.authentication;

import com.kisannexus.audit.AuditLogRepository;
import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.security.JwtProperties;
import com.kisannexus.security.JwtService;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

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
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
class RefreshTokenLifecycleIntegrationTest {

    private static final String TRUSTED_ORIGIN = "http://localhost:3000";
    private static final AtomicLong SEQ = new AtomicLong(9700000000L);

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleAccountRepository roleAccountRepository;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();
    }

    private User persistUser(String prefix, IdentityStatus status) {
        long n = SEQ.incrementAndGet();
        User user = new User();
        user.setFullName(prefix + " User");
        user.setMobileNumber("+91" + n);
        user.setEmail((prefix + "." + n + "@example.com").toLowerCase());
        user.setEmailVerified(true);
        user.setMobileVerified(false);
        user.setPasswordHash(passwordEncoder.encode("StrongPass@123"));
        user.setIdentityStatus(status);
        return userRepository.saveAndFlush(user);
    }

    private RoleAccount persistRole(User user, UserRole role, RoleStatus status) {
        RoleAccount roleAccount = new RoleAccount();
        roleAccount.setUser(user);
        roleAccount.setRole(role);
        roleAccount.setEmail(user.getEmail());
        roleAccount.setEmailVerified(true);
        roleAccount.setRoleStatus(status);
        return roleAccountRepository.saveAndFlush(roleAccount);
    }

    private String extractRawCookieValue(MvcResult result) {
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie, "Expected Set-Cookie header");
        String prefix = "KISAN_REFRESH_TOKEN=";
        int start = setCookie.indexOf(prefix);
        assertTrue(start >= 0, "Expected KISAN_REFRESH_TOKEN cookie in: " + setCookie);
        int valueStart = start + prefix.length();
        int semi = setCookie.indexOf(';', valueStart);
        return semi >= 0 ? setCookie.substring(valueStart, semi) : setCookie.substring(valueStart);
    }

    // -------------------------------------------------------------------------
    // Login & Role Selection Cookie Issuance
    // -------------------------------------------------------------------------

    @Test
    void singleRoleLoginSetsSecureHttpOnlyCookieAndPersistsOnlyHash() throws Exception {
        User user = persistUser("single", IdentityStatus.ACTIVE);
        persistRole(user, UserRole.FARMER, RoleStatus.ACTIVE);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + user.getEmail() + "\",\"password\":\"StrongPass@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();

        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(setCookie);
        assertTrue(setCookie.contains("HttpOnly"));
        assertTrue(setCookie.contains("Secure"));
        assertTrue(setCookie.contains("SameSite=Lax"));
        assertTrue(setCookie.contains("Path=/api/auth"));
        assertFalse(setCookie.contains("Domain="));

        String rawToken = extractRawCookieValue(result);
        assertTrue(refreshTokenService.isWellFormedOpaqueToken(rawToken));
        assertFalse(result.getResponse().getContentAsString().contains(rawToken));

        String hash = refreshTokenService.sha256Hex(rawToken);
        RefreshToken saved = refreshTokenRepository.findByTokenHash(hash).orElseThrow();
        assertNotEquals(rawToken, saved.getTokenHash());
        assertEquals(user.getId(), saved.getUser().getId());
        assertNotNull(saved.getAbsoluteExpiresAt());
        assertTrue(saved.getAbsoluteExpiresAt().isAfter(saved.getExpiresAt()));

        // Failed login never creates a refresh session or cookie
        long beforeCount = refreshTokenRepository.countByUserIdAndRevokedAtIsNull(user.getId());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + user.getEmail() + "\",\"password\":\"WrongPass\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
        assertEquals(beforeCount, refreshTokenRepository.countByUserIdAndRevokedAtIsNull(user.getId()));
    }

    @Test
    void multiRoleLoginIssuesNoCookieThenRoleSelectIssuesRoleBoundRefreshSession() throws Exception {
        User user = persistUser("multi", IdentityStatus.ACTIVE);
        RoleAccount farmer = persistRole(user, UserRole.FARMER, RoleStatus.ACTIVE);
        RoleAccount buyer = persistRole(user, UserRole.BUYER, RoleStatus.ACTIVE);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + user.getEmail() + "\",\"password\":\"StrongPass@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresRoleSelection").value(true))
                .andExpect(jsonPath("$.preAuthToken").isNotEmpty())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andReturn();

        assertEquals(0, refreshTokenRepository.countByUserIdAndRevokedAtIsNull(user.getId()));

        String preAuthToken = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .get("preAuthToken").asString();

        MvcResult selectResult = mockMvc.perform(post("/api/auth/role/select")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + preAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + buyer.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.selectedRole.roleAccountId").value(buyer.getId()))
                .andReturn();

        String rawRefresh = extractRawCookieValue(selectResult);
        RefreshToken persisted = refreshTokenRepository.findByTokenHash(refreshTokenService.sha256Hex(rawRefresh))
                .orElseThrow();
        assertEquals(buyer.getId(), persisted.getRoleAccount().getId());
        assertNotEquals(farmer.getId(), persisted.getRoleAccount().getId());
    }

    // -------------------------------------------------------------------------
    // Refresh Rotation, Role Preservation & Replay Detection
    // -------------------------------------------------------------------------

    @Test
    void refreshRotatesTokenPreservesRoleAndWorksWithExpiredAccessHeader() throws Exception {
        User user = persistUser("rotate", IdentityStatus.ACTIVE);
        RoleAccount farmer = persistRole(user, UserRole.FARMER, RoleStatus.ACTIVE);
        persistRole(user, UserRole.BUYER, RoleStatus.ACTIVE);

        RefreshTokenService.IssuedRefreshToken issued = transactionTemplate.execute(
                status -> refreshTokenService.issueSessionToken(user, farmer)
        );
        assertNotNull(issued);

        // Even with an expired ACCESS JWT in Authorization header, refresh must succeed via HttpOnly cookie
        SecretKey key = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
        Instant past = Instant.now().minusSeconds(60);
        String expiredAccess = Jwts.builder()
                .issuer(jwtProperties.getIssuer())
                .subject(String.valueOf(user.getId()))
                .issuedAt(Date.from(past.minusSeconds(900)))
                .expiration(Date.from(past))
                .claim("userId", user.getId())
                .claim("roleAccountId", farmer.getId())
                .claim("activeRole", "FARMER")
                .claim("tokenType", "ACCESS")
                .claim("authorities", List.of("ROLE_FARMER"))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        MvcResult refreshRes = mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredAccess)
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", issued.rawToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.selectedRole.roleAccountId").value(farmer.getId()))
                .andExpect(jsonPath("$.selectedRole.role").value("FARMER"))
                .andReturn();

        String rotatedRaw = extractRawCookieValue(refreshRes);
        assertNotEquals(issued.rawToken(), rotatedRaw);

        JsonNode json = objectMapper.readTree(refreshRes.getResponse().getContentAsString());
        var newPrincipal = jwtService.parseAndValidate(json.get("accessToken").asString());
        assertEquals(user.getId(), newPrincipal.userId());
        assertEquals(farmer.getId(), newPrincipal.roleAccountId());
        assertEquals("FARMER", newPrincipal.activeRole());

        RefreshToken oldEntity = refreshTokenRepository.findByTokenHash(refreshTokenService.sha256Hex(issued.rawToken()))
                .orElseThrow();
        RefreshToken newEntity = refreshTokenRepository.findByTokenHash(refreshTokenService.sha256Hex(rotatedRaw))
                .orElseThrow();
        assertNotNull(oldEntity.getRevokedAt());
        assertEquals(RefreshTokenService.REASON_ROTATED, oldEntity.getRevocationReason());
        assertEquals(newEntity.getId(), oldEntity.getReplacedBy().getId());
        assertEquals(oldEntity.getTokenFamilyId(), newEntity.getTokenFamilyId());
        assertNull(newEntity.getRevokedAt());
    }

    @Test
    void reuseDetectionRevokesEntireFamilyWhileKeepingUnrelatedSessionActive() throws Exception {
        User user = persistUser("reuse", IdentityStatus.ACTIVE);
        RoleAccount farmer = persistRole(user, UserRole.FARMER, RoleStatus.ACTIVE);
        RoleAccount buyer = persistRole(user, UserRole.BUYER, RoleStatus.ACTIVE);

        var sessionA = transactionTemplate.execute(s -> refreshTokenService.issueSessionToken(user, farmer));
        var unrelatedSessionB = transactionTemplate.execute(s -> refreshTokenService.issueSessionToken(user, buyer));
        assertNotNull(sessionA);
        assertNotNull(unrelatedSessionB);

        // Legitimate refresh on Session A: A1 -> A2
        MvcResult firstRefresh = mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", sessionA.rawToken())))
                .andExpect(status().isOk())
                .andReturn();
        String tokenA2 = extractRawCookieValue(firstRefresh);

        long auditBefore = auditLogRepository.count();

        // Attacker replays already-consumed A1
        MvcResult replayAttempt = mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", sessionA.rawToken())))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertTrue(replayAttempt.getResponse().getHeader(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));

        // Entire family A is revoked (including A2!), audit event recorded
        assertEquals(0, refreshTokenRepository.countByTokenFamilyIdAndRevokedAtIsNull(sessionA.tokenFamilyId()));
        assertTrue(auditLogRepository.count() > auditBefore);

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", tokenA2)))
                .andExpect(status().isUnauthorized());

        // Unrelated session B for the same user MUST remain active and usable
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", unrelatedSessionB.rawToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedRole.role").value("BUYER"));
    }

    @Test
    void concurrentRefreshRequestsNeverAllowTwoSuccessfulRotations() throws Exception {
        User user = persistUser("concurrent", IdentityStatus.ACTIVE);
        RoleAccount farmer = persistRole(user, UserRole.FARMER, RoleStatus.ACTIVE);

        var session = transactionTemplate.execute(s -> refreshTokenService.issueSessionToken(user, farmer));
        assertNotNull(session);

        int threads = 2;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Callable<Integer>> callables = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            callables.add(() -> {
                ready.countDown();
                start.await();
                return mockMvc.perform(post("/api/auth/refresh")
                                .header("Origin", TRUSTED_ORIGIN)
                                .header("X-Requested-With", "XMLHttpRequest")
                                .cookie(new Cookie("KISAN_REFRESH_TOKEN", session.rawToken())))
                        .andReturn()
                        .getResponse()
                        .getStatus();
            });
        }

        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> c : callables) {
            futures.add(executor.submit(c));
        }
        ready.await();
        start.countDown();

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> f : futures) {
            statuses.add(f.get());
        }
        executor.shutdown();

        long okCount = statuses.stream().filter(code -> code == 200).count();
        long unauthCount = statuses.stream().filter(code -> code == 401).count();

        assertTrue(okCount <= 1, "At most one concurrent refresh may succeed, got statuses=" + statuses);
        assertEquals(threads, okCount + unauthCount);

        List<RefreshToken> chain = refreshTokenRepository.findByTokenFamilyIdOrderByIdAsc(session.tokenFamilyId());
        assertTrue(chain.size() <= 2, "Never allow two replacement tokens from a single token: chainSize=" + chain.size());
    }

    // -------------------------------------------------------------------------
    // Expiration, Absolute Lifetime, Inactive User/Role Rejections
    // -------------------------------------------------------------------------

    @Test
    void refreshRejectsMissingUnknownExpiredAndAbsoluteExpiredTokens() throws Exception {
        User user = persistUser("expiry", IdentityStatus.ACTIVE);
        RoleAccount farmer = persistRole(user, UserRole.FARMER, RoleStatus.ACTIVE);

        // Missing cookie -> 401 + clear cookie
        MvcResult missingRes = mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized())
                .andReturn();
        assertTrue(missingRes.getResponse().getHeader(HttpHeaders.SET_COOKIE).contains("Max-Age=0"));

        // Unknown cookie -> 401
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", refreshTokenService.generateOpaqueToken())))
                .andExpect(status().isUnauthorized());

        // Expired rolling token -> 401, does NOT log false reuse theft
        long auditBefore = auditLogRepository.count();
        String expiredRollingRaw = refreshTokenService.generateOpaqueToken();
        transactionTemplate.executeWithoutResult(s -> {
            RefreshToken rt = new RefreshToken();
            rt.setUser(user);
            rt.setRoleAccount(farmer);
            rt.setTokenFamilyId(java.util.UUID.randomUUID());
            rt.setTokenHash(refreshTokenService.sha256Hex(expiredRollingRaw));
            rt.setExpiresAt(Instant.now().minus(5, ChronoUnit.MINUTES));
            rt.setAbsoluteExpiresAt(Instant.now().plus(20, ChronoUnit.DAYS));
            refreshTokenRepository.saveAndFlush(rt);
        });
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", expiredRollingRaw)))
                .andExpect(status().isUnauthorized());
        assertEquals(auditBefore, auditLogRepository.count());

        // Absolute session ceiling: rotation must cap next expiresAt to absoluteExpiresAt
        String nearAbsRaw = refreshTokenService.generateOpaqueToken();
        Instant absCap = Instant.now().plus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        transactionTemplate.executeWithoutResult(s -> {
            RefreshToken rt = new RefreshToken();
            rt.setUser(user);
            rt.setRoleAccount(farmer);
            rt.setTokenFamilyId(java.util.UUID.randomUUID());
            rt.setTokenHash(refreshTokenService.sha256Hex(nearAbsRaw));
            rt.setExpiresAt(Instant.now().plus(2, ChronoUnit.DAYS));
            rt.setAbsoluteExpiresAt(absCap);
            refreshTokenRepository.saveAndFlush(rt);
        });
        MvcResult cappedRes = mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", nearAbsRaw)))
                .andExpect(status().isOk())
                .andReturn();
        String cappedNewRaw = extractRawCookieValue(cappedRes);
        RefreshToken cappedEntity = refreshTokenRepository.findByTokenHash(refreshTokenService.sha256Hex(cappedNewRaw))
                .orElseThrow();
        assertFalse(cappedEntity.getExpiresAt().isAfter(absCap));

        // Expired absoluteExpiresAt -> 401
        String pastAbsRaw = refreshTokenService.generateOpaqueToken();
        transactionTemplate.executeWithoutResult(s -> {
            RefreshToken rt = new RefreshToken();
            rt.setUser(user);
            rt.setRoleAccount(farmer);
            rt.setTokenFamilyId(java.util.UUID.randomUUID());
            rt.setTokenHash(refreshTokenService.sha256Hex(pastAbsRaw));
            rt.setExpiresAt(Instant.now().plus(1, ChronoUnit.DAYS));
            rt.setAbsoluteExpiresAt(Instant.now().minus(1, ChronoUnit.MINUTES));
            refreshTokenRepository.saveAndFlush(rt);
        });
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", pastAbsRaw)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRejectsSuspendedUserAndInactiveRoleAccount() throws Exception {
        User suspendedUser = persistUser("suspuser", IdentityStatus.ACTIVE);
        RoleAccount activeRole = persistRole(suspendedUser, UserRole.FARMER, RoleStatus.ACTIVE);
        var userSession = transactionTemplate.execute(s -> refreshTokenService.issueSessionToken(suspendedUser, activeRole));
        transactionTemplate.executeWithoutResult(s -> {
            User reloaded = userRepository.findById(suspendedUser.getId()).orElseThrow();
            reloaded.setIdentityStatus(IdentityStatus.SUSPENDED);
            userRepository.saveAndFlush(reloaded);
        });

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", userSession.rawToken())))
                .andExpect(status().isForbidden());

        User activeUser = persistUser("inactiverole", IdentityStatus.ACTIVE);
        RoleAccount buyerRole = persistRole(activeUser, UserRole.BUYER, RoleStatus.ACTIVE);
        var roleSession = transactionTemplate.execute(s -> refreshTokenService.issueSessionToken(activeUser, buyerRole));
        transactionTemplate.executeWithoutResult(s -> {
            RoleAccount reloaded = roleAccountRepository.findById(buyerRole.getId()).orElseThrow();
            reloaded.setRoleStatus(RoleStatus.INACTIVE);
            roleAccountRepository.saveAndFlush(reloaded);
        });

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", roleSession.rawToken())))
                .andExpect(status().isForbidden());
    }

    // -------------------------------------------------------------------------
    // Logout, Idempotency & CSRF/Origin Protection
    // -------------------------------------------------------------------------

    @Test
    void logoutRevokesSessionClearsCookieIsIdempotentAndBlocksForeignRevocation() throws Exception {
        User userA = persistUser("logoutA", IdentityStatus.ACTIVE);
        RoleAccount roleA = persistRole(userA, UserRole.FARMER, RoleStatus.ACTIVE);
        User userB = persistUser("logoutB", IdentityStatus.ACTIVE);
        RoleAccount roleB = persistRole(userB, UserRole.BUYER, RoleStatus.ACTIVE);

        var sessionA = transactionTemplate.execute(s -> refreshTokenService.issueSessionToken(userA, roleA));
        var sessionB = transactionTemplate.execute(s -> refreshTokenService.issueSessionToken(userB, roleB));
        String accessTokenB = jwtService.generateAccessToken(
                userB.getId(), roleB.getId(), "BUYER", List.of("ROLE_BUYER"));

        // User B with valid ACCESS token cannot log out User A's cookie -> 403
        mockMvc.perform(post("/api/auth/logout")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenB)
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", sessionA.rawToken())))
                .andExpect(status().isForbidden());
        assertEquals(1, refreshTokenRepository.countByTokenFamilyIdAndRevokedAtIsNull(sessionA.tokenFamilyId()));

        // Legitimate logout revokes session A and clears cookie
        MvcResult logoutRes = mockMvc.perform(post("/api/auth/logout")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", sessionA.rawToken())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged out successfully"))
                .andReturn();

        String clearedCookie = logoutRes.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertNotNull(clearedCookie);
        assertTrue(clearedCookie.contains("Max-Age=0"));
        assertTrue(clearedCookie.contains("Path=/api/auth"));
        assertTrue(clearedCookie.contains("HttpOnly"));
        assertTrue(clearedCookie.contains("Secure"));
        assertTrue(clearedCookie.contains("SameSite=Lax"));
        assertEquals(0, refreshTokenRepository.countByTokenFamilyIdAndRevokedAtIsNull(sessionA.tokenFamilyId()));

        // Repeated logout without cookie is safe & idempotent
        mockMvc.perform(post("/api/auth/logout")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isOk());

        // Logged-out refresh token cannot issue new access token
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", sessionA.rawToken())))
                .andExpect(status().isUnauthorized());

        // User B's session remains untouched
        assertEquals(1, refreshTokenRepository.countByTokenFamilyIdAndRevokedAtIsNull(sessionB.tokenFamilyId()));
    }

    @Test
    void cookieEndpointsEnforceTrustedOriginCsrfHeaderAndCorsAllowlist() throws Exception {
        User user = persistUser("csrf", IdentityStatus.ACTIVE);
        RoleAccount role = persistRole(user, UserRole.FARMER, RoleStatus.ACTIVE);
        var session = transactionTemplate.execute(s -> refreshTokenService.issueSessionToken(user, role));

        // Untrusted Origin -> 403
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", "https://evil.attacker.com")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", session.rawToken())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/logout")
                        .header("Origin", "https://evil.attacker.com")
                        .header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isForbidden());

        // Missing Origin and Referer -> 403
        mockMvc.perform(post("/api/auth/refresh")
                        .header("X-Requested-With", "XMLHttpRequest")
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", session.rawToken())))
                .andExpect(status().isForbidden());

        // Trusted Origin WITHOUT X-Requested-With CSRF header -> 403
        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .cookie(new Cookie("KISAN_REFRESH_TOKEN", session.rawToken())))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/auth/logout")
                        .header("Origin", TRUSTED_ORIGIN))
                .andExpect(status().isForbidden());

        // CORS preflight allows configured origin with credentials, rejects untrusted origin
        mockMvc.perform(options("/api/auth/refresh")
                        .header("Origin", TRUSTED_ORIGIN)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "X-Requested-With"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", TRUSTED_ORIGIN))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mockMvc.perform(options("/api/auth/refresh")
                        .header("Origin", "https://evil.attacker.com")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());

        // PRE_AUTH token on protected /api/auth/me remains unauthorized
        String preAuth = jwtService.generatePreAuthToken(user.getId());
        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + preAuth))
                .andExpect(status().isUnauthorized());
    }
}
