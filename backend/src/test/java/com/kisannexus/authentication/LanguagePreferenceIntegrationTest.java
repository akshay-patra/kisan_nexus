package com.kisannexus.authentication;

import com.kisannexus.common.enums.IdentityStatus;
import com.kisannexus.common.enums.RoleStatus;
import com.kisannexus.common.enums.UserRole;
import com.kisannexus.common.i18n.LanguageSupport;
import com.kisannexus.common.util.MobileNumberNormalizer;
import com.kisannexus.security.RefreshProperties;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class LanguagePreferenceIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleAccountRepository roleAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RefreshProperties refreshProperties;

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

    private User createUser(String mobile, String email, String preferredLanguage, boolean explicit) {
        String normalizedMobile = MobileNumberNormalizer.normalizeToE164(mobile);
        User user = new User();
        user.setFullName("Test User");
        user.setMobileNumber(normalizedMobile);
        user.setEmail(email);
        user.setEmailVerified(true);
        user.setPasswordHash(passwordEncoder.encode("SecretPass123!"));
        user.setIdentityStatus(IdentityStatus.ACTIVE);
        user.setMobileVerified(true);
        user.setPreferredLanguage(preferredLanguage);
        user.setLanguagePreferenceExplicit(explicit);
        user = userRepository.save(user);

        RoleAccount roleAccount = new RoleAccount();
        roleAccount.setUser(user);
        roleAccount.setRole(UserRole.FARMER);
        roleAccount.setRoleStatus(RoleStatus.ACTIVE);
        roleAccount.setEmail(email);
        roleAccount.setEmailVerified(true);
        roleAccount.setProfileCompleted(true);
        roleAccountRepository.save(roleAccount);
        return user;
    }

    private String extractAccessToken(MvcResult result) throws Exception {
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = root.path("accessToken").asString("");
        assertFalse(token.isBlank(), "Expected accessToken in login response");
        return token;
    }

    @Test
    void firstLoginWithNoExplicitAccountPreferenceAdoptsValidBrowserCookie() throws Exception {
        createUser("9181111111", "first-lang@test.com", "en", false);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .cookie(new Cookie(LanguageSupport.LOCALE_COOKIE_NAME, "hi"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9181111111",
                          "password": "SecretPass123!"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        Cookie localeCookie = result.getResponse().getCookie(LanguageSupport.LOCALE_COOKIE_NAME);
        assertNotNull(localeCookie);
        assertEquals("hi", localeCookie.getValue());

        String token = extractAccessToken(result);
        mockMvc.perform(get("/api/user/language")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("hi"));

        User updated = userRepository.findByMobileNumber("+919181111111").orElseThrow();
        assertEquals("hi", updated.getPreferredLanguage());
        assertTrue(updated.getLanguagePreferenceExplicit());
    }

    @Test
    void loginRestoresExplicitAccountPreferenceEvenOnCleanDeviceOrClearedCookies() throws Exception {
        createUser("9182222222", "restore-lang@test.com", "mr", true);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "restore-lang@test.com",
                          "password": "SecretPass123!"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        Cookie localeCookie = result.getResponse().getCookie(LanguageSupport.LOCALE_COOKIE_NAME);
        assertNotNull(localeCookie);
        assertEquals("mr", localeCookie.getValue());

        // Explicit English account preference is NOT overwritten by Hindi browser cookie
        createUser("9183333333", "expliciten-lang@test.com", "en", true);
        MvcResult enResult = mockMvc.perform(post("/api/auth/login")
                .cookie(new Cookie(LanguageSupport.LOCALE_COOKIE_NAME, "hi"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9183333333",
                          "password": "SecretPass123!"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals("en", enResult.getResponse().getCookie(LanguageSupport.LOCALE_COOKIE_NAME).getValue());
    }

    @Test
    void authenticatedUserUpdatesLanguageAndSkipsRedundantWrites() throws Exception {
        createUser("9184444444", "update-lang@test.com", "en", false);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9184444444",
                          "password": "SecretPass123!"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        String token = extractAccessToken(loginResult);

        MvcResult updateRes = mockMvc.perform(put("/api/user/language")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "preferredLanguage": "hi" }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("hi"))
                .andExpect(jsonPath("$.updated").value(true))
                .andReturn();

        assertEquals("hi", updateRes.getResponse().getCookie(LanguageSupport.LOCALE_COOKIE_NAME).getValue());

        mockMvc.perform(put("/api/user/language")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "preferredLanguage": "hi" }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("hi"))
                .andExpect(jsonPath("$.updated").value(false));

        mockMvc.perform(put("/api/user/language")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "preferredLanguage": "mr" }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.preferredLanguage").value("mr"))
                .andExpect(jsonPath("$.updated").value(true));

        User persisted = userRepository.findByMobileNumber("+919184444444").orElseThrow();
        assertEquals("mr", persisted.getPreferredLanguage());
    }

    @Test
    void logoutClearsOnlyAuthCookieAndPreservesNextLocaleAndDatabasePreference() throws Exception {
        createUser("9185555555", "logout-lang@test.com", "hi", true);

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .cookie(new Cookie(LanguageSupport.LOCALE_COOKIE_NAME, "hi"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9185555555",
                          "password": "SecretPass123!"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        String token = extractAccessToken(loginResult);
        Cookie refreshCookie = loginResult.getResponse().getCookie(refreshProperties.getCookieName());
        assertNotNull(refreshCookie);

        MvcResult logoutResult = mockMvc.perform(post("/api/auth/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.ORIGIN, refreshProperties.getAllowedOrigins().get(0))
                .header(refreshProperties.getCsrfHeaderName(), "XMLHttpRequest")
                .cookie(refreshCookie, new Cookie(LanguageSupport.LOCALE_COOKIE_NAME, "hi")))
                .andExpect(status().isOk())
                .andReturn();

        List<String> setCookieHeaders = logoutResult.getResponse().getHeaders(HttpHeaders.SET_COOKIE);
        assertEquals(1, setCookieHeaders.size(), "Logout should only emit auth refresh clear cookie");
        assertTrue(setCookieHeaders.get(0).contains(refreshProperties.getCookieName() + "=;"));
        assertTrue(setCookieHeaders.get(0).contains("Max-Age=0"));
        assertFalse(
                setCookieHeaders.stream().anyMatch(h -> h.contains(LanguageSupport.LOCALE_COOKIE_NAME)),
                "Logout must never delete or reset NEXT_LOCALE"
        );

        User persisted = userRepository.findByMobileNumber("+919185555555").orElseThrow();
        assertEquals("hi", persisted.getPreferredLanguage(), "DB preferredLanguage must be preserved after logout");
    }

    @Test
    void rejectsInvalidLanguagesAndUnauthenticatedOrTamperedRequests() throws Exception {
        createUser("9186666666", "sec-lang@test.com", "en", false);

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/user/language")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"preferredLanguage\":\"hi\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/user/language")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"preferredLanguage\":\"hi\"}"))
                .andExpect(status().isUnauthorized());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9186666666",
                          "password": "SecretPass123!"
                        }
                        """))
                .andExpect(status().isOk())
                .andReturn();

        String token = extractAccessToken(loginResult);

        mockMvc.perform(put("/api/user/language")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"preferredLanguage\":\"fr\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Invalid language preference")));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "identifier": "9186666666",
                          "password": "WrongPassword"
                        }
                        """))
                .andExpect(status().isUnauthorized());
    }
}
