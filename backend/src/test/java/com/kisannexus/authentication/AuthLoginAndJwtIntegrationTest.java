package com.kisannexus.authentication;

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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AuthLoginAndJwtIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleAccountRepository roleAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(this.context)
                .apply(springSecurity())
                .build();
    }

    private User createUser(String fullName, String mobile, String email, String rawPassword, IdentityStatus status) {
        User user = new User();
        user.setFullName(fullName);
        user.setMobileNumber(mobile);
        user.setMobileVerified(false);
        user.setEmail(email);
        user.setEmailVerified(true);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setIdentityStatus(status);
        return userRepository.saveAndFlush(user);
    }

    private RoleAccount createRoleAccount(User user, UserRole role, RoleStatus status) {
        RoleAccount roleAccount = new RoleAccount();
        roleAccount.setUser(user);
        roleAccount.setRole(role);
        roleAccount.setEmail(user.getEmail());
        roleAccount.setEmailVerified(true);
        roleAccount.setRoleStatus(status);
        return roleAccountRepository.saveAndFlush(roleAccount);
    }

    // -------------------------------------------------------------------------
    // Login tests
    // -------------------------------------------------------------------------

    @Test
    void loginWithEmailAndPasswordSucceedsForSingleRole() throws Exception {
        User user = createUser("Asha Farmer", "+919876500001", "asha.farmer@example.com", "StrongPass@1", IdentityStatus.ACTIVE);
        RoleAccount farmerRole = createRoleAccount(user, UserRole.FARMER, RoleStatus.ACTIVE);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "  ASHA.FARMER@example.com  ",
                                    "password": "StrongPass@1"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.preAuthToken").value(nullValue()))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.requiresRoleSelection").value(false))
                .andExpect(jsonPath("$.email").value("asha.farmer@example.com"))
                .andExpect(jsonPath("$.selectedRole.roleAccountId").value(farmerRole.getId()))
                .andExpect(jsonPath("$.selectedRole.role").value("FARMER"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        var principal = jwtService.parseAndValidate(body.get("accessToken").asString());
        assertEquals(user.getId(), principal.userId());
        assertEquals(farmerRole.getId(), principal.roleAccountId());
        assertEquals("FARMER", principal.activeRole());
    }

    @Test
    void loginWithMobileAndPasswordSucceedsEvenWhenMobileVerifiedIsFalse() throws Exception {
        User user = createUser("Ramesh Buyer", "+919876500002", "ramesh.buyer@example.com", "StrongPass@2", IdentityStatus.ACTIVE);
        assertFalse(Boolean.TRUE.equals(user.getMobileVerified()));
        RoleAccount buyerRole = createRoleAccount(user, UserRole.BUYER, RoleStatus.ACTIVE);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "9876500002",
                                    "password": "StrongPass@2"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.requiresRoleSelection").value(false))
                .andExpect(jsonPath("$.selectedRole.roleAccountId").value(buyerRole.getId()))
                .andExpect(jsonPath("$.selectedRole.role").value("BUYER"));
    }

    @Test
    void loginWithWrongPasswordReturnsUniform401WithoutToken() throws Exception {
        User user = createUser("Kiran Farmer", "+919876500003", "kiran.farmer@example.com", "CorrectPass@3", IdentityStatus.ACTIVE);
        createRoleAccount(user, UserRole.FARMER, RoleStatus.ACTIVE);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "kiran.farmer@example.com",
                                    "password": "WrongPassword"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials"))
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.preAuthToken").doesNotExist());
    }

    @Test
    void loginWithUnknownIdentifierReturnsSameUniform401WithoutToken() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "nobody@example.com",
                                    "password": "SomePassword"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid credentials"))
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.preAuthToken").doesNotExist());
    }

    @Test
    void loginValidationRejectsEmptyIdentifierAndEmptyPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "  ",
                                    "password": "Password123"
                                }
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "user@example.com",
                                    "password": ""
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginRejectsDeactivatedAndSuspendedAccountsWith403AndNoToken() throws Exception {
        User deactivated = createUser("Deactivated User", "+919876500004", "deactivated@example.com", "StrongPass@4", IdentityStatus.DEACTIVATED);
        createRoleAccount(deactivated, UserRole.FARMER, RoleStatus.ACTIVE);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "deactivated@example.com",
                                    "password": "StrongPass@4"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.preAuthToken").doesNotExist());

        User suspended = createUser("Suspended User", "+919876500005", "suspended@example.com", "StrongPass@5", IdentityStatus.SUSPENDED);
        createRoleAccount(suspended, UserRole.BUYER, RoleStatus.ACTIVE);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "suspended@example.com",
                                    "password": "StrongPass@5"
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.accessToken").doesNotExist())
                .andExpect(jsonPath("$.preAuthToken").doesNotExist());
    }

    // -------------------------------------------------------------------------
    // Multi-role & Role selection tests
    // -------------------------------------------------------------------------

    @Test
    void multiRoleLoginIssuesPreAuthTokenThenRoleSelectIssuesScopedAccessToken() throws Exception {
        User multiUser = createUser("Multi Role", "+919876500006", "multi.role@example.com", "StrongPass@6", IdentityStatus.ACTIVE);
        RoleAccount farmerRole = createRoleAccount(multiUser, UserRole.FARMER, RoleStatus.ACTIVE);
        RoleAccount fpoRole = createRoleAccount(multiUser, UserRole.FPO, RoleStatus.ACTIVE);

        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "identifier": "multi.role@example.com",
                                    "password": "StrongPass@6"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresRoleSelection").value(true))
                .andExpect(jsonPath("$.accessToken").value(nullValue()))
                .andExpect(jsonPath("$.preAuthToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(300))
                .andExpect(jsonPath("$.availableRoles", hasSize(2)))
                .andReturn();

        String preAuthToken = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                .get("preAuthToken").asString();

        // PRE_AUTH token cannot access ordinary protected endpoint (/api/auth/me or business APIs)
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + preAuthToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/orders/1")
                        .header("Authorization", "Bearer " + preAuthToken))
                .andExpect(status().isUnauthorized());

        // Select own active FPO role using PRE_AUTH bearer token
        MvcResult selectRes = mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + preAuthToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + fpoRole.getId() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresRoleSelection").value(false))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.selectedRole.roleAccountId").value(fpoRole.getId()))
                .andExpect(jsonPath("$.selectedRole.role").value("FPO"))
                .andReturn();

        String accessToken = objectMapper.readTree(selectRes.getResponse().getContentAsString())
                .get("accessToken").asString();

        // ACCESS token works on /api/auth/me and reflects selected role
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(multiUser.getId()))
                .andExpect(jsonPath("$.selectedRole.roleAccountId").value(fpoRole.getId()))
                .andExpect(jsonPath("$.selectedRole.role").value("FPO"))
                .andExpect(jsonPath("$.email").value("multi.role@example.com"))
                .andExpect(jsonPath("$.mobileVerified").value(false))
                .andExpect(jsonPath("$.availableRoles", hasSize(2)));

        // ACCESS token cannot be reused on /api/auth/role/select
        mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + farmerRole.getId() + "}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void roleSelectRejectsForeignNonExistentAndInactiveRoles() throws Exception {
        User userA = createUser("User A", "+919876500007", "user.a@example.com", "StrongPass@7", IdentityStatus.ACTIVE);
        createRoleAccount(userA, UserRole.FARMER, RoleStatus.ACTIVE);
        createRoleAccount(userA, UserRole.BUYER, RoleStatus.ACTIVE);
        RoleAccount inactiveRoleA = createRoleAccount(userA, UserRole.FPO, RoleStatus.INACTIVE);

        User userB = createUser("User B", "+919876500008", "user.b@example.com", "StrongPass@8", IdentityStatus.ACTIVE);
        RoleAccount foreignRoleB = createRoleAccount(userB, UserRole.FARMER, RoleStatus.ACTIVE);

        String preAuthA = jwtService.generatePreAuthToken(userA.getId());

        // Selecting another user's roleAccountId -> 403
        mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + preAuthA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + foreignRoleB.getId() + "}"))
                .andExpect(status().isForbidden());

        // Selecting nonexistent roleAccountId -> 403
        mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + preAuthA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":99999999}"))
                .andExpect(status().isForbidden());

        // Selecting inactive role account -> 403
        mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + preAuthA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":" + inactiveRoleA.getId() + "}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleSelectRejectsExpiredPreAuthToken() throws Exception {
        SecretKey key = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
        Instant past = Instant.now().minusSeconds(120);

        String expiredPreAuth = Jwts.builder()
                .issuer(jwtProperties.getIssuer())
                .subject("1")
                .issuedAt(Date.from(past.minusSeconds(300)))
                .expiration(Date.from(past))
                .claim("userId", 1L)
                .claim("tokenType", "PRE_AUTH")
                .claim("authorities", List.of("PRE_AUTH"))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(post("/api/auth/role/select")
                        .header("Authorization", "Bearer " + expiredPreAuth)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roleAccountId\":1}"))
                .andExpect(status().isUnauthorized());
    }

    // -------------------------------------------------------------------------
    // JWT validation & security filter tests
    // -------------------------------------------------------------------------

    @Test
    void protectedEndpointRejectsMissingExpiredTamperedInvalidTypeAndMalformedHeaders() throws Exception {
        User user = createUser("Jwt User", "+919876500009", "jwt.user@example.com", "StrongPass@9", IdentityStatus.ACTIVE);
        RoleAccount roleAccount = createRoleAccount(user, UserRole.FARMER, RoleStatus.ACTIVE);

        String validAccess = jwtService.generateAccessToken(
                user.getId(), roleAccount.getId(), "FARMER", List.of("ROLE_FARMER"));

        // Missing JWT -> 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/orders/1"))
                .andExpect(status().isUnauthorized());

        // Malformed Authorization headers -> 401
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer "))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer not-a-jwt-token"))
                .andExpect(status().isUnauthorized());

        // Tampered JWT (flip first signature char to guarantee signature bit change) -> 401
        String[] tokenParts = validAccess.split("\\.");
        char flippedSigChar = tokenParts[2].charAt(0) == 'a' ? 'b' : 'a';
        String tampered = tokenParts[0] + "." + tokenParts[1] + "." + flippedSigChar + tokenParts[2].substring(1);
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + tampered))
                .andExpect(status().isUnauthorized());

        // Expired ACCESS JWT -> 401
        SecretKey key = Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes(StandardCharsets.UTF_8));
        Instant past = Instant.now().minusSeconds(60);
        String expiredAccess = Jwts.builder()
                .issuer(jwtProperties.getIssuer())
                .subject(String.valueOf(user.getId()))
                .issuedAt(Date.from(past.minusSeconds(900)))
                .expiration(Date.from(past))
                .claim("userId", user.getId())
                .claim("roleAccountId", roleAccount.getId())
                .claim("activeRole", "FARMER")
                .claim("tokenType", "ACCESS")
                .claim("authorities", List.of("ROLE_FARMER"))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + expiredAccess))
                .andExpect(status().isUnauthorized());

        // Invalid tokenType -> 401
        Instant now = Instant.now();
        String invalidTypeJwt = Jwts.builder()
                .issuer(jwtProperties.getIssuer())
                .subject(String.valueOf(user.getId()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(300)))
                .claim("userId", user.getId())
                .claim("roleAccountId", roleAccount.getId())
                .claim("activeRole", "FARMER")
                .claim("tokenType", "INVALID_TYPE")
                .claim("authorities", List.of("ROLE_FARMER"))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + invalidTypeJwt))
                .andExpect(status().isUnauthorized());
    }
}
