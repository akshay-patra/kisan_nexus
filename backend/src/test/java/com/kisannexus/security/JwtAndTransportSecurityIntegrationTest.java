package com.kisannexus.security;

import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.users.RoleAccount;
import com.kisannexus.users.RoleAccountRepository;
import com.kisannexus.users.User;
import com.kisannexus.users.UserRepository;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.security.refresh.allowed-origins=https://kisan-nexus.vercel.app/,http://localhost:3000/"
})
@Transactional
class JwtAndTransportSecurityIntegrationTest {

    private static final AtomicLong SEQ = new AtomicLong(9500000000L);

    @Autowired private WebApplicationContext context;
    @Autowired private JwtService jwtService;
    @Autowired private JwtProperties jwtProperties;
    @Autowired private RefreshProperties refreshProperties;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleAccountRepository roleAccountRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private MockMvc mockMvc;
    private User user;
    private RoleAccount roleAccount;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();

        long n = SEQ.incrementAndGet();
        user = new User();
        user.setFullName("JWT Test Farmer");
        user.setMobileNumber("+91" + n);
        user.setEmail("jwttest." + n + "@example.com");
        user.setEmailVerified(true);
        user.setMobileVerified(false);
        user.setPasswordHash(passwordEncoder.encode("StrongPass1234"));
        user.setIdentityStatus(IdentityStatus.ACTIVE);
        user = userRepository.saveAndFlush(user);

        roleAccount = new RoleAccount();
        roleAccount.setUser(user);
        roleAccount.setRole(UserRole.FARMER);
        roleAccount.setRoleStatus(RoleStatus.ACTIVE);
        roleAccount.setEmailVerified(true);
        roleAccount = roleAccountRepository.saveAndFlush(roleAccount);
    }

    @Test
    void tokenTtlAndCookieSecurityDefaultsMatchSpecification() {
        assertEquals(900_000L, jwtProperties.getAccessExpirationMs()); // 15 min
        assertEquals(300_000L, jwtProperties.getPreAuthExpirationMs()); // 5 min
        assertEquals("kisan-nexus", jwtProperties.getIssuer());

        assertEquals(1_209_600_000L, refreshProperties.getRollingExpirationMs()); // 14 days
        assertEquals(2_592_000_000L, refreshProperties.getAbsoluteExpirationMs()); // 30 days
        assertTrue(refreshProperties.isCookieSecure());
        assertEquals("Lax", refreshProperties.getCookieSameSite());
        assertEquals("/api/auth", refreshProperties.getCookiePath());
        assertEquals("KISAN_REFRESH_TOKEN", refreshProperties.getCookieName());
        assertTrue(refreshProperties.isRequireCustomCsrfHeader());
    }

    @Test
    void healthEndpointIsPublicAndDoesNotLeakSensitiveMetadata() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").doesNotExist())
                .andExpect(jsonPath("$.secret").doesNotExist());
    }

    @Test
    void corsNormalizesTrailingSlashOriginsAndBlocksUntrustedOrigins() throws Exception {
        mockMvc.perform(options("/api/auth/refresh")
                        .header("Origin", "https://kisan-nexus.vercel.app")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "X-Requested-With"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://kisan-nexus.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "https://malicious-site.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsUnsignedAlgNoneWrongIssuerWrongKeyExpiredAndMalformedJwts() throws Exception {
        // 1. Unsigned alg=none JWT
        String headerNone = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        long exp = Instant.now().plusSeconds(300).getEpochSecond();
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"sub\":\"" + user.getId() + "\",\"userId\":" + user.getId()
                        + ",\"roleAccountId\":" + roleAccount.getId()
                        + ",\"activeRole\":\"FARMER\",\"tokenType\":\"ACCESS\",\"tokenVersion\":0,\"iss\":\"kisan-nexus\",\"exp\":" + exp + "}")
                        .getBytes(StandardCharsets.UTF_8));
        String algNoneJwt = headerNone + "." + payload + ".";

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + algNoneJwt))
                .andExpect(status().isUnauthorized());

        // 2. Wrong issuer JWT (signed with same key)
        SecretKey realKey = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
        Instant now = Instant.now();
        String wrongIssuerJwt = Jwts.builder()
                .issuer("evil-issuer")
                .subject(String.valueOf(user.getId()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(300)))
                .claim("userId", user.getId())
                .claim("roleAccountId", roleAccount.getId())
                .claim("activeRole", "FARMER")
                .claim("tokenType", "ACCESS")
                .claim("tokenVersion", 0L)
                .claim("authorities", List.of("ROLE_FARMER"))
                .signWith(realKey, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongIssuerJwt))
                .andExpect(status().isUnauthorized());

        // 3. Signed with different key
        SecretKey attackerKey = Keys.hmacShaKeyFor("attacker-unknown-secret-key-at-least-32-bytes-long".getBytes(StandardCharsets.UTF_8));
        String wrongSigJwt = Jwts.builder()
                .issuer(jwtProperties.getIssuer())
                .subject(String.valueOf(user.getId()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(300)))
                .claim("userId", user.getId())
                .claim("roleAccountId", roleAccount.getId())
                .claim("activeRole", "FARMER")
                .claim("tokenType", "ACCESS")
                .claim("tokenVersion", 0L)
                .signWith(attackerKey, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + wrongSigJwt))
                .andExpect(status().isUnauthorized());

        // 4. Expired ACCESS JWT
        String expiredJwt = Jwts.builder()
                .issuer(jwtProperties.getIssuer())
                .subject(String.valueOf(user.getId()))
                .issuedAt(Date.from(now.minusSeconds(1200)))
                .expiration(Date.from(now.minusSeconds(60)))
                .claim("userId", user.getId())
                .claim("roleAccountId", roleAccount.getId())
                .claim("activeRole", "FARMER")
                .claim("tokenType", "ACCESS")
                .claim("tokenVersion", 0L)
                .signWith(realKey, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredJwt))
                .andExpect(status().isUnauthorized());

        // 5. Malformed / blank Bearer
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer "))
                .andExpect(status().isUnauthorized());

        // 6. Valid ACCESS JWT succeeds
        String validJwt = jwtService.generateAccessToken(
                user.getId(), roleAccount.getId(), "FARMER", 0L, List.of("ROLE_FARMER"));
        mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + validJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(user.getId()));
    }
}
